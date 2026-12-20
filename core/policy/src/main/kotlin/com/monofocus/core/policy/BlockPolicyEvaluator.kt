package com.monofocus.core.policy

import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import java.time.LocalDateTime

class BlockPolicyEvaluator {
    fun isTargetBlocked(
        target: BlockTarget,
        config: FocusConfig,
        now: LocalDateTime,
    ): Boolean {
        if (!config.masterEnabled) return false
        return when (config.targetModes[target] ?: BlockMode.DISABLED) {
            BlockMode.ALWAYS -> true
            BlockMode.DISABLED -> false
            BlockMode.SCHEDULED -> ScheduleEvaluator.isBlockedBySchedule(target, config.schedules, now)
        }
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
