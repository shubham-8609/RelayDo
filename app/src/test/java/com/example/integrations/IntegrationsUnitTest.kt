package com.example.integrations

import com.example.domain.share.SharePayloadParser
import com.example.integrations.calendar.CalendarSyncEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegrationsUnitTest {

    @Test
    fun `share parser extracts hostname title for pure URL share`() {
        val result = SharePayloadParser.parseText(
            rawText = "https://www.github.com/shubham-8609/RelayDo",
            rawSubject = null
        )
        assertEquals("Check link: github.com", result.title)
        assertEquals("https://www.github.com/shubham-8609/RelayDo", result.description)
        assertEquals("https://www.github.com/shubham-8609/RelayDo", result.detectedUrl)
    }

    @Test
    fun `share parser splits forwarded multi-line message cleanly`() {
        val result = SharePayloadParser.parseText(
            rawText = "Forwarded message: Pick up milk and bread\nFrom Dad at 6pm near Main St."
        )
        assertEquals("Pick up milk and bread", result.title)
        assertTrue(result.description.contains("From Dad at 6pm"))
        assertNull(result.detectedUrl)
    }

    @Test
    fun `share parser preserves subject and trims long single line`() {
        val longText = "Please review the entire launch presentation deck including all metrics slides before tomorrow's team standup meeting at nine in the morning"
        val result = SharePayloadParser.parseText(rawText = longText)
        assertTrue(result.title.length <= 79)
        assertTrue(result.title.endsWith("…"))
        assertEquals(longText, result.description)
    }

    @Test
    fun `quick settings tile subtitle reflects signed-in counts cleanly`() {
        assertEquals("Quick assign", QuickAssignTileService.formatTileSubtitle(false, 5, 2))
        assertEquals("2 overdue", QuickAssignTileService.formatTileSubtitle(true, 5, 2))
        assertEquals("4 active", QuickAssignTileService.formatTileSubtitle(true, 4, 0))
        assertEquals("Quick assign", QuickAssignTileService.formatTileSubtitle(true, 0, 0))
    }

    @Test
    fun `calendar conflict solver detects overlap and finds earliest open slot`() {
        val base = 1_700_000_000_000L
        val thirtyMin = 30L * 60_000L
        val busy = listOf(
            Triple("Design Review", base, base + thirtyMin),
            Triple("Standup", base + thirtyMin, base + 60L * 60_000L)
        )
        val conflict = CalendarSyncEngine.computeConflictFromIntervals(base + 10L * 60_000L, thirtyMin, busy)
        assertNotNull(conflict)
        assertEquals("Design Review", conflict?.conflictingTitle)
        // Earliest 30m slot free after Standup ends at base + 60m (scanning in 15m steps from base + 10m -> base + 70m)
        assertEquals(base + 70L * 60_000L, conflict?.suggestedNextFreeMillis)

        // Non-overlapping slot returns null
        assertNull(CalendarSyncEngine.computeConflictFromIntervals(base + 120L * 60_000L, thirtyMin, busy))
    }
}
