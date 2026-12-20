package com.monofocus.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Network
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.monofocus.MainActivity
import com.monofocus.MonoFocusApplication
import com.monofocus.R
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.policy.DnsPacketCodec
import com.monofocus.service.vpn.UpstreamDnsResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicReference

class MonoFocusDnsVpnService : VpnService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val currentConfig = AtomicReference<FocusConfig>()
    private val container get() = (application as MonoFocusApplication).container

    private var configJob: Job? = null
    private var readerJob: Job? = null
    private var tunInterface: ParcelFileDescriptor? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn()
                stopSelf()
                return START_NOT_STICKY
            }

            else -> {
                try {
                    startForegroundCompat()
                    startVpnIfNeeded()
                } catch (_: RuntimeException) {
                    failVpn("Android không cho phép chạy bộ lọc DNS lúc này.")
                    return START_NOT_STICKY
                }
                return START_STICKY
            }
        }
    }

    override fun onRevoke() {
        // Android may call onRevoke on a binder thread.
        serviceScope.launch {
            failVpn("Quyền VPN đã bị thu hồi hoặc VPN khác đang hoạt động.")
        }
    }

    override fun onDestroy() {
        stopVpn()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), fgsType)
    }

    private fun startVpnIfNeeded() {
        if (configJob?.isActive == true) return
        configJob = serviceScope.launch {
            try {
                // Do not apply the default ALWAYS policy while Room/DataStore are loading.
                container.focusConfigRepository.configFlow.collect { config ->
                    currentConfig.set(config)
                    if (tunInterface == null) openTunnel()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failVpn("Không thể mở bộ lọc DNS. Hãy kiểm tra quyền VPN và thử lại.")
            }
        }
    }

    private fun openTunnel() {
        val pfd = Builder()
            .setSession("MonoFocus DNS Filter")
            // A nonblocking TUN returns EAGAIN on idle. A blocking reader on IO
            // sleeps until the next packet or the descriptor is closed.
            .setBlocking(true)
            .setMtu(TUN_MTU)
            .addAddress(VIRTUAL_LOCAL_IPV4, 30)
            .addRoute(UpstreamDnsResolver.VIRTUAL_DNS_IPV4, 32)
            .addDnsServer(UpstreamDnsResolver.VIRTUAL_DNS_IPV4)
            .addAddress(VIRTUAL_LOCAL_IPV6, 126)
            .addRoute(UpstreamDnsResolver.VIRTUAL_DNS_IPV6, 128)
            .addDnsServer(UpstreamDnsResolver.VIRTUAL_DNS_IPV6)
            .addDisallowedApplication(packageName)
            .establish() ?: throw IOException("VPN not prepared")

        tunInterface = pfd
        container.vpnController.setRunning(true)
        readerJob = serviceScope.launch(Dispatchers.IO) {
            try {
                readPackets(pfd)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Release the VPN routes on a failed read as well as on EOF.
            } finally {
                onTunnelClosed(pfd)
            }
        }
    }

    private fun onTunnelClosed(pfd: ParcelFileDescriptor) {
        serviceScope.launch {
            // An old reader may finish after the next session has started.
            if (tunInterface === pfd) failVpn("Kết nối lọc DNS bị gián đoạn. Hãy bật lại VPN.")
        }
    }

    private fun CoroutineScope.readPackets(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val forwardSlots = Semaphore(MAX_CONCURRENT_FORWARDS)
        val buffer = ByteArray(TUN_MTU)
        var statsJob: Job? = null

        fun respond(packet: ByteArray) {
            if (!isActive) return
            try {
                synchronized(output) { output.write(packet) }
            } catch (_: IOException) {
                onTunnelClosed(pfd)
            }
        }

        while (isActive) {
            val length = input.read(buffer)
            if (length < 0) break
            val request = DnsPacketCodec.parseTunPacket(buffer, length) ?: continue
            val shouldBlock = container.domainMatcher.isTikTokDomain(request.queryDomain) &&
                container.blockPolicyEvaluator.isTargetBlocked(
                    target = BlockTarget.TIKTOK,
                    config = currentConfig.get(),
                    now = LocalDateTime.now(),
                )
            if (shouldBlock) {
                respond(DnsPacketCodec.buildNxDomainResponse(request))
                if (statsJob?.isActive != true) {
                    statsJob = launch {
                        runCatching {
                            container.statsRepository.recordBlockEvent(
                                target = BlockTarget.TIKTOK,
                                mechanism = BlockMechanism.DNS_VPN,
                                packageName = "DNS TikTok/Douyin",
                            )
                        }
                    }
                }
            } else if (forwardSlots.tryAcquire()) {
                launch {
                    try {
                        val payload = forwardToUpstream(request)
                        respond(
                            if (payload == null) DnsPacketCodec.buildServerFailureResponse(request)
                            else DnsPacketCodec.wrapUdpResponse(request, payload),
                        )
                    } finally {
                        forwardSlots.release()
                    }
                }
            } else {
                // Never accumulate an unbounded queue during a network outage.
                respond(DnsPacketCodec.buildServerFailureResponse(request))
            }
        }
    }

    private suspend fun forwardToUpstream(request: DnsPacketCodec.ParsedDnsRequest): ByteArray? {
        val upstreams = container.upstreamDnsResolver.resolveFor(request.ipVersion) ?: return null
        for (address in upstreams.addresses.take(MAX_UPSTREAM_ATTEMPTS)) {
            currentCoroutineContext().ensureActive()
            val payload = querySingleUpstream(upstreams.network, address, request.rawDnsPayload) ?: continue
            if (DnsPacketCodec.isResponseFor(request, payload)) return payload
        }
        return null
    }

    private fun querySingleUpstream(
        network: Network,
        upstream: InetAddress,
        dnsQueryPayload: ByteArray,
    ): ByteArray? = try {
        DatagramSocket().use { socket ->
            if (!protect(socket)) return@use null
            network.bindSocket(socket)
            socket.connect(upstream, DNS_PORT)
            socket.soTimeout = UPSTREAM_TIMEOUT_MS
            socket.send(DatagramPacket(dnsQueryPayload, dnsQueryPayload.size))

            // One extra byte detects a truncated datagram instead of wrapping it.
            val responseBuf = ByteArray(MAX_DNS_PAYLOAD + 1)
            val inPacket = DatagramPacket(responseBuf, responseBuf.size)
            socket.receive(inPacket)
            if (inPacket.length > MAX_DNS_PAYLOAD) null else responseBuf.copyOf(inPacket.length)
        }
    } catch (_: Exception) {
        null
    }

    private fun failVpn(reason: String) {
        stopVpn()
        container.vpnController.reportError(reason)
        stopSelf()
    }

    private fun stopVpn() {
        configJob?.cancel()
        configJob = null
        readerJob?.cancel()
        readerJob = null
        runCatching { tunInterface?.close() }
        tunInterface = null
        container.vpnController.setRunning(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            getString(R.string.vpn_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_monofocus_tile)
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(getString(R.string.vpn_notification_text))
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        const val ACTION_START = "com.monofocus.action.VPN_START"
        const val ACTION_STOP = "com.monofocus.action.VPN_STOP"

        private const val NOTIFICATION_CHANNEL_ID = "monofocus_dns_vpn"
        private const val NOTIFICATION_ID = 2001

        private const val VIRTUAL_LOCAL_IPV4 = "10.111.222.1"
        private const val VIRTUAL_LOCAL_IPV6 = "fd00:1111:2222::1"
        private const val MAX_DNS_PAYLOAD = 4_096
        private const val TUN_MTU = MAX_DNS_PAYLOAD + 40 + 8 // IPv6 header + UDP header
        private const val DNS_PORT = 53
        private const val UPSTREAM_TIMEOUT_MS = 1_200
        private const val MAX_UPSTREAM_ATTEMPTS = 3
        private const val MAX_CONCURRENT_FORWARDS = 32
    }
}
