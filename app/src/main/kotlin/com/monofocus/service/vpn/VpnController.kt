package com.monofocus.service.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.core.content.ContextCompat
import com.monofocus.service.MonoFocusDnsVpnService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class VpnController {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    fun prepareConsentIntent(context: Context): Intent? =
        VpnService.prepare(context.applicationContext)

    fun start(context: Context) {
        val intent = Intent(context.applicationContext, MonoFocusDnsVpnService::class.java).apply {
            action = MonoFocusDnsVpnService.ACTION_START
        }
        ContextCompat.startForegroundService(context.applicationContext, intent)
    }

    fun stop(context: Context) {
        val intent = Intent(context.applicationContext, MonoFocusDnsVpnService::class.java).apply {
            action = MonoFocusDnsVpnService.ACTION_STOP
        }
        context.applicationContext.startService(intent)
    }
}
