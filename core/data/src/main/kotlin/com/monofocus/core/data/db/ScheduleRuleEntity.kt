package com.monofocus.core.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.Weekday

@Entity(tableName = "schedule_rules")
data class ScheduleRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysMask: Int,
    val targetsCsv: String,
    val enabled: Boolean = true,
)

fun ScheduleRuleEntity.toDomain(): ScheduleRule = ScheduleRule(
    id = id,
    name = name,
    startMinuteOfDay = startMinuteOfDay,
    endMinuteOfDay = endMinuteOfDay,
    days = decodeDaysMask(daysMask),
    targets = decodeTargetsCsv(targetsCsv),
    enabled = enabled,
)

fun ScheduleRule.toEntity(): ScheduleRuleEntity = ScheduleRuleEntity(
    id = id,
    name = name,
    startMinuteOfDay = startMinuteOfDay,
    endMinuteOfDay = endMinuteOfDay,
    daysMask = encodeDaysMask(days),
    targetsCsv = encodeTargetsCsv(targets),
    enabled = enabled,
)

internal fun encodeDaysMask(days: Set<Weekday>): Int {
    var mask = 0
    for (day in days) {
        mask = mask or (1 shl (day.isoDayOfWeek - 1))
    }
    return mask
}

internal fun decodeDaysMask(mask: Int): Set<Weekday> {
    if (mask == 0) return emptySet()
    val result = LinkedHashSet<Weekday>()
    for (day in Weekday.entries) {
        if ((mask and (1 shl (day.isoDayOfWeek - 1))) != 0) {
            result.add(day)
        }
    }
    return result
}

internal fun encodeTargetsCsv(targets: Set<BlockTarget>): String =
    targets.sortedBy { it.ordinal }.joinToString(",") { it.name }

internal fun decodeTargetsCsv(csv: String): Set<BlockTarget> {
    if (csv.isBlank()) return emptySet()
    val result = LinkedHashSet<BlockTarget>()
    for (token in csv.split(",")) {
        val cleaned = token.trim()
        if (cleaned.isEmpty()) continue
        runCatching { BlockTarget.valueOf(cleaned) }.getOrNull()?.let { result.add(it) }
    }
    return result
}
