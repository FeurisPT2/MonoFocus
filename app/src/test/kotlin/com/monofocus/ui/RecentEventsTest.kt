package com.monofocus.ui

import com.monofocus.core.model.BlockEvent
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.StatsSummary
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentEventsTest {
    private val midnight = Instant.parse("2026-12-19T17:00:00Z").toEpochMilli()
    private val first = BlockEvent(1, midnight - 1, BlockTarget.TIKTOK, BlockMechanism.DNS_VPN, "example")
    private val second = first.copy(id = 2, timestampMillis = midnight)
    private val third = second.copy(id = 3, target = BlockTarget.YOUTUBE_SHORTS)
    private val state = MonoFocusUiState(
        stats = StatsSummary(zoneId = ZoneId.of("Asia/Ho_Chi_Minh")),
        recentEvents = listOf(third, second, first),
    )

    @Test fun dayUsesLocalMidnightAndPreservesOrder() {
        assertEquals(listOf(third, second), state.filteredRecentEvents("2026-12-20", null))
        assertEquals(listOf(first), state.filteredRecentEvents("2026-12-19", null))
    }

    @Test fun dayAndPlatformFiltersCanBeClearedIndependently() {
        assertEquals(listOf(second), state.filteredRecentEvents("2026-12-20", BlockTarget.TIKTOK.name))
        assertEquals(listOf(second, first), state.filteredRecentEvents(null, BlockTarget.TIKTOK.name))
        assertEquals(state.recentEvents, state.filteredRecentEvents(null, null))
    }
}
