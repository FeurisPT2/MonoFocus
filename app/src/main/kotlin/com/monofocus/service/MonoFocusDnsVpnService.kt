package com.monofocus.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicReference

class MonoFocusDnsVpnService : VpnService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val currentConfig = AtomicReference(FocusConfig())
    private val writeLock = Any()
    private val forwardSemaphore = Semaphore(MAX_CONCURRENT_FORWARDS)

    private var configJob: Job? = null
    private var readerJob: Job? = null
    private var tunInterface: ParcelFileDescriptor? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        val app = applicationContext as? MonoFocusApplication ?: return
        configJob = serviceScope.launch {
            app.container.focusConfigRepository.configFlow.collect { config ->
                currentConfig.set(config)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn()
                stopSelf()
                return START_NOT_STICKY
            }

            else -> {
                startForegroundCompat()
                startVpnIfNeeded()
                return START_STICKY
            }
        }
    }

    override fun onRevoke() {
        stopVpn()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpn()
        configJob?.cancel()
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
        if (tunInterface != null && readerJob?.isActive == true) return
        val app = applicationContext as? MonoFocusApplication ?: return

        val builder = Builder()
            .setSession("MonoFocus DNS Filter")
            .setMtu(TUN_MTU)
            .addAddress(VIRTUAL_LOCAL_IPV4, 30)
            .addRoute(UpstreamDnsResolver.VIRTUAL_DNS_IPV4, 32)
            .addDnsServer(UpstreamDnsResolver.VIRTUAL_DNS_IPV4)

        runCatching {
            builder
                .addAddress(VIRTUAL_LOCAL_IPV6, 126)
                .addRoute(UpstreamDnsResolver.VIRTUAL_DNS_IPV6, 128)
                .addDnsServer(UpstreamDnsResolver.VIRTUAL_DNS_IPV6)
        }

        runCatching { builder.addDisallowedApplication(packageName) }

        val pfd = runCatching { builder.establish() }.getOrNull()
        if (pfd == null) {
            app.container.vpnController.setRunning(false)
            stopSelf()
            return
        }

        tunInterface = pfd
        app.container.vpnController.setRunning(true)

        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)

        readerJob = serviceScope.launch {
            val buffer = ByteArray(PACKET_BUFFER_SIZE)
            try {
                while (isActive) {
                    val length = try {
                        input.read(buffer)
                    } catch (_: Exception) {
                        break
                    }
                    if (length < 0) break
                    if (length == 0) continue

                    val request = DnsPacketCodec.parseTunPacket(buffer, length) ?: continue
                    val config = currentConfig.get()
                    val shouldBlock = app.container.domainMatcher.isTikTokDomain(request.queryDomain) &&
                        app.container.blockPolicyEvaluator.isTargetBlocked(
                            target = BlockTarget.TIKTOK,
                            config = config,
                            now = LocalDateTime.now(),
                        )

                    if (shouldBlock) {
                        val nxResponse = DnsPacketCodec.buildNxDomainResponse(request)
                        writeTunPacket(output, nxResponse)
                        serviceScope.launch {
                            app.container.statsRepository.recordBlockEvent(
                                target = BlockTarget.TIKTOK,
                                mechanism = BlockMechanism.DNS_VPN,
                                packageName = "dns:${request.queryDomain}",
                            )
                        }
                    } else {
                        serviceScope.launch {
                            forwardSemaphore.withPermit {
                                forwardToUpstream(app, request, output)
                            }
                        }
                    }
                }
            } finally {
                app.container.vpnController.setRunning(false)
            }
        }
    }

    private fun forwardToUpstream(
        app: MonoFocusApplication,
        request: DnsPacketCodec.ParsedDnsRequest,
        output: FileOutputStream,
    ) {
        val upstreams = app.container.upstreamDnsResolver.resolveFor(request.ipVersion)
        if (upstreams.isEmpty()) return

        for (upstream in upstreams) {
            val responseBytes = querySingleUpstream(upstream, request.rawDnsPayload) ?: continue
            val wrapped = DnsPacketCodec.wrapUdpResponse(request, responseBytes)
            writeTunPacket(output, wrapped)
            return
        }
    }

    private fun querySingleUpstream(
        upstream: InetAddress,
        dnsQueryPayload: ByteArray,
    ): ByteArray? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            if (!protect(socket)) return null
            socket.soTimeout = UPSTREAM_TIMEOUT_MS
            val outPacket = DatagramPacket(dnsQueryPayload, dnsQueryPayload.size, upstream, DNS_PORT)
            socket.send(outPacket)

            val responseBuf = ByteArray(DNS_RESPONSE_BUFFER_SIZE)
            val inPacket = DatagramPacket(responseBuf, responseBuf.size)
            socket.receive(inPacket)
            responseBuf.copyOf(inPacket.length)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun writeTunPacket(output: FileOutputStream, packet: ByteArray) {
        synchronized(writeLock) {
            runCatching {
                output.write(packet)
            }
        }
    }

    private fun stopVpn() {
        readerJob?.cancel()
        readerJob = null
        runCatching { tunInterface?.close() }
        tunInterface = null
        (applicationContext as? MonoFocusApplication)?.container?.vpnController?.setRunning(false)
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
            .setSmallIcon(android.R.drawable.ic_lock_lock)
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
        private const val TUN_MTU = 1500
        private const val DNS_PORT = 53
        private const val PACKET_BUFFER_SIZE = 32_767
        private const val DNS_RESPONSE_BUFFER_SIZE = 4_096
        private const val UPSTREAM_TIMEOUT_MS = 3_000
        private const val MAX_CONCURRENT_FORWARDS = 32
    }
}
