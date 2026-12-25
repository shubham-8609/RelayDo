package com.example.domain.backup

import com.example.integrations.calendar.CalendarSyncSettings
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.CardCornerStyle
import com.example.ui.theme.ColorPreset
import com.example.ui.theme.ColorStyle
import com.example.ui.theme.ThemeMode
import org.json.JSONObject

data class RelayDoSettingsBackup(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val appearance: AppAppearanceState = AppAppearanceState(),
    val calendar: CalendarSyncSettings = CalendarSyncSettings()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val DEFAULT_FILE_NAME = "relaydo-settings-backup.json"
    }
}

/**
 * Versioned JSON serializer/deserializer for RelayDo settings backups.
 * Intentionally omits device-specific Calendar event bindings and selectedCalendarId so
 * importing a backup on another phone never points at a nonexistent calendar ID.
 */
object SettingsBackupCodec {

    fun encode(
        appearance: AppAppearanceState,
        calendar: CalendarSyncSettings,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val appearanceObj = JSONObject().apply {
            put("themeMode", appearance.themeMode.name)
            put("colorPreset", appearance.colorPreset.name)
            put("colorStyle", appearance.colorStyle.name)
            put("interfaceScale", appearance.interfaceScale.toDouble())
            put("textScale", appearance.textScale.toDouble())
            put("cardCornerStyle", appearance.cardCornerStyle.name)
            put("showCardBorders", appearance.showCardBorders)
            put("showImportanceAccentBar", appearance.showImportanceAccentBar)
            put("compactTaskCards", appearance.compactTaskCards)
            put("glassyNavBar", appearance.glassyNavBar)
            put("liquidGlassEnabled", appearance.liquidGlassEnabled)
            put("glassIntensity", appearance.glassIntensity.toDouble())
            put("showTopBarHistoryButton", appearance.showTopBarHistoryButton)
            put("useSystemFonts", appearance.useSystemFonts)
            put("swipeTabsEnabled", appearance.swipeTabsEnabled)
            put("liveBackgroundSyncEnabled", appearance.liveBackgroundSyncEnabled)
            put("useImagesEnabled", appearance.useImagesEnabled)
            put("workManagerReminderEnabled", appearance.workManagerReminderEnabled)
            put("workManagerIntervalHours", appearance.workManagerIntervalHours)
            put("quietHoursEnabled", appearance.quietHoursEnabled)
            put("quietHoursStartHour", appearance.quietHoursStartHour)
            put("quietHoursEndHour", appearance.quietHoursEndHour)
            put("preDueReminderMinutes", appearance.preDueReminderMinutes)
        }

        val calendarObj = JSONObject().apply {
            put("enabled", calendar.enabled)
            put("defaultDurationMinutes", calendar.defaultDurationMinutes)
            put("defaultReminderMinutes", calendar.defaultReminderMinutes)
            put("conflictCheckEnabled", calendar.conflictCheckEnabled)
            put("syncSentTasksToo", calendar.syncSentTasksToo)
            put("keepCompletedWithCheckmark", calendar.keepCompletedWithCheckmark)
        }

        val root = JSONObject().apply {
            put("app", "RelayDo")
            put("schemaVersion", RelayDoSettingsBackup.CURRENT_SCHEMA_VERSION)
            put("exportedAtMillis", exportedAtMillis)
            put("appearance", appearanceObj)
            put("calendar", calendarObj)
        }
        return root.toString(2)
    }

    fun decode(
        rawJson: String,
        fallbackAppearance: AppAppearanceState = AppAppearanceState(),
        fallbackCalendar: CalendarSyncSettings = CalendarSyncSettings()
    ): Result<RelayDoSettingsBackup> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Backup file is empty." }
        val root = JSONObject(trimmed)
        require(root.has("appearance") || root.has("calendar")) {
            "Not a valid RelayDo settings backup file."
        }
        val schemaVersion = root.optInt("schemaVersion", RelayDoSettingsBackup.CURRENT_SCHEMA_VERSION)
        val exportedAt = root.optLong("exportedAtMillis", System.currentTimeMillis())

