package com.monofocus.core.policy

import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.Weekday
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class BlockPolicyEvaluatorTest {
    private val evaluator = BlockPolicyEvaluator()
    private val mondayNoon = LocalDateTime.of(2026, 12, 21, 12, 0)

    @Test
    fun masterOffDisablesAllTargets() {
        val config = FocusConfig(masterEnabled = false)
        assertFalse(evaluator.isTargetBlocked(BlockTarget.TIKTOK, config, mondayNoon))
        assertFalse(evaluator.isTargetBlocked(BlockTarget.YOUTUBE_SHORTS, config, mondayNoon))
        assertFalse(evaluator.isTargetBlocked(BlockTarget.FACEBOOK_REELS, config, mondayNoon))
    }

    @Test
    fun handlesAlwaysDisabledAndScheduledModes() {
        val config = FocusConfig(
            masterEnabled = true,
            targetModes = mapOf(
                BlockTarget.TIKTOK to BlockMode.ALWAYS,
                BlockTarget.FACEBOOK_REELS to BlockMode.DISABLED,
                BlockTarget.YOUTUBE_SHORTS to BlockMode.SCHEDULED,
            ),
            schedules = listOf(
                ScheduleRule(
                    id = 1,
                    name = "Work",
                    startMinuteOfDay = 9 * 60,
                    endMinuteOfDay = 17 * 60,
                    days = setOf(Weekday.MONDAY),
                    targets = setOf(BlockTarget.YOUTUBE_SHORTS),
                    enabled = true,
                ),
            ),
        )

        assertTrue(evaluator.isTargetBlocked(BlockTarget.TIKTOK, config, mondayNoon))
        assertFalse(evaluator.isTargetBlocked(BlockTarget.FACEBOOK_REELS, config, mondayNoon))
        assertTrue(evaluator.isTargetBlocked(BlockTarget.YOUTUBE_SHORTS, config, mondayNoon))
        assertFalse(
            evaluator.isTargetBlocked(
                BlockTarget.YOUTUBE_SHORTS,
                config,
                LocalDateTime.of(2026, 12, 21, 18, 0),
            ),
        )
    }

    @Test
    fun warnsWhenScheduledHasNoActiveRuleForTarget() {
        val config = FocusConfig(
            targetModes = mapOf(
                BlockTarget.TIKTOK to BlockMode.SCHEDULED,
                BlockTarget.YOUTUBE_SHORTS to BlockMode.SCHEDULED,
                BlockTarget.FACEBOOK_REELS to BlockMode.ALWAYS,
            ),
            schedules = listOf(
                ScheduleRule(
                    id = 1,
                    name = "Disabled rule",
                    startMinuteOfDay = 9 * 60,
                    endMinuteOfDay = 17 * 60,
                    days = setOf(Weekday.MONDAY),
                    targets = setOf(BlockTarget.TIKTOK),
                    enabled = false,
                ),
                ScheduleRule(
                    id = 2,
                    name = "Valid YT",
                    startMinuteOfDay = 9 * 60,
                    endMinuteOfDay = 17 * 60,
                    days = setOf(Weekday.MONDAY),
                    targets = setOf(BlockTarget.YOUTUBE_SHORTS),
                    enabled = true,
                ),
            ),
        )

        assertTrue(evaluator.hasUnconfiguredScheduleWarning(BlockTarget.TIKTOK, config))
        assertFalse(evaluator.hasUnconfiguredScheduleWarning(BlockTarget.YOUTUBE_SHORTS, config))
        assertFalse(evaluator.hasUnconfiguredScheduleWarning(BlockTarget.FACEBOOK_REELS, config))
    }
}
