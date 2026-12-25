package com.example.integrations.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskStatus
import com.example.domain.policy.TaskAccessPolicy
import java.util.TimeZone
import kotlin.math.abs

@Immutable
data class DeviceCalendarInfo(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val accountType: String,
    val isPrimary: Boolean,
    val color: Int
) {
    val isGoogleCalendar: Boolean
        get() = accountType.equals("com.google", ignoreCase = true)
}

@Immutable
data class CalendarConflictInfo(
    val conflictingTitle: String,
    val conflictStartMillis: Long,
    val conflictEndMillis: Long,
    val suggestedNextFreeMillis: Long?
)

@Immutable
data class CalendarInboundChange(
    val task: SharedTask,
    val calendarEventId: Long,
    val calendarDueMillis: Long,
    val isAssigner: Boolean,
    val canProposeReschedule: Boolean
)

/**
 * Pure helper functions for conflict slot calculation + Android CalendarContract two-way sync.
 * Zero OAuth setup required — works offline with any Google Calendar synced to the phone.
 */
object CalendarSyncEngine {
    const val EXTENDED_PROP_TASK_ID = "relaydo_task_id"
    const val DRIFT_THRESHOLD_MS = 5L * 60L * 1000L // 5 minutes
    const val DEFAULT_LEAD_MINUTES_BEFORE_DUE = 30
    private const val STEP_MS = 15L * 60L * 1000L // 15-minute slot scan step
    private const val MAX_LOOKAHEAD_MS = 8L * 60L * 60L * 1000L // 8 hours

    /**
     * Computes the calendar event window ending RIGHT at the task due time:
     * e.g., a 5:00 PM due task blocks 4:30 PM – 5:00 PM (30 minutes before due).
     */
    fun computeEventWindow(dueMillis: Long, leadMinutes: Int = DEFAULT_LEAD_MINUTES_BEFORE_DUE): Pair<Long, Long> {
        val leadMs = leadMinutes.coerceIn(15, 120) * 60_000L
        return (dueMillis - leadMs) to dueMillis
    }

    fun hasCalendarPermission(context: Context): Boolean {
        val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        val write = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        return read && write
    }

