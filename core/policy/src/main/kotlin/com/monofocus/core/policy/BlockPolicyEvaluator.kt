package com.monofocus.core.policy

import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import java.time.LocalDateTime
import java.time.Instant
import java.time.ZonedDateTime

class BlockPolicyEvaluator {
    fun isTargetBlocked(
        target: BlockTarget,
        config: FocusConfig,
        now: LocalDateTime,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        if (!config.masterEnabled) return false
        config.session?.let { session ->
            if (target in session.targets && session.isActive(nowMillis)) return session.block
        }
        return when (config.targetModes[target] ?: BlockMode.DISABLED) {
            BlockMode.ALWAYS -> true
            BlockMode.DISABLED -> false
            BlockMode.SCHEDULED -> ScheduleEvaluator.isBlockedBySchedule(target, config.schedules, now)
        }
    }

    fun activeTargets(config: FocusConfig, now: ZonedDateTime): Set<BlockTarget> =
        BlockTarget.entries.filterTo(mutableSetOf()) {
            isTargetBlocked(it, config, now.toLocalDateTime(), now.toInstant().toEpochMilli())
        }

    fun weakensProtection(before: FocusConfig, after: FocusConfig, now: ZonedDateTime): Boolean {
        if (!before.strictModeEnabled || !before.masterEnabled) return false
        val active = activeTargets(before, now)
        if (active.isEmpty()) return false
        return !after.strictModeEnabled || after.strictCooldownSeconds < before.strictCooldownSeconds ||
            !activeTargets(after, now).containsAll(active) ||
            (before.operationMode != after.operationMode) ||
            (BlockTarget.FACEBOOK_REELS in active && before.blockFbWatchUrls && !after.blockFbWatchUrls) ||
            (BlockTarget.TIKTOK in active && (
                (before.rootSuspendTikTok && !after.rootSuspendTikTok) ||
                    (before.rootUidFirewallTikTok && !after.rootUidFirewallTikTok)
                ))
    }

    /** Skip boundaries hidden by another overlapping rule or by a timed session. */
    fun nextChange(target: BlockTarget, config: FocusConfig, now: ZonedDateTime): Instant? {
        if (!config.masterEnabled) return null
        val session = config.session?.takeIf {
            target in it.targets && it.isActive(now.toInstant().toEpochMilli())
        }
        val candidates = sortedSetOf<Instant>()
        if (session != null) candidates.add(Instant.ofEpochMilli(session.endsAtMillis))
        if (config.targetModes[target] == BlockMode.SCHEDULED) {
            val from = session?.let { Instant.ofEpochMilli(it.endsAtMillis).atZone(now.zone) } ?: now
            val rules = config.schedules.filter { it.enabled && it.isValid() && target in it.targets }
            if (rules.isNotEmpty()) candidates.addAll(ScheduleEvaluator.boundaries(rules, from))
        }
        fun blocked(at: Instant) =
            isTargetBlocked(target, config, LocalDateTime.ofInstant(at, now.zone), at.toEpochMilli())
        val current = blocked(now.toInstant())
        return candidates.firstOrNull { it.isAfter(now.toInstant()) && blocked(it) != current }
    }

    fun nextAlarm(config: FocusConfig, now: ZonedDateTime): Instant? {
        if (!config.masterEnabled) return null
        val deadline = config.session?.takeIf { it.isActive(now.toInstant().toEpochMilli()) }
            ?.let { Instant.ofEpochMilli(it.endsAtMillis) }
        return listOfNotNull(deadline, BlockTarget.entries.mapNotNull { nextChange(it, config, now) }.minOrNull())
            .minOrNull()
    }

    fun hasUnconfiguredScheduleWarning(
        target: BlockTarget,
        config: FocusConfig,
    ): Boolean {
        if (config.targetModes[target] != BlockMode.SCHEDULED) return false
        return config.schedules.none { rule ->
            rule.enabled && rule.isValid() && target in rule.targets
        }
    }
}
