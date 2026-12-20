package com.monofocus.ui

import com.monofocus.core.model.BlockEvent
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.EngineStatus
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.OperationMode
import com.monofocus.core.model.RootManagerType
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.StatsSummary
import com.monofocus.core.model.Weekday
import com.monofocus.core.model.TimedSession
import com.monofocus.service.vpn.PrivateDnsDetector
import com.monofocus.service.vpn.PrivateDnsStatus
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.round

data class TargetLiveStatus(
    val isBlockedNow: Boolean = false,
    val hasEngine: Boolean = false,
    val hasUnconfiguredSchedule: Boolean = false,
    val nextTransitionLabel: String? = null,
)

data class MonoFocusUiState(
    val isLoaded: Boolean = false,
    val rootFailures: List<String> = emptyList(),
    val config: FocusConfig = FocusConfig(),
    val stats: StatsSummary = StatsSummary(),
    val recentEvents: List<BlockEvent> = emptyList(),
    val engineStatus: EngineStatus = EngineStatus(),
    val privateDnsStatus: PrivateDnsStatus = PrivateDnsStatus(
        mode = PrivateDnsDetector.MODE_OFF,
        isPrivateDnsActive = false,
        specifier = null,
    ),
    val diagnosticDump: String? = null,
    val isRefreshingStatus: Boolean = false,
    val targetStatuses: Map<BlockTarget, TargetLiveStatus> = emptyMap(),
    val activeSession: TimedSession? = null,
    val runningRuleIds: Set<Long> = emptySet(),
    val nextTransitionLabel: String? = null,
    val dailyAverage7d: Double = 0.0,
    val activeDays7d: Int = 0,
    val topTarget7d: BlockTarget? = null,
) {
    val effectiveOperationMode: OperationMode
        get() = if (engineStatus.rootAvailable) config.operationMode else OperationMode.NON_ROOT

    val shouldPromptOperationMode: Boolean
        get() = engineStatus.rootAvailable && !config.operationModeSelected

    fun filteredRecentEvents(dateIso: String?, targetName: String?): List<BlockEvent> =
        recentEvents.filter { event ->
            (targetName == null || event.target.name == targetName) &&
                (dateIso == null || Instant.ofEpochMilli(event.timestampMillis)
                    .atZone(stats.zoneId).toLocalDate().toString() == dateIso)
        }

    fun hasEngineFor(target: BlockTarget): Boolean {
        if (engineStatus.accessibilityEnabled) return true
        val root = effectiveOperationMode == OperationMode.ROOT
        if (root && engineStatus.lsposedActive) return true
        return target == BlockTarget.TIKTOK && (
            (engineStatus.vpnActive && !engineStatus.privateDnsEnabled) ||
                (root && rootFailures.isEmpty() && (engineStatus.magiskModuleInstalled ||
                    config.rootSuspendTikTok || config.rootUidFirewallTikTok))
            )
    }
}

object FrictionGuard {
    const val REQUIRED_PHRASE = "TOI MUON TAT"

    fun isPhraseValid(input: String): Boolean {
        val normalized = input
            .trim()
            .replace(Regex("\\s+"), " ")
            .uppercase()
        return normalized == REQUIRED_PHRASE
    }
}

