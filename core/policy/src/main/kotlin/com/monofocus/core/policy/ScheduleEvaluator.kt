package com.monofocus.core.policy

import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.Weekday
import java.time.LocalDateTime
import java.time.LocalTime

object ScheduleEvaluator {
    private const val MINUTES_PER_DAY = 1440

    fun isRuleActiveAt(
        rule: ScheduleRule,
        day: Weekday,
        minuteOfDay: Int,
    ): Boolean {
        if (!rule.enabled || !rule.isValid() || minuteOfDay !in 0 until MINUTES_PER_DAY) {
            return false
        }
        return if (!rule.isOvernight) {
            day in rule.days &&
                minuteOfDay >= rule.startMinuteOfDay &&
                minuteOfDay < rule.endMinuteOfDay
        } else {
            (day in rule.days && minuteOfDay >= rule.startMinuteOfDay) ||
                (day.previous() in rule.days && minuteOfDay < rule.endMinuteOfDay)
        }
    }

    fun isBlockedBySchedule(
        target: BlockTarget,
        rules: List<ScheduleRule>,
        day: Weekday,
        minuteOfDay: Int,
    ): Boolean {
        if (rules.isEmpty()) return false
        return rules.any { rule ->
            target in rule.targets && isRuleActiveAt(rule, day, minuteOfDay)
        }
    }

    fun isBlockedBySchedule(
        target: BlockTarget,
        rules: List<ScheduleRule>,
        now: LocalDateTime,
    ): Boolean {
        val day = Weekday.fromJavaDayOfWeek(now.dayOfWeek)
        val minuteOfDay = now.hour * 60 + now.minute
        return isBlockedBySchedule(target, rules, day, minuteOfDay)
    }

    fun nextTransitionTime(
        rules: List<ScheduleRule>,
        now: LocalDateTime,
    ): LocalDateTime? {
        val activeRules = rules.filter { it.enabled && it.isValid() }
        if (activeRules.isEmpty()) return null

        val baseDate = now.toLocalDate()
        var earliest: LocalDateTime? = null

        for (dayOffset in 0..7) {
            val date = baseDate.plusDays(dayOffset.toLong())
            val weekday = Weekday.fromJavaDayOfWeek(date.dayOfWeek)
            val prevWeekday = weekday.previous()

            for (rule in activeRules) {
                if (weekday in rule.days) {
                    val startCandidate = date.atTime(minuteToLocalTime(rule.startMinuteOfDay))
                    if (startCandidate.isAfter(now) && (earliest == null || startCandidate.isBefore(earliest))) {
                        earliest = startCandidate
                    }
                    if (!rule.isOvernight) {
                        val endCandidate = date.atTime(minuteToLocalTime(rule.endMinuteOfDay))
                        if (endCandidate.isAfter(now) && (earliest == null || endCandidate.isBefore(earliest))) {
                            earliest = endCandidate
                        }
                    }
                }
                if (rule.isOvernight && prevWeekday in rule.days) {
                    val endCandidate = date.atTime(minuteToLocalTime(rule.endMinuteOfDay))
                    if (endCandidate.isAfter(now) && (earliest == null || endCandidate.isBefore(earliest))) {
                        earliest = endCandidate
                    }
                }
            }
        }

        return earliest
    }

    private fun minuteToLocalTime(minuteOfDay: Int): LocalTime =
        LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
}
