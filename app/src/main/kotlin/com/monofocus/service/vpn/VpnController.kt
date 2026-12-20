package com.monofocus.service.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.core.content.ContextCompat
import com.monofocus.service.MonoFocusDnsVpnService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

class VpnController {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    fun reportError(message: String) {
        _errors.tryEmit(message)
    }

    fun prepareConsentIntent(context: Context): Intent? =
        VpnService.prepare(context.applicationContext)

    fun start(context: Context): Boolean = send(context, MonoFocusDnsVpnService.ACTION_START)

    fun stop(context: Context): Boolean = send(context, MonoFocusDnsVpnService.ACTION_STOP)

    private fun send(context: Context, action: String): Boolean {
        val app = context.applicationContext
        val intent = Intent(app, MonoFocusDnsVpnService::class.java).setAction(action)
        val start = action == MonoFocusDnsVpnService.ACTION_START
        val sent = try {
            if (start) {
                ContextCompat.startForegroundService(app, intent)
                true
            } else app.startService(intent) != null
        } catch (_: RuntimeException) {
            false
        }
        if (!sent) {
            reportError(
                if (start) "Không thể khởi động bộ lọc DNS. Hãy kiểm tra quyền VPN."
                else "Không thể dừng bộ lọc DNS. Hãy thử lại trong cài đặt VPN.",
            )
        }
        return sent
    }
}
