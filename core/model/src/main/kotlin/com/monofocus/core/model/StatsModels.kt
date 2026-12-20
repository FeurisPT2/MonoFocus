package com.monofocus.core.model

import java.time.ZoneId

data class DailyBlockCount(
    val dateIso: String,
    val count: Int,
    val countsByTarget: Map<BlockTarget, Int> = emptyMap(),
    val countsByMechanism: Map<BlockMechanism, Int> = emptyMap(),
)

data class StatsSummary(
    val todayCount: Int = 0,
    val last7DaysCount: Int = 0,
    val totalCount: Int = 0,
    val estimatedSavedMinutes: Int = 0,
    val dailyCounts: List<DailyBlockCount> = emptyList(),
    val countsByTarget: Map<BlockTarget, Int> = emptyMap(),
    val countsByMechanism: Map<BlockMechanism, Int> = emptyMap(),
    val zoneId: ZoneId = ZoneId.systemDefault(),
)
