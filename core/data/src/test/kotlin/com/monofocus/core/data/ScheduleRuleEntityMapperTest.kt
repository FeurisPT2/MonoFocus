package com.monofocus.core.data

import com.monofocus.core.data.db.decodeDaysMask
import com.monofocus.core.data.db.decodeTargetsCsv
import com.monofocus.core.data.db.encodeDaysMask
import com.monofocus.core.data.db.encodeTargetsCsv
import com.monofocus.core.data.db.toDomain
import com.monofocus.core.data.db.toEntity
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.Weekday
import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleRuleEntityMapperTest {

    @Test
    fun roundTripsDaysMaskForSubsetsAndAllDays() {
        val subsets = listOf(
            emptySet(),
            setOf(Weekday.MONDAY),
            setOf(Weekday.MONDAY, Weekday.WEDNESDAY, Weekday.SUNDAY),
            Weekday.ALL,
        )
        for (days in subsets) {
            assertEquals(days, decodeDaysMask(encodeDaysMask(days)))
        }
    }

    @Test
    fun roundTripsTargetsCsvAndIgnoresUnknownTokens() {
        val targets = setOf(BlockTarget.TIKTOK, BlockTarget.YOUTUBE_SHORTS)
        assertEquals(targets, decodeTargetsCsv(encodeTargetsCsv(targets)))
        assertEquals(
            setOf(BlockTarget.FACEBOOK_REELS),
            decodeTargetsCsv("FACEBOOK_REELS, UNKNOWN_TARGET, "),
        )
        assertEquals(emptySet<BlockTarget>(), decodeTargetsCsv("   "))
    }

    @Test
    fun roundTripsScheduleRuleEntity() {
        val original = ScheduleRule(
            id = 7L,
            name = "Night Block",
            startMinuteOfDay = 22 * 60,
            endMinuteOfDay = 7 * 60,
            days = setOf(Weekday.MONDAY, Weekday.TUESDAY, Weekday.THURSDAY),
            targets = setOf(BlockTarget.TIKTOK, BlockTarget.FACEBOOK_REELS),
            enabled = true,
        )

        assertEquals(original, original.toEntity().toDomain())
    }
}
