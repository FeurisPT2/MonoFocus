package com.monofocus.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.monofocus.MonoFocusApplication
import com.monofocus.schedule.ScheduleAlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class ScheduleAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ScheduleAlarmScheduler.ACTION_SCHEDULE_TRANSITION) return
        val app = context.applicationContext as? MonoFocusApplication ?: return
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                withTimeoutOrNull(RECEIVER_TIMEOUT_MS) {
                    app.container.scheduleTransitionCoordinator.handleScheduleTransition()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val RECEIVER_TIMEOUT_MS = 8_000L
    }
}