        val appObj = root.optJSONObject("appearance")
        val decodedAppearance = if (appObj != null) {
            fallbackAppearance.copy(
                themeMode = ThemeMode.fromName(appObj.optString("themeMode", fallbackAppearance.themeMode.name)),
                colorPreset = ColorPreset.fromName(appObj.optString("colorPreset", fallbackAppearance.colorPreset.name)),
                colorStyle = ColorStyle.fromName(appObj.optString("colorStyle", fallbackAppearance.colorStyle.name)),
                interfaceScale = appObj.optDouble("interfaceScale", fallbackAppearance.interfaceScale.toDouble())
                    .toFloat().takeIf { !it.isNaN() }?.coerceIn(0.90f, 1.05f) ?: fallbackAppearance.interfaceScale,
                textScale = appObj.optDouble("textScale", fallbackAppearance.textScale.toDouble())
                    .toFloat().takeIf { !it.isNaN() }?.coerceIn(0.85f, 1.20f) ?: fallbackAppearance.textScale,
                cardCornerStyle = CardCornerStyle.fromName(
                    appObj.optString("cardCornerStyle", fallbackAppearance.cardCornerStyle.name)
                ),
                showCardBorders = appObj.optBoolean("showCardBorders", fallbackAppearance.showCardBorders),
                showImportanceAccentBar = appObj.optBoolean(
                    "showImportanceAccentBar",
                    fallbackAppearance.showImportanceAccentBar
                ),
                compactTaskCards = appObj.optBoolean("compactTaskCards", fallbackAppearance.compactTaskCards),
                glassyNavBar = appObj.optBoolean("glassyNavBar", fallbackAppearance.glassyNavBar),
                liquidGlassEnabled = appObj.optBoolean("liquidGlassEnabled", fallbackAppearance.liquidGlassEnabled),
                glassIntensity = appObj.optDouble("glassIntensity", fallbackAppearance.glassIntensity.toDouble())
                    .toFloat().takeIf { !it.isNaN() }?.coerceIn(0.4f, 1.5f) ?: fallbackAppearance.glassIntensity,
                showTopBarHistoryButton = appObj.optBoolean(
                    "showTopBarHistoryButton",
                    fallbackAppearance.showTopBarHistoryButton
                ),
                useSystemFonts = appObj.optBoolean("useSystemFonts", fallbackAppearance.useSystemFonts),
                swipeTabsEnabled = appObj.optBoolean("swipeTabsEnabled", fallbackAppearance.swipeTabsEnabled),
                liveBackgroundSyncEnabled = appObj.optBoolean(
                    "liveBackgroundSyncEnabled",
                    fallbackAppearance.liveBackgroundSyncEnabled
                ),
                useImagesEnabled = appObj.optBoolean("useImagesEnabled", fallbackAppearance.useImagesEnabled),
                workManagerReminderEnabled = appObj.optBoolean(
                    "workManagerReminderEnabled",
                    fallbackAppearance.workManagerReminderEnabled
                ),
                workManagerIntervalHours = appObj.optInt(
                    "workManagerIntervalHours",
                    fallbackAppearance.workManagerIntervalHours
                ).coerceIn(1, 24),
                quietHoursEnabled = appObj.optBoolean(
                    "quietHoursEnabled",
                    fallbackAppearance.quietHoursEnabled
                ),
                quietHoursStartHour = appObj.optInt(
                    "quietHoursStartHour",
                    fallbackAppearance.quietHoursStartHour
                ).coerceIn(0, 23),
                quietHoursEndHour = appObj.optInt(
                    "quietHoursEndHour",
                    fallbackAppearance.quietHoursEndHour
                ).coerceIn(0, 23),
                preDueReminderMinutes = appObj.optInt(
                    "preDueReminderMinutes",
                    fallbackAppearance.preDueReminderMinutes
                ).coerceIn(0, 120)
            )
        } else fallbackAppearance

        val calObj = root.optJSONObject("calendar")
        val decodedCalendar = if (calObj != null) {
            // Preserve device-local calendar selection & bindings from the receiving phone
            fallbackCalendar.copy(
                defaultDurationMinutes = calObj.optInt(
                    "defaultDurationMinutes",
                    fallbackCalendar.defaultDurationMinutes
                ).coerceIn(15, 120),
                defaultReminderMinutes = calObj.optInt(
                    "defaultReminderMinutes",
                    fallbackCalendar.defaultReminderMinutes
                ).coerceIn(0, 120),
                conflictCheckEnabled = calObj.optBoolean(
                    "conflictCheckEnabled",
                    fallbackCalendar.conflictCheckEnabled
                ),
                syncSentTasksToo = calObj.optBoolean("syncSentTasksToo", fallbackCalendar.syncSentTasksToo),
                keepCompletedWithCheckmark = calObj.optBoolean(
                    "keepCompletedWithCheckmark",
                    fallbackCalendar.keepCompletedWithCheckmark
                )
            )
        } else fallbackCalendar

        RelayDoSettingsBackup(
            schemaVersion = schemaVersion,
            exportedAtMillis = exportedAt,
            appearance = decodedAppearance,
            calendar = decodedCalendar
        )
    }
}
