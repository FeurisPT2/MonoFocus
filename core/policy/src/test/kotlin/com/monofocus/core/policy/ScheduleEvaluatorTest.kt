package com.monofocus.core.policy

import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.Weekday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScheduleEvaluatorTest {

    private fun rule(
        id: Long = 1L,
        name: String = "Test",
        start: Int,
        end: Int,
        days: Set<Weekday>,
        targets: Set<BlockTarget> = setOf(BlockTarget.YOUTUBE_SHORTS),
        enabled: Boolean = true,
    ) = ScheduleRule(
        id = id,
        name = name,
        startMinuteOfDay = start,
        endMinuteOfDay = end,
        days = days,
        targets = targets,
        enabled = enabled,
    )

    @Test
    fun sameDayRuleRespectsHalfOpenRange() {
        val work = rule(start = 8 * 60, end = 17 * 60 + 30, days = setOf(Weekday.MONDAY))

        assertFalse(ScheduleEvaluator.isRuleActiveAt(work, Weekday.MONDAY, 7 * 60 + 59))
        assertTrue(ScheduleEvaluator.isRuleActiveAt(work, Weekday.MONDAY, 8 * 60))
        assertTrue(ScheduleEvaluator.isRuleActiveAt(work, Weekday.MONDAY, 12 * 60))
        assertTrue(ScheduleEvaluator.isRuleActiveAt(work, Weekday.MONDAY, 17 * 60 + 29))
        assertFalse(ScheduleEvaluator.isRuleActiveAt(work, Weekday.MONDAY, 17 * 60 + 30))
        assertFalse(ScheduleEvaluator.isRuleActiveAt(work, Weekday.TUESDAY, 12 * 60))
    }

    @Test
    fun overnightRuleBlocksNextMorningWhenPreviousDayMatches() {
        val night = rule(start = 22 * 60, end = 7 * 60, days = setOf(Weekday.MONDAY))

        assertFalse(ScheduleEvaluator.isRuleActiveAt(night, Weekday.MONDAY, 21 * 60 + 59))
        assertTrue(ScheduleEvaluator.isRuleActiveAt(night, Weekday.MONDAY, 22 * 60))
        assertTrue(ScheduleEvaluator.isRuleActiveAt(night, Weekday.TUESDAY, 2 * 60))
        assertTrue(ScheduleEvaluator.isRuleActiveAt(night, Weekday.TUESDAY, 6 * 60 + 59))
        assertFalse(ScheduleEvaluator.isRuleActiveAt(night, Weekday.TUESDAY, 7 * 60))
        // Sunday is not selected, so Monday 02:00 must not be blocked.
        assertFalse(ScheduleEvaluator.isRuleActiveAt(night, Weekday.MONDAY, 2 * 60))
    }

    @Test
    fun overnightRuleWrapsFromSundayToMonday() {
        val sundayNight = rule(start = 23 * 60, end = 6 * 60, days = setOf(Weekday.SUNDAY))

        assertTrue(ScheduleEvaluator.isRuleActiveAt(sundayNight, Weekday.SUNDAY, 23 * 60))
        assertTrue(ScheduleEvaluator.isRuleActiveAt(sundayNight, Weekday.MONDAY, 1 * 60 + 30))
        assertFalse(ScheduleEvaluator.isRuleActiveAt(sundayNight, Weekday.MONDAY, 6 * 60))
        assertFalse(ScheduleEvaluator.isRuleActiveAt(sundayNight, Weekday.TUESDAY, 1 * 60))
    }

    @Test
    fun overlappingRulesCombineWithOrAndDisabledOrEmptyAllows() {
        val r1 = rule(id = 1, start = 8 * 60, end = 12 * 60, days = setOf(Weekday.WEDNESDAY))
        val r2 = rule(id = 2, start = 11 * 60, end = 15 * 60, days = setOf(Weekday.WEDNESDAY))
        val disabled = rule(id = 3, start = 16 * 60, end = 18 * 60, days = setOf(Weekday.WEDNESDAY), enabled = false)
        val rules = listOf(r1, r2, disabled)

        assertFalse(ScheduleEvaluator.isBlockedBySchedule(BlockTarget.YOUTUBE_SHORTS, emptyList(), Weekday.WEDNESDAY, 10 * 60))
        assertTrue(ScheduleEvaluator.isBlockedBySchedule(BlockTarget.YOUTUBE_SHORTS, rules, Weekday.WEDNESDAY, 9 * 60))
        assertTrue(ScheduleEvaluator.isBlockedBySchedule(BlockTarget.YOUTUBE_SHORTS, rules, Weekday.WEDNESDAY, 11 * 60 + 30))
        assertTrue(ScheduleEvaluator.isBlockedBySchedule(BlockTarget.YOUTUBE_SHORTS, rules, Weekday.WEDNESDAY, 14 * 60))
        assertFalse(ScheduleEvaluator.isBlockedBySchedule(BlockTarget.YOUTUBE_SHORTS, rules, Weekday.WEDNESDAY, 17 * 60))
        assertFalse(ScheduleEvaluator.isBlockedBySchedule(BlockTarget.TIKTOK, rules, Weekday.WEDNESDAY, 10 * 60))
    }

    @Test
    fun invalidRuleReturnsFalse() {
        val sameTime = rule(start = 10 * 60, end = 10 * 60, days = Weekday.ALL)
        val noDays = rule(start = 8 * 60, end = 12 * 60, days = emptySet())
        val noTargets = rule(start = 8 * 60, end = 12 * 60, days = Weekday.ALL, targets = emptySet())
        val outOfRange = rule(start = -1, end = 12 * 60, days = Weekday.ALL)

        assertFalse(ScheduleEvaluator.isRuleActiveAt(sameTime, Weekday.MONDAY, 10 * 60))
        assertFalse(ScheduleEvaluator.isRuleActiveAt(noDays, Weekday.MONDAY, 9 * 60))
        assertFalse(ScheduleEvaluator.isRuleActiveAt(noTargets, Weekday.MONDAY, 9 * 60))
        assertFalse(ScheduleEvaluator.isRuleActiveAt(outOfRange, Weekday.MONDAY, 9 * 60))
        assertFalse(ScheduleEvaluator.isRuleActiveAt(rule(start = 8 * 60, end = 12 * 60, days = Weekday.ALL), Weekday.MONDAY, 1440))
    }

    @Test
    fun localDateTimeOverloadWorks() {
        val night = rule(start = 22 * 60, end = 7 * 60, days = setOf(Weekday.FRIDAY))
        // 2026-12-18 is Friday, 2026-12-19 is Saturday
        val satMorning = LocalDateTime.of(2026, 12, 19, 3, 15)
        assertTrue(ScheduleEvaluator.isBlockedBySchedule(BlockTarget.YOUTUBE_SHORTS, listOf(night), satMorning))
    }

    @Test
    fun nextTransitionTimeFindsEarliestBoundary() {
        assertNull(ScheduleEvaluator.nextTransitionTime(emptyList(), LocalDateTime.of(2026, 12, 21, 9, 0)))

        val morning = rule(id = 1, start = 8 * 60, end = 12 * 60, days = setOf(Weekday.MONDAY))
        val overnight = rule(id = 2, start = 22 * 60, end = 7 * 60, days = setOf(Weekday.MONDAY))
        val disabled = rule(id = 3, start = 9 * 60 + 30, end = 10 * 60, days = setOf(Weekday.MONDAY), enabled = false)
        val rules = listOf(morning, overnight, disabled)

        // Monday 2026-12-21 09:00 -> next transition is 12:00 same day
        assertEquals(
            LocalDateTime.of(2026, 12, 21, 12, 0),
            ScheduleEvaluator.nextTransitionTime(rules, LocalDateTime.of(2026, 12, 21, 9, 0)),
        )
        // Monday 2026-12-21 22:00 -> strictly after now -> Tuesday 07:00
        assertEquals(
            LocalDateTime.of(2026, 12, 22, 7, 0),
            ScheduleEvaluator.nextTransitionTime(rules, LocalDateTime.of(2026, 12, 21, 22, 0)),
        )
        // Tuesday 2026-12-22 10:00 -> next Monday 08:00
        assertEquals(
            LocalDateTime.of(2026, 12, 28, 8, 0),
            ScheduleEvaluator.nextTransitionTime(rules, LocalDateTime.of(2026, 12, 22, 10, 0)),
        )
    }
}
