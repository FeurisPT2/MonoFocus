package com.monofocus.core.policy

import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.TimedSession
import com.monofocus.core.model.Weekday
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TimedPolicyTest {
    private val policy = BlockPolicyEvaluator()
    private val target = BlockTarget.TIKTOK
    private val start = ZonedDateTime.parse("2026-12-21T10:00:37+07:00")
    private val deadline = start.plusMinutes(25).toInstant()
    private val focus = TimedSession(setOf(target), true, start.toInstant().toEpochMilli(), deadline.toEpochMilli())
    private val base = FocusConfig(strictModeEnabled = true)
    private fun rule(start: Int, end: Int) = ScheduleRule(
        name = "Giờ học", startMinuteOfDay = start, endMinuteOfDay = end,
        days = Weekday.ALL, targets = setOf(target),
    )
    private fun scheduled(vararg rules: ScheduleRule) =
        base.copy(targetModes = mapOf(target to BlockMode.SCHEDULED), schedules = rules.toList())

    @Test fun breakOnlyAffectsSelectedTargetAndEndsAtExactInstant() {
        val config = base.copy(session = focus.copy(block = false))
        assertEquals(BlockTarget.entries.toSet() - target, policy.activeTargets(config, start))
        assertEquals(deadline, policy.nextAlarm(config, start))
        assertTrue(target in policy.activeTargets(config, start.plusMinutes(25)))
        assertNull(policy.nextAlarm(config, start.plusMinutes(25)))
        assertTrue(policy.weakensProtection(base, config, start))
        assertFalse(policy.weakensProtection(config, base, start))
    }

    @Test fun focusWorksWithoutAnEnabledRuleAndRespectsMasterSwitch() {
        val config = scheduled().copy(session = focus)
        assertEquals(setOf(target), policy.activeTargets(config, start))
        assertTrue(policy.weakensProtection(config, scheduled(), start))
        assertTrue(policy.activeTargets(config, start.plusMinutes(25)).isEmpty())
        assertNull(policy.nextAlarm(config.copy(masterEnabled = false), start))
        assertEquals(deadline, policy.nextAlarm(config, start.withZoneSameInstant(ZoneId.of("UTC"))))
    }

    @Test fun sessionEndIsAnAlarmEvenWhenScheduledBlockContinues() {
        val config = scheduled(rule(610, 660)).copy(session = focus)
        assertEquals(deadline, policy.nextAlarm(config, start))
        assertEquals(start.withHour(11).withSecond(0).toInstant(), policy.nextChange(target, config, start))
    }

    @Test fun mergingOverlappingAndAdjacentRulesSkipsRedundantBoundaries() {
        val config = scheduled(rule(540, 660), rule(650, 700), rule(700, 720))
        assertEquals(start.withHour(12).withSecond(0).toInstant(), policy.nextAlarm(config, start))
        assertFalse(policy.weakensProtection(config, scheduled(rule(540, 660)), start))
        assertTrue(policy.weakensProtection(config, scheduled(), start))
        assertTrue(policy.weakensProtection(base, scheduled(), start))
        assertTrue(policy.weakensProtection(base, base.copy(strictCooldownSeconds = 15), start))
        assertFalse(policy.weakensProtection(base.copy(strictModeEnabled = false), scheduled(), start))
    }

    @Test fun forwardClockJumpEntersRuleAtFirstValidMinute() {
        val before = ZonedDateTime.parse("2026-03-08T01:45-05:00[America/New_York]")
        assertEquals(before.plusMinutes(15).toInstant(), policy.nextAlarm(scheduled(rule(150, 210)), before))
    }

    @Test fun repeatedHourIsEvaluatedTwice() {
        val before = ZonedDateTime.parse("2026-11-01T01:45-04:00[America/New_York]")
        val config = scheduled(rule(90, 150))
        assertEquals(before.plusMinutes(15).toInstant(), policy.nextAlarm(config, before))
        assertEquals(before.plusMinutes(45).toInstant(), policy.nextAlarm(config, before.plusMinutes(15)))
    }
}
