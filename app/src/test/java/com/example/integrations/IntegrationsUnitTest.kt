package com.example.integrations

import com.example.domain.backup.RelayDoSettingsBackup
import com.example.domain.backup.SettingsBackupCodec
import com.example.domain.share.SharePayloadParser
import com.example.integrations.calendar.CalendarSyncEngine
import com.example.integrations.calendar.CalendarSyncSettings
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.CardCornerStyle
import com.example.ui.theme.ColorPreset
import com.example.ui.theme.ColorStyle
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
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
    fun `calendar event window places block 30 minutes before due time`() {
        val due = 1_700_003_600_000L
        val (start, end) = CalendarSyncEngine.computeEventWindow(due)
        assertEquals(due - 30L * 60_000L, start)
        assertEquals(due, end)

        val (start45, end45) = CalendarSyncEngine.computeEventWindow(due, leadMinutes = 45)
        assertEquals(due - 45L * 60_000L, start45)
        assertEquals(due, end45)
    }

    @Test
    fun `calendar conflict solver detects overlap on pre-due window and finds earliest open due slot`() {
        val base = 1_700_000_000_000L
        val thirtyMin = 30L * 60_000L
        val busy = listOf(
            Triple("Design Review", base, base + thirtyMin),
            Triple("Standup", base + thirtyMin, base + 60L * 60_000L)
        )
        // Due at base + 40m -> pre-due block is [base + 10m, base + 40m], overlapping Design Review & Standup
        val conflict = CalendarSyncEngine.computeConflictFromIntervals(base + 40L * 60_000L, thirtyMin, busy)
        assertNotNull(conflict)
        assertEquals("Design Review", conflict?.conflictingTitle)
        // Standup ends at base + 60m, so earliest 30m pre-due block needs candidateDue >= base + 90m (15m steps from +40m -> +100m)
        assertEquals(base + 100L * 60_000L, conflict?.suggestedNextFreeMillis)

        // Due at base + 120m -> block is [base + 90m, base + 120m], completely free
        assertNull(CalendarSyncEngine.computeConflictFromIntervals(base + 120L * 60_000L, thirtyMin, busy))
    }

    @Test
    fun `settings backup codec round-trips appearance and preserves device-local calendar id`() {
        val originalAppearance = AppAppearanceState(
            themeMode = ThemeMode.AMOLED,
            colorPreset = ColorPreset.LAVENDER,
            colorStyle = ColorStyle.VIBRANT,
            interfaceScale = 0.95f,
            textScale = 1.15f,
            cardCornerStyle = CardCornerStyle.SHARP,
            showCardBorders = false,
            showImportanceAccentBar = false,
            compactTaskCards = true,
            glassyNavBar = false,
            liquidGlassEnabled = false,
            glassIntensity = 1.2f,
            showTopBarHistoryButton = false,
            useSystemFonts = true,
            swipeTabsEnabled = false,
            liveBackgroundSyncEnabled = false,
            useImagesEnabled = false,
            workManagerReminderEnabled = true,
            workManagerIntervalHours = 8,
            quietHoursEnabled = true,
            quietHoursStartHour = 23,
            quietHoursEndHour = 7,
            preDueReminderMinutes = 30
        )
        val originalCalendar = CalendarSyncSettings(
            enabled = true,
            selectedCalendarId = 42L,
            selectedCalendarName = "Work",
            defaultDurationMinutes = 45,
            defaultReminderMinutes = 10,
            conflictCheckEnabled = false,
            syncSentTasksToo = true,
            keepCompletedWithCheckmark = false
        )
        val json = SettingsBackupCodec.encode(originalAppearance, originalCalendar, exportedAtMillis = 123456789L)
        assertTrue(json.contains("\"schemaVersion\": ${RelayDoSettingsBackup.CURRENT_SCHEMA_VERSION}"))
        assertFalse(json.contains("selectedCalendarId"))

        val receivingCalendar = CalendarSyncSettings(enabled = false, selectedCalendarId = 99L, selectedCalendarName = "Phone")
        val decoded = SettingsBackupCodec.decode(json, fallbackCalendar = receivingCalendar).getOrThrow()

        assertEquals(originalAppearance, decoded.appearance)
        assertEquals(123456789L, decoded.exportedAtMillis)
        assertEquals(false, decoded.calendar.enabled)
        assertEquals(99L, decoded.calendar.selectedCalendarId)
        assertEquals("Phone", decoded.calendar.selectedCalendarName)
        assertEquals(45, decoded.calendar.defaultDurationMinutes)
        assertEquals(10, decoded.calendar.defaultReminderMinutes)
        assertFalse(decoded.calendar.conflictCheckEnabled)
        assertTrue(decoded.calendar.syncSentTasksToo)
        assertFalse(decoded.calendar.keepCompletedWithCheckmark)
    }

    @Test
    fun `settings backup codec clamps out-of-range values and rejects invalid payloads`() {
        val outOfRangeJson = """
            {
              "schemaVersion": 1,
              "appearance": {
                "interfaceScale": 2.5,
                "textScale": 0.2,
                "glassIntensity": 9.0,
                "workManagerIntervalHours": 99
              },
              "calendar": {
                "defaultDurationMinutes": 5,
                "defaultReminderMinutes": -10
              }
            }
        """.trimIndent()
        val decoded = SettingsBackupCodec.decode(outOfRangeJson).getOrThrow()
        assertEquals(1.05f, decoded.appearance.interfaceScale, 0.001f)
        assertEquals(0.85f, decoded.appearance.textScale, 0.001f)
        assertEquals(1.5f, decoded.appearance.glassIntensity, 0.001f)
        assertEquals(24, decoded.appearance.workManagerIntervalHours)
        assertEquals(15, decoded.calendar.defaultDurationMinutes)
        assertEquals(0, decoded.calendar.defaultReminderMinutes)

        assertTrue(SettingsBackupCodec.decode("").isFailure)
        assertTrue(SettingsBackupCodec.decode("{not json").isFailure)
        assertTrue(SettingsBackupCodec.decode("""{"foo":"bar"}""").isFailure)
    }

    @Test
    fun `quiet hours wrap cleanly across midnight and notification dedup is atomic`() {
        val overnight = AppAppearanceState(quietHoursEnabled = true, quietHoursStartHour = 22, quietHoursEndHour = 7)
        assertTrue(overnight.isWithinQuietHours(23))
        assertTrue(overnight.isWithinQuietHours(0))
        assertTrue(overnight.isWithinQuietHours(6))
        assertFalse(overnight.isWithinQuietHours(7))
        assertFalse(overnight.isWithinQuietHours(15))

        val daytime = AppAppearanceState(quietHoursEnabled = true, quietHoursStartHour = 9, quietHoursEndHour = 17)
        assertTrue(daytime.isWithinQuietHours(12))
        assertFalse(daytime.isWithinQuietHours(18))

        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        com.example.notifications.RelayDoNotificationManager.clearSeenIds(ctx)
        assertTrue(com.example.notifications.RelayDoNotificationManager.markEventAsSeenIfNew(ctx, "evt_atomic_1"))
        assertFalse(com.example.notifications.RelayDoNotificationManager.markEventAsSeenIfNew(ctx, "evt_atomic_1"))
    }
}
