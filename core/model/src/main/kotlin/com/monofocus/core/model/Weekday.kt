package com.monofocus.core.model

import kotlinx.serialization.Serializable
import java.time.DayOfWeek

@Serializable
enum class Weekday(val isoDayOfWeek: Int) {
    MONDAY(1),
    TUESDAY(2),
    WEDNESDAY(3),
    THURSDAY(4),
    FRIDAY(5),
    SATURDAY(6),
    SUNDAY(7),
    ;

    fun previous(): Weekday = entries[(ordinal + entries.size - 1) % entries.size]

    fun next(): Weekday = entries[(ordinal + 1) % entries.size]

    companion object {
        val ALL: Set<Weekday> = entries.toSet()

        fun fromIsoValue(value: Int): Weekday =
            entries.firstOrNull { it.isoDayOfWeek == value }
                ?: throw IllegalArgumentException("Invalid ISO day of week: $value")

        fun fromJavaDayOfWeek(dayOfWeek: DayOfWeek): Weekday =
            fromIsoValue(dayOfWeek.value)
    }
}
