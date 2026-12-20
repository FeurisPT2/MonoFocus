package com.monofocus.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.monofocus.MainActivity
import com.monofocus.MonoFocusApplication
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MonoFocusTileService : TileService() {
    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val toggleInFlight = AtomicBoolean(false)

    override fun onStartListening() {
        super.onStartListening()
        val app = applicationContext as? MonoFocusApplication ?: return
        tileScope.launch {
            val config = app.container.focusConfigRepository.getCurrentConfig()
            withContext(Dispatchers.Main) {
                applyTileState(active = config.masterEnabled, strictMode = config.strictModeEnabled)
            }
        }
    }

    override fun onClick() {
        super.onClick()
        val app = applicationContext as? MonoFocusApplication ?: return
        if (!toggleInFlight.compareAndSet(false, true)) return
        app.container.appScope.launch {
            try {
                val config = app.container.focusConfigRepository.getCurrentConfig()
                val requiresConfirmation = app.container.blockPolicyEvaluator.weakensProtection(
                    config, config.copy(masterEnabled = false), java.time.ZonedDateTime.now(),
                )
                if (requiresConfirmation) {
                    withContext(Dispatchers.Main) {
                        openMainAppForFriction()
                    }
                    return@launch
                }
                val nextEnabled = !config.masterEnabled
                app.container.focusConfigRepository.setMasterEnabled(nextEnabled)
                withContext(Dispatchers.Main) {
                    applyTileState(active = nextEnabled, strictMode = config.strictModeEnabled)
                }
            } finally {
                toggleInFlight.set(false)
            }
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    private fun applyTileState(active: Boolean, strictMode: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "MonoFocus"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !active -> "Đang tắt"
                strictMode -> "Strict Mode"
                else -> "Đang bảo vệ"
            }
        }
        tile.updateTile()
    }

    private fun openMainAppForFriction() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else openLegacyTile(intent)
    }

    // Only Android 8–13 reach this overload. The PendingIntent overload requires API 34.
    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun openLegacyTile(intent: Intent) {
        startActivityAndCollapse(intent)
    }
}
