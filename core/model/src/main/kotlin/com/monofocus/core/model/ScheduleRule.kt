package com.monofocus.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ScheduleRule(
    val id: Long = 0L,
    val name: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val days: Set<Weekday>,
    val targets: Set<BlockTarget>,
    val enabled: Boolean = true,
) {
    val isOvernight: Boolean
        get() = startMinuteOfDay > endMinuteOfDay

    fun isValid(): Boolean =
        startMinuteOfDay in 0..1439 &&
            endMinuteOfDay in 0..1439 &&
            startMinuteOfDay != endMinuteOfDay &&
            days.isNotEmpty() &&
            targets.isNotEmpty()
}