object UiFormatters {
    private val EVENT_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm · dd/MM")

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 1439)
        val hours = clamped / 60
        val minutes = clamped % 60
        return "%02d:%02d".format(hours, minutes)
    }

    fun formatSavedDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        if (safe < 60) return "${safe}p"
        val hours = safe / 60
        val rem = safe % 60
        return if (rem == 0) "${hours}g" else "${hours}g ${rem}p"
    }

    fun formatEventTimestamp(
        timestampMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String = Instant.ofEpochMilli(timestampMillis).atZone(zoneId).format(EVENT_TIME_FORMATTER)

    fun formatShortDateLabel(isoDate: String): String {
        val parts = isoDate.split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}" else isoDate
    }

    fun targetLabel(target: BlockTarget): String = when (target) {
        BlockTarget.YOUTUBE_SHORTS -> "YouTube Shorts"
        BlockTarget.TIKTOK -> "TikTok / Douyin"
        BlockTarget.FACEBOOK_REELS -> "Facebook Reels"
    }

    fun targetSubtitle(target: BlockTarget): String = when (target) {
        BlockTarget.YOUTUBE_SHORTS -> "YouTube & ReVanced · Web"
        BlockTarget.TIKTOK -> "VN, Global, Lite, Douyin · DNS"
        BlockTarget.FACEBOOK_REELS -> "Facebook & Lite · Web"
    }

    fun modeLabel(mode: BlockMode): String = when (mode) {
        BlockMode.ALWAYS -> "24/7"
        BlockMode.SCHEDULED -> "Lịch"
        BlockMode.DISABLED -> "Tắt"
    }

    fun operationModeLabel(mode: OperationMode): String = when (mode) {
        OperationMode.ROOT -> "Root"
        OperationMode.NON_ROOT -> "Non-Root"
    }

    fun rootManagerLabel(type: RootManagerType): String = when (type) {
        RootManagerType.KERNELSU -> "KernelSU"
        RootManagerType.MAGISK -> "Magisk"
        RootManagerType.APATCH -> "APatch"
        RootManagerType.GENERIC_SU -> "Root (su)"
        RootManagerType.NONE -> "Chưa có Root"
    }

    fun mechanismLabel(mechanism: BlockMechanism): String = when (mechanism) {
        BlockMechanism.ACCESSIBILITY_APP -> "Accessibility"
        BlockMechanism.ACCESSIBILITY_BROWSER -> "Browser URL"
        BlockMechanism.DNS_VPN -> "DNS VPN"
        BlockMechanism.LSPOSED_HOOK -> "LSPosed"
        BlockMechanism.ROOT_SUSPEND -> "Root Suspend"
        BlockMechanism.ROOT_FIREWALL -> "UID Firewall"
        BlockMechanism.MAGISK_HOSTS -> "Magisk Hosts"
    }

    fun weekdayShortLabel(day: Weekday): String = when (day) {
        Weekday.MONDAY -> "T2"
        Weekday.TUESDAY -> "T3"
        Weekday.WEDNESDAY -> "T4"
        Weekday.THURSDAY -> "T5"
        Weekday.FRIDAY -> "T6"
        Weekday.SATURDAY -> "T7"
        Weekday.SUNDAY -> "CN"
    }

    fun formatDaysSummary(days: Set<Weekday>): String {
        if (days.isEmpty()) return "Chưa chọn ngày"
        if (days.size == Weekday.entries.size) return "Mỗi ngày"
        if (days.size == 5 && days.all { it.isoDayOfWeek <= 5 }) return "T2 – T6"
        return days.sortedBy { it.isoDayOfWeek }.joinToString(", ") { weekdayShortLabel(it) }
    }

    fun ruleDurationMinutes(rule: ScheduleRule): Int {
        val start = rule.startMinuteOfDay.coerceIn(0, 1439)
        val end = rule.endMinuteOfDay.coerceIn(0, 1439)
        return when {
            start == end -> 0
            end > start -> end - start
            else -> (1440 - start) + end
        }
    }

    fun formatNextTransition(transition: LocalDateTime, now: LocalDateTime): String {
        val timeText = formatMinuteOfDay(transition.hour * 60 + transition.minute)
        val transitionDate = transition.toLocalDate()
        val today = now.toLocalDate()
        return when (transitionDate) {
            today -> "Hôm nay $timeText"
            today.plusDays(1) -> "Ngày mai $timeText"
            else -> "${weekdayShortLabel(Weekday.fromJavaDayOfWeek(transition.dayOfWeek))} $timeText"
        }
    }

    fun formatDailyAverage(avg: Double): String {
        val safe = avg.coerceAtLeast(0.0)
        val rounded = round(safe * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }
}