    fun hasReadPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun listWritableCalendars(context: Context): List<DeviceCalendarInfo> {
        if (!hasReadPermission(context)) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL
        )
        val selection = "${CalendarContract.Calendars.VISIBLE} = 1 AND " +
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"
        val selectionArgs = arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString())

        val results = mutableListOf<DeviceCalendarInfo>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    results.add(
                        DeviceCalendarInfo(
                            id = cursor.getLong(0),
                            displayName = cursor.getString(1).orEmpty().ifBlank { "Calendar" },
                            accountName = cursor.getString(2).orEmpty(),
                            accountType = cursor.getString(3).orEmpty(),
                            isPrimary = cursor.getInt(4) == 1,
                            color = cursor.getInt(5)
                        )
                    )
                }
            }
        }
        return results.sortedWith(
            compareByDescending<DeviceCalendarInfo> { it.isGoogleCalendar }
                .thenByDescending { it.isPrimary }
                .thenBy { it.displayName.lowercase() }
        )
    }

    /**
     * Checks local calendar instances for scheduling conflicts overlapping the 30-min pre-due block
     * [dueMillis - durationMinutes, dueMillis]. Also computes the earliest open due time within 8 hours.
     */
    fun findConflict(
        context: Context,
        dueMillis: Long,
        durationMinutes: Int,
        excludeEventId: Long? = null
    ): CalendarConflictInfo? {
        if (!hasReadPermission(context) || dueMillis <= 0L) return null
        val durationMs = durationMinutes.coerceIn(15, 120) * 60_000L
        val (blockStart, _) = computeEventWindow(dueMillis, durationMinutes)
        val windowEnd = dueMillis + MAX_LOOKAHEAD_MS

        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, blockStart)
        ContentUris.appendId(uriBuilder, windowEnd)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.SELF_ATTENDEE_STATUS
        )

        val busy = mutableListOf<Triple<String, Long, Long>>()
        runCatching {
            context.contentResolver.query(
                uriBuilder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val eventId = cursor.getLong(0)
                    val title = cursor.getString(1).orEmpty().ifBlank { "Busy" }
                    val begin = cursor.getLong(2)
                    val end = cursor.getLong(3)
                    val allDay = cursor.getInt(4) == 1
                    val attendeeStatus = cursor.getInt(5)
                    if (allDay || end <= begin) continue
                    if (excludeEventId != null && eventId == excludeEventId) continue
                    if (attendeeStatus == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
                    busy.add(Triple(title, begin, end))
                }
            }
        }
        if (busy.isEmpty()) return null
        return computeConflictFromIntervals(dueMillis, durationMs, busy)
    }

    /** Pure, unit-testable overlap & next-free-due-time solver for the [dueMillis - durationMs, dueMillis] window. */
    fun computeConflictFromIntervals(
        dueMillis: Long,
        durationMs: Long,
        busyIntervals: List<Triple<String, Long, Long>>
    ): CalendarConflictInfo? {
        val targetStart = dueMillis - durationMs
        val hit = busyIntervals.firstOrNull { (_, start, end) ->
            targetStart < end && dueMillis > start
        } ?: return null

        var candidateDue = dueMillis + STEP_MS
        val limit = dueMillis + MAX_LOOKAHEAD_MS
        var suggested: Long? = null
        while (candidateDue <= limit) {
            val candStart = candidateDue - durationMs
            val overlaps = busyIntervals.any { (_, start, end) -> candStart < end && candidateDue > start }
            if (!overlaps) {
                suggested = candidateDue
                break
            }
            candidateDue += STEP_MS
        }
        return CalendarConflictInfo(
            conflictingTitle = hit.first,
            conflictStartMillis = hit.second,
            conflictEndMillis = hit.third,
            suggestedNextFreeMillis = suggested
        )
    }

    /**
     * Outbound sync (RelayDo -> CalendarContract):
     * Creates, updates, marks complete (✓ prefix, no reminder), or deletes bound calendar events.
     */
    fun syncTasksOutbound(
        context: Context,
        store: CalendarPreferencesStore,
        tasks: List<SharedTask>,
        currentUserId: String,
        activeGroupIds: Set<String>,
        groupsLoaded: Boolean,
        reconcileDeletions: Boolean = true
    ): Int {
        val settings = store.settings.value
        val calendarId = settings.selectedCalendarId ?: return 0
        if (!settings.enabled || !hasCalendarPermission(context)) return 0

        val bindings = store.loadBindings().toMutableMap()
        val resolver = context.contentResolver
        var changedCount = 0

        val candidateTasks = tasks.filter { task ->
            val groupOk = !groupsLoaded || task.groupId in activeGroupIds
            groupOk && (task.assigneeId == currentUserId || (settings.syncSentTasksToo && task.assignerId == currentUserId))
        }

        val seenIds = HashSet<String>(candidateTasks.size)
        for (task in candidateTasks) {
            if (task.id.isBlank()) continue
            seenIds.add(task.id)
            val status = task.statusEnum()
            val dueMs = task.dueMillis()
            val existing = bindings[task.id] ?: findBoundEventByExtendedProp(context, calendarId, task.id)?.let { eid ->
                CalendarTaskBinding(eid, 0L, "", "")
            }

            if (task.deleted || dueMs <= 0L || status == TaskStatus.REFUSED) {
                if (existing != null) {
                    deleteEvent(resolver, existing.eventId)
                    bindings.remove(task.id)
                    changedCount++
                }
                continue
            }

            if (status == TaskStatus.COMPLETED) {
                if (!settings.keepCompletedWithCheckmark) {
                    if (existing != null) {
                        deleteEvent(resolver, existing.eventId)
                        bindings.remove(task.id)
                        changedCount++
                    }
                    continue
                }
                val doneTitle = "✓ ${task.title}"
                if (existing != null &&
                    existing.lastSyncedStatus == TaskStatus.COMPLETED.name &&
                    existing.lastSyncedTitle == doneTitle
                ) {
                    continue
                }
                if (existing != null) {
                    updateEvent(
                        context = context,
                        eventId = existing.eventId,
                        title = doneTitle,
                        description = buildDescription(task, completed = true),
                        dueMillis = dueMs,
                        durationMinutes = settings.defaultDurationMinutes,
                        reminderMinutes = 0,
                        includeReminder = false // remove reminder once finished
                    )
                    bindings[task.id] = CalendarTaskBinding(
                        eventId = existing.eventId,
                        lastSyncedDueMillis = dueMs,
                        lastSyncedStatus = TaskStatus.COMPLETED.name,
                        lastSyncedTitle = doneTitle
                    )
                    changedCount++
                }
                continue
            }

            // Active (PENDING or RESCHEDULE_PROPOSED): block [dueMs - durationMinutes, dueMs] (default 30m before due)
            val eventTitle = "[RelayDo] ${task.title}"
            if (existing != null && eventExists(context, existing.eventId)) {
                val needsUpdate = existing.lastSyncedDueMillis != dueMs ||
                    existing.lastSyncedTitle != eventTitle ||
                    existing.lastSyncedStatus != status.name
                if (needsUpdate) {
                    updateEvent(
                        context = context,
                        eventId = existing.eventId,
                        title = eventTitle,
                        description = buildDescription(task, completed = false),
                        dueMillis = dueMs,
                        durationMinutes = settings.defaultDurationMinutes,
                        reminderMinutes = settings.defaultReminderMinutes,
                        includeReminder = true
                    )
                    bindings[task.id] = CalendarTaskBinding(
                        eventId = existing.eventId,
                        lastSyncedDueMillis = dueMs,
                        lastSyncedStatus = status.name,
                        lastSyncedTitle = eventTitle
                    )
                    changedCount++
                }
            } else {
                val newEventId = insertEvent(
                    context = context,
                    calendarId = calendarId,
                    taskId = task.id,
                    title = eventTitle,
                    description = buildDescription(task, completed = false),
                    dueMillis = dueMs,
                    durationMinutes = settings.defaultDurationMinutes,
                    reminderMinutes = settings.defaultReminderMinutes,
                    includeReminder = true
                )
                if (newEventId != null && newEventId > 0L) {
                    bindings[task.id] = CalendarTaskBinding(
                        eventId = newEventId,
                        lastSyncedDueMillis = dueMs,
                        lastSyncedStatus = status.name,
                        lastSyncedTitle = eventTitle
                    )
                    changedCount++
                }
            }
        }

        // Only purge stale bindings during a full foreground sync once team membership has loaded
        if (reconcileDeletions && groupsLoaded) {
            val staleKeys = bindings.keys.filter { it !in seenIds }
            staleKeys.forEach { taskId ->
                bindings[taskId]?.let { deleteEvent(resolver, it.eventId) }
                bindings.remove(taskId)
                changedCount++
            }
        }

        if (changedCount > 0) {
            store.saveBindings(bindings)
        }
        return changedCount
    }

    /**
     * Inbound two-way check (CalendarContract -> RelayDo):
     * Detects when the user dragged/edited a RelayDo event in Google Calendar by >= 5 minutes.
     * Surfaces proposals for user confirmation rather than silently bypassing team rules.
     */
    fun detectInboundChanges(
        context: Context,
        store: CalendarPreferencesStore,
        tasks: List<SharedTask>,
        currentUserId: String
    ): List<CalendarInboundChange> {
        val settings = store.settings.value
        if (!settings.enabled || !hasReadPermission(context)) return emptyList()
        val bindings = store.loadBindings()
        if (bindings.isEmpty()) return emptyList()

        val taskById = tasks.associateBy { it.id }
        val changes = mutableListOf<CalendarInboundChange>()

        bindings.forEach { (taskId, binding) ->
            val task = taskById[taskId] ?: return@forEach
            if (task.deleted) return@forEach
            val status = task.statusEnum()
            if (status != TaskStatus.PENDING && status != TaskStatus.RESCHEDULE_PROPOSED) return@forEach
            val eventDue = queryEventDueMillis(context, binding.eventId, settings.defaultDurationMinutes) ?: return@forEach
            val movedFromSynced = abs(eventDue - binding.lastSyncedDueMillis) >= DRIFT_THRESHOLD_MS
            val movedFromTask = abs(eventDue - task.dueMillis()) >= DRIFT_THRESHOLD_MS
            if (movedFromSynced && movedFromTask) {
                val isAssigner = task.assignerId == currentUserId
                val canPropose = TaskAccessPolicy.canRespondToTask(
                    task = task,
                    currentUserId = currentUserId,
                    isLeftTeam = false
                ) && task.rescheduleCount < TaskAccessPolicy.MAX_RESCHEDULE_REQUESTS
                if (isAssigner || canPropose) {
                    changes.add(
                        CalendarInboundChange(
                            task = task,
                            calendarEventId = binding.eventId,
                            calendarDueMillis = eventDue,
                            isAssigner = isAssigner,
                            canProposeReschedule = canPropose
                        )
                    )
                }
            }
        }
        return changes
    }

    fun revertEventToTaskDue(
        context: Context,
        store: CalendarPreferencesStore,
        task: SharedTask
    ) {
        val settings = store.settings.value
        if (!hasCalendarPermission(context)) return
        val bindings = store.loadBindings().toMutableMap()
        val binding = bindings[task.id] ?: return
        val dueMs = task.dueMillis().takeIf { it > 0L } ?: return
        updateEvent(
            context = context,
            eventId = binding.eventId,
            title = "[RelayDo] ${task.title}",
            description = buildDescription(task, completed = false),
            dueMillis = dueMs,
            durationMinutes = settings.defaultDurationMinutes,
            reminderMinutes = settings.defaultReminderMinutes,
            includeReminder = true
        )
        bindings[task.id] = binding.copy(lastSyncedDueMillis = dueMs)
        store.saveBindings(bindings)
    }

    private fun buildDescription(task: SharedTask, completed: Boolean): String = buildString {
        if (completed) appendLine("Completed in RelayDo")
        if (task.groupName.isNotBlank()) appendLine("Team: ${task.groupName}")
        appendLine("From: ${task.assignerName.ifBlank { "Teammate" }}")
        appendLine("Priority: ${task.importanceEnum().label}")
        if (task.description.isNotBlank()) {
            appendLine()
            appendLine(task.description.trim())
        }
        appendLine()
        append("Managed by RelayDo")
    }

    private fun insertEvent(
        context: Context,
        calendarId: Long,
        taskId: String,
        title: String,
        description: String,
        dueMillis: Long,
        durationMinutes: Int,
        reminderMinutes: Int,
        includeReminder: Boolean
    ): Long? = runCatching {
        val (eventStart, eventEnd) = computeEventWindow(dueMillis, durationMinutes)
        val clampedReminder = reminderMinutes.coerceIn(0, 120)
        val values = ContentValues().apply {
            put(CalendarContract.Events.DTSTART, eventStart)
            put(CalendarContract.Events.DTEND, eventEnd)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DESCRIPTION, description)
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            put(CalendarContract.Events.HAS_ALARM, if (includeReminder) 1 else 0)
        }
        val eventUri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            ?: return null
        val eventId = ContentUris.parseId(eventUri)
        if (includeReminder) {
            val remValues = ContentValues().apply {
                put(CalendarContract.Reminders.EVENT_ID, eventId)
                put(CalendarContract.Reminders.MINUTES, clampedReminder)
                put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
            }
            context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, remValues)
        }
        // Tag extended property so reinstalls/cache clears don't duplicate events
        val propValues = ContentValues().apply {
            put(CalendarContract.ExtendedProperties.EVENT_ID, eventId)
            put(CalendarContract.ExtendedProperties.NAME, EXTENDED_PROP_TASK_ID)
            put(CalendarContract.ExtendedProperties.VALUE, taskId)
        }
        runCatching {
            context.contentResolver.insert(CalendarContract.ExtendedProperties.CONTENT_URI, propValues)
        }
        eventId
    }.getOrNull()

    private fun updateEvent(
        context: Context,
        eventId: Long,
        title: String,
        description: String,
        dueMillis: Long,
        durationMinutes: Int,
        reminderMinutes: Int,
        includeReminder: Boolean
    ) {
        runCatching {
            val (eventStart, eventEnd) = computeEventWindow(dueMillis, durationMinutes)
            val clampedReminder = reminderMinutes.coerceIn(0, 120)
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            val values = ContentValues().apply {
                put(CalendarContract.Events.TITLE, title)
                put(CalendarContract.Events.DESCRIPTION, description)
                put(CalendarContract.Events.DTSTART, eventStart)
                put(CalendarContract.Events.DTEND, eventEnd)
                put(CalendarContract.Events.HAS_ALARM, if (includeReminder) 1 else 0)
            }
            context.contentResolver.update(uri, values, null, null)
            // Replace reminders cleanly
            context.contentResolver.delete(
                CalendarContract.Reminders.CONTENT_URI,
                "${CalendarContract.Reminders.EVENT_ID} = ?",
                arrayOf(eventId.toString())
            )
            if (includeReminder) {
                val remValues = ContentValues().apply {
                    put(CalendarContract.Reminders.EVENT_ID, eventId)
                    put(CalendarContract.Reminders.MINUTES, clampedReminder)
                    put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                }
                context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, remValues)
            }
        }
    }

    private fun deleteEvent(resolver: android.content.ContentResolver, eventId: Long) {
        runCatching {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            resolver.delete(uri, null, null)
        }
    }

    private fun eventExists(context: Context, eventId: Long): Boolean {
        val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(CalendarContract.Events._ID, CalendarContract.Events.DELETED),
                null,
                null,
                null
            )?.use { c ->
                c.moveToFirst() && c.getInt(1) == 0
            } ?: false
        }.getOrDefault(false)
    }

    /**
     * Reads DTEND (the task deadline represented by our [due - lead, due] event block),
     * falling back to DTSTART + durationMs if DTEND is missing.
     */
    private fun queryEventDueMillis(context: Context, eventId: Long, durationMinutes: Int): Long? {
        val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        val durationMs = durationMinutes.coerceIn(15, 120) * 60_000L
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(
                    CalendarContract.Events.DTEND,
                    CalendarContract.Events.DTSTART,
                    CalendarContract.Events.DELETED
                ),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst() && c.getInt(2) == 0) {
                    val end = c.getLong(0)
                    val start = c.getLong(1)
                    when {
                        end > 0L -> end
                        start > 0L -> start + durationMs
                        else -> null
                    }
                } else null
            }
        }.getOrNull()
    }

    private fun findBoundEventByExtendedProp(
        context: Context,
        calendarId: Long,
        taskId: String
    ): Long? {
        return runCatching {
            context.contentResolver.query(
                CalendarContract.ExtendedProperties.CONTENT_URI,
                arrayOf(CalendarContract.ExtendedProperties.EVENT_ID),
                "${CalendarContract.ExtendedProperties.NAME} = ? AND ${CalendarContract.ExtendedProperties.VALUE} = ?",
                arrayOf(EXTENDED_PROP_TASK_ID, taskId),
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    val eventId = c.getLong(0)
                    if (isEventInCalendar(context, eventId, calendarId)) return eventId
                }
                null
            }
        }.getOrNull()
    }

    private fun isEventInCalendar(context: Context, eventId: Long, calendarId: Long): Boolean {
        val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(CalendarContract.Events.CALENDAR_ID, CalendarContract.Events.DELETED),
                null,
                null,
                null
            )?.use { c ->
                c.moveToFirst() && c.getLong(0) == calendarId && c.getInt(1) == 0
            } ?: false
        }.getOrDefault(false)
    }
}
