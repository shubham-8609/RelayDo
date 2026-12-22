package com.example.domain.model

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class RelayFormattersTest {

    @Test
    fun `extractInviteCode handles https custom scheme and raw codes`() {
        assertEquals("AB12CD", RelayFormatters.extractInviteCode("https://relaydo.app/join/ab12cd"))
        assertEquals("ZX98QP", RelayFormatters.extractInviteCode("http://www.relaydo.app/join/ZX98QP?ref=wa"))
        assertEquals("RELAY9", RelayFormatters.extractInviteCode("relaydo://join/relay9"))
        assertEquals("K7M2XP", RelayFormatters.extractInviteCode("  k7m2xp  "))
    }

    @Test
    fun `singleTimeBadge displays single concise relative overdue duration`() {
        val now = 1_700_000_000_000L
        val overdueTask = SharedTask(
            id = "t1",
            dueAt = Timestamp(Date(now - 60_000L)),
            status = TaskStatus.PENDING.name
        )
        assertEquals("Overdue by 1m", overdueTask.singleTimeBadge(now))

        val completedTask = SharedTask(
            id = "t2",
            dueAt = Timestamp(Date(now)),
            status = TaskStatus.COMPLETED.name
        )
        assertEquals("Completed", completedTask.singleTimeBadge(now))
    }

    @Test
    fun `formatCompletionTiming computes early delta accurately`() {
        val due = 1_700_000_600_000L
        val done = due - 15 * 60_000L
        val formatted = RelayFormatters.formatCompletionTiming(
            completedAt = Timestamp(Date(done)),
            dueAt = Timestamp(Date(due))
        )
        assertTrue(formatted.contains("15m early"))
    }

    @Test
    fun `initials extracts single and multi-word initials safely`() {
        assertEquals("AK", RelayFormatters.initials("Alex King"))
        assertEquals("SO", RelayFormatters.initials("Somil"))
        assertEquals("?", RelayFormatters.initials("   "))
    }

    @Test
    fun `compactPersonName and compactCompletionTiming produce concise card text`() {
        assertEquals("Sugandh G.", RelayFormatters.compactPersonName("Sugandh Gupta"))
        assertEquals("Kiran G.", RelayFormatters.compactPersonName("Kiran Devi Gupta"))
        assertEquals("You", RelayFormatters.compactPersonName("You"))
        assertEquals("Somil", RelayFormatters.compactPersonName("Somil"))

        val due = 1_700_007_080_000L
        val earlyDone = due - 118 * 60_000L
        assertEquals(
            "completed 1h 58min early",
            RelayFormatters.formatCompactCompletionTiming(Timestamp(Date(earlyDone)), Timestamp(Date(due)))
        )
        val lateDone = due + 49 * 60_000L
        assertEquals(
            "completed 49min late",
            RelayFormatters.formatCompactCompletionTiming(Timestamp(Date(lateDone)), Timestamp(Date(due)))
        )
    }
}
