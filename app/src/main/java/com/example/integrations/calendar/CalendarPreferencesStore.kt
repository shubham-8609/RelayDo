package com.example.integrations.calendar

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

@Immutable
data class CalendarSyncSettings(
    val enabled: Boolean = false,
    val selectedCalendarId: Long? = null,
    val selectedCalendarName: String = "",
    val defaultDurationMinutes: Int = 30,
    val defaultReminderMinutes: Int = 0, // Alert right at event start (30 min before task due time)
    val conflictCheckEnabled: Boolean = true,
    val syncSentTasksToo: Boolean = false,
    val keepCompletedWithCheckmark: Boolean = true
)

@Immutable
data class CalendarTaskBinding(
    val eventId: Long,
    val lastSyncedDueMillis: Long,
    val lastSyncedStatus: String,
    val lastSyncedTitle: String
)

/**
 * Per-device Google Calendar (CalendarContract) sync preferences & taskId -> eventId bindings.
 * Stored locally so Firestore schema & security rules stay untouched.
 */
class CalendarPreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<CalendarSyncSettings> = _settings.asStateFlow()

    private fun loadSettings(): CalendarSyncSettings = CalendarSyncSettings(
        enabled = prefs.getBoolean(KEY_ENABLED, false),
        selectedCalendarId = prefs.getLong(KEY_CALENDAR_ID, -1L).takeIf { it > 0L },
        selectedCalendarName = prefs.getString(KEY_CALENDAR_NAME, "").orEmpty(),
        defaultDurationMinutes = prefs.getInt(KEY_DURATION_MIN, 30).coerceIn(15, 120),
        defaultReminderMinutes = prefs.getInt(KEY_REMINDER_MIN, 0).coerceIn(0, 120),
        conflictCheckEnabled = prefs.getBoolean(KEY_CONFLICT_CHECK, true),
        syncSentTasksToo = prefs.getBoolean(KEY_SYNC_SENT, false),
        keepCompletedWithCheckmark = prefs.getBoolean(KEY_KEEP_COMPLETED, true)
    )

    fun update(transform: (CalendarSyncSettings) -> CalendarSyncSettings) {
        val previous = _settings.value
        val next = transform(previous).let {
            it.copy(
                defaultDurationMinutes = it.defaultDurationMinutes.coerceIn(15, 120),
                defaultReminderMinutes = it.defaultReminderMinutes.coerceIn(0, 120)
            )
        }
        _settings.value = next
        if (previous.selectedCalendarId != null &&
            next.selectedCalendarId != null &&
            previous.selectedCalendarId != next.selectedCalendarId
        ) {
            clearBindings()
        }
        prefs.edit()
            .putBoolean(KEY_ENABLED, next.enabled)
            .putLong(KEY_CALENDAR_ID, next.selectedCalendarId ?: -1L)
            .putString(KEY_CALENDAR_NAME, next.selectedCalendarName)
            .putInt(KEY_DURATION_MIN, next.defaultDurationMinutes)
            .putInt(KEY_REMINDER_MIN, next.defaultReminderMinutes)
            .putBoolean(KEY_CONFLICT_CHECK, next.conflictCheckEnabled)
            .putBoolean(KEY_SYNC_SENT, next.syncSentTasksToo)
            .putBoolean(KEY_KEEP_COMPLETED, next.keepCompletedWithCheckmark)
            .apply()
    }

    @Synchronized
    fun loadBindings(): Map<String, CalendarTaskBinding> {
        val raw = prefs.getString(KEY_BINDINGS_JSON, null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = LinkedHashMap<String, CalendarTaskBinding>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val taskId = keys.next()
                val obj = root.optJSONObject(taskId) ?: continue
                val eventId = obj.optLong("eventId", -1L)
                if (eventId > 0L) {
                    result[taskId] = CalendarTaskBinding(
                        eventId = eventId,
                        lastSyncedDueMillis = obj.optLong("due", 0L),
                        lastSyncedStatus = obj.optString("status", ""),
                        lastSyncedTitle = obj.optString("title", "")
                    )
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    @Synchronized
    fun saveBindings(bindings: Map<String, CalendarTaskBinding>) {
        val root = JSONObject()
        bindings.forEach { (taskId, binding) ->
            root.put(
                taskId,
                JSONObject().apply {
                    put("eventId", binding.eventId)
                    put("due", binding.lastSyncedDueMillis)
                    put("status", binding.lastSyncedStatus)
                    put("title", binding.lastSyncedTitle)
                }
            )
        }
        prefs.edit().putString(KEY_BINDINGS_JSON, root.toString()).apply()
    }

    @Synchronized
    fun clearBindings() {
        prefs.edit().remove(KEY_BINDINGS_JSON).apply()
    }

    companion object {
        private const val PREFS_NAME = "relaydo_calendar_sync_prefs"
        private const val KEY_ENABLED = "cal_sync_enabled"
        private const val KEY_CALENDAR_ID = "cal_selected_id"
        private const val KEY_CALENDAR_NAME = "cal_selected_name"
        private const val KEY_DURATION_MIN = "cal_duration_min"
        private const val KEY_REMINDER_MIN = "cal_reminder_min"
        private const val KEY_CONFLICT_CHECK = "cal_conflict_check"
        private const val KEY_SYNC_SENT = "cal_sync_sent"
        private const val KEY_KEEP_COMPLETED = "cal_keep_completed_checkmark"
        private const val KEY_BINDINGS_JSON = "cal_task_bindings"
    }
}
