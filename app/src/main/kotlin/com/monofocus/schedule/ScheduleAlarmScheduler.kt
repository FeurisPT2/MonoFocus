package com.monofocus.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.policy.ScheduleEvaluator
import com.monofocus.receiver.ScheduleAlarmReceiver
import java.time.LocalDateTime
import java.time.ZoneId

sealed interface ScheduleAlarmResult {
    data object NoUpcomingTransition : ScheduleAlarmResult
    data class ScheduledExact(val triggerAt: LocalDateTime) : ScheduleAlarmResult
    data class ScheduledInexactFallback(val triggerAt: LocalDateTime) : ScheduleAlarmResult
}

class ScheduleAlarmScheduler(
    context: Context,
) {
    private val appContext: Context = context.applicationContext
    private val alarmManager: AlarmManager? =
        appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleNextTransition(
        rules: List<ScheduleRule>,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ScheduleAlarmResult {
        val nextTransition = ScheduleEvaluator.nextTransitionTime(rules, now)
        if (nextTransition == null) {
            cancel()
            return ScheduleAlarmResult.NoUpcomingTransition
        }

        val manager = alarmManager ?: return ScheduleAlarmResult.NoUpcomingTransition
        val triggerAtMillis = nextTransition.atZone(zoneId).toInstant().toEpochMilli()
        val pendingIntent = buildPendingIntent()

        if (canScheduleExactAlarms()) {
            return try {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
                ScheduleAlarmResult.ScheduledExact(nextTransition)
            } catch (_: SecurityException) {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
                ScheduleAlarmResult.ScheduledInexactFallback(nextTransition)
            }
        }

        manager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
        )
        return ScheduleAlarmResult.ScheduledInexactFallback(nextTransition)
    }

    fun cancel() {
        alarmManager?.cancel(buildPendingIntent())
    }

    fun createExactAlarmSettingsIntent(): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${appContext.packageName}"),
            )
        } else {
            null
        }

    private fun buildPendingIntent(): PendingIntent {
        val intent = Intent(appContext, ScheduleAlarmReceiver::class.java).apply {
            action = ACTION_SCHEDULE_TRANSITION
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_SCHEDULE_TRANSITION,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_SCHEDULE_TRANSITION = "com.monofocus.action.SCHEDULE_TRANSITION"
        private const val REQUEST_CODE_SCHEDULE_TRANSITION = 1001
    }
}
