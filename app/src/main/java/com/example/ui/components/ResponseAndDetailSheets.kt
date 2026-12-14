package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RelayFormatters
import com.example.data.model.SharedTask
import com.example.data.model.TaskGroup
import com.example.data.model.TaskStatus
import com.example.data.model.TaskTimelineEvent
import com.example.data.model.TaskTimelineEventType
import com.example.data.model.UiState
import com.example.domain.policy.TaskAccessPolicy
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.RelayTypeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefuseOrRescheduleSheet(
    task: SharedTask,
    busy: Boolean,
    onDismiss: () -> Unit,
    onRefuse: (reason: String) -> Unit,
    onProposeNewTime: (proposedDueAtMillis: Long, reason: String) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var modeIndex by rememberSaveable(task.id) { mutableIntStateOf(0) } // 0 = Suggest Time, 1 = Refuse
    var proposedMillis by rememberSaveable(task.id) {
        mutableLongStateOf(
            maxOf(task.dueMillis(), System.currentTimeMillis()) + 2 * 60 * 60 * 1000L
        )
    }
    var reason by rememberSaveable(task.id) { mutableStateOf("") }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = appearance.sheetCornerRadius, topEnd = appearance.sheetCornerRadius)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RelaySectionEyebrow("Response Options")
                Text(
                    text = "Respond to Task",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "\"${task.title}\" • Due ${RelayFormatters.formatDateTime(task.dueAt)}",
                    style = RelayTypeTokens.TabularCaption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            RelaySegmentedBar(
                options = listOf(0, 1),
                selected = modeIndex,
                labelOf = { if (it == 0) "Suggest New Time" else "Refuse Task" },
                accentOf = { if (it == 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary },
                onSelect = { modeIndex = it },
                modifier = Modifier.testTag("respond_mode_bar")
            )

            if (modeIndex == 0) {
                RelaySolidCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RelaySectionEyebrow("Proposed Due Date & Time")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RelayTonalButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                            ) {
                                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(RelayFormatters.formatDateOnlyMillis(proposedMillis), maxLines = 1)
                            }
                            RelayTonalButton(
                                onClick = { showTimePicker = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                            ) {
                                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(RelayFormatters.formatTimeOnlyMillis(proposedMillis), maxLines = 1)
                            }
                        }
                    }
                }
            }

            RelayTextField(
                value = reason,
                onValueChange = { if (it.length <= 240) reason = it },
                label = if (modeIndex == 0) "Note for ${task.assignerName} (optional)" else "Reason for refusing (optional)",
                placeholder = if (modeIndex == 0) "e.g. Finishing a meeting, can wrap up by 7 PM" else "e.g. Out of town today",
                singleLine = false,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("respond_reason_input")
            )

            if (modeIndex == 0) {
                RelayPrimaryButton(
                    onClick = { onProposeNewTime(proposedMillis, reason.trim()) },
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_suggest_time_button")
                ) {
                    Icon(Icons.Outlined.EventRepeat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Send New Due Time Proposal")
                }
            } else {
                RelayPrimaryButton(
                    onClick = { onRefuse(reason.trim()) },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_refuse_button")
                ) {
                    Icon(Icons.Outlined.DoNotDisturbOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Refuse Task & Notify ${task.assignerName}")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    if (showDatePicker) {
        RelayDatePickerDialog(
            initialMillis = proposedMillis,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                proposedMillis = it
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        RelayTimePickerDialog(
            initialMillis = proposedMillis,
            onDismiss = { showTimePicker = false },
            onTimeSelected = {
                proposedMillis = it
                showTimePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReassignTaskSheet(
    task: SharedTask,
    group: TaskGroup,
    currentUserId: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onReassign: (newAssigneeId: String, newDueAtMillis: Long) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Strictly enforce assigning only to teammates (never self)
    val eligibleTeammates = group.memberUids.filter { it != currentUserId }
    var selectedAssigneeId by rememberSaveable(task.id, group.id) {
        mutableStateOf(
            eligibleTeammates.firstOrNull { it != task.assigneeId }
                ?: eligibleTeammates.firstOrNull().orEmpty()
        )
    }
    var dueAtMillis by rememberSaveable(task.id) {
        mutableLongStateOf(maxOf(task.dueMillis(), System.currentTimeMillis() + 60 * 60 * 1000L))
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = appearance.sheetCornerRadius, topEnd = appearance.sheetCornerRadius)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RelaySectionEyebrow(group.name)
                Text(
                    text = "Reassign Task",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Pick another teammate and confirm the updated due time for \"${task.title}\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (eligibleTeammates.isEmpty()) {
                RelaySolidCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                ) {
                    Text(
                        text = "No other teammates are in ${group.name} yet. Invite someone before reassigning.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    eligibleTeammates.forEach { uid ->
                        RelayChip(
                            selected = selectedAssigneeId == uid,
                            onClick = { selectedAssigneeId = uid },
                            label = group.memberDisplayName(uid)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RelayTonalButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(RelayFormatters.formatDateOnlyMillis(dueAtMillis), maxLines = 1)
                }
                RelayTonalButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(RelayFormatters.formatTimeOnlyMillis(dueAtMillis), maxLines = 1)
                }
            }

            RelayPrimaryButton(
                onClick = { onReassign(selectedAssigneeId, dueAtMillis) },
                enabled = !busy && selectedAssigneeId.isNotBlank() && eligibleTeammates.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_reassign_button")
            ) {
                Text("Reassign & Notify")
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    if (showDatePicker) {
        RelayDatePickerDialog(
            initialMillis = dueAtMillis,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                dueAtMillis = it
                showDatePicker = false
            }
        )
    }
    if (showTimePicker) {
        RelayTimePickerDialog(
            initialMillis = dueAtMillis,
            onDismiss = { showTimePicker = false },
            onTimeSelected = {
                dueAtMillis = it
                showTimePicker = false
            }
        )
    }
}

/**
 * Rich, solid-card Task Detail Sheet featuring:
 * - Solid Hero Status Banner with top importance stripe & live tabular countdown/timing pill
 * - Visual Handoff Card (Assigner -> Assignee + Team)
 * - 3-Step Visual Progress Timeline (Assigned -> Due -> Outcome)
 * - Solid Grouped Delivery & Policy Card
 * - Adaptive Action Dock
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDetailSheet(
    task: SharedTask,
    currentUserId: String,
    nowMillis: Long,
    isLeftTeam: Boolean = false,
    timelineState: UiState<List<TaskTimelineEvent>> = UiState.Success(emptyList()),
    onDismiss: () -> Unit,
    onComplete: () -> Unit,
    onRespond: () -> Unit,
    onNudgeNow: () -> Unit,
    onDelete: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAssignee = task.assigneeId == currentUserId
    val isAssigner = task.assignerId == currentUserId
    val status = task.statusEnum()
    val importance = task.importanceEnum()
    val impAccent = importanceAccentColor(importance)
    val isOverdue = !task.deleted && !isLeftTeam && task.isOverdue(nowMillis)

    val statusColor = when {
        task.deleted -> MaterialTheme.colorScheme.error
        isLeftTeam -> MaterialTheme.colorScheme.error
        status == TaskStatus.COMPLETED -> Color(0xFF16A34A)
        status == TaskStatus.REFUSED -> MaterialTheme.colorScheme.error
        status == TaskStatus.RESCHEDULE_PROPOSED -> Color(0xFFF59E0B)
        else -> if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = appearance.sheetCornerRadius, topEnd = appearance.sheetCornerRadius)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Solid Hero Status & Editorial Title Card
            RelaySolidCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                borderColor = if (isOverdue) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outlineVariant
            ) {
                // Crisp importance accent top bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(impAccent)
                )

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Status & Metadata Badges
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (task.deleted) {
                            SmallIconPill(
                                icon = Icons.Outlined.DeleteOutline,
                                text = "Deleted",
                                container = MaterialTheme.colorScheme.errorContainer,
                                content = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        if (isLeftTeam && !task.deleted) {
                            SmallIconPill(
                                icon = Icons.AutoMirrored.Rounded.ExitToApp,
                                text = "Left Team",
                                container = MaterialTheme.colorScheme.errorContainer,
                                content = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        ImportanceBadge(importance)
                        SmallIconPill(
                            icon = categoryIcon(task.categoryEnum()),
                            text = task.categoryEnum().label,
                            container = MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = MaterialTheme.colorScheme.onSurface
                        )
                        SmallIconPill(
                            icon = Icons.Outlined.Repeat,
                            text = task.cadenceEnum().label,
                            container = MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            color = statusColor.copy(alpha = 0.14f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = when {
                                    task.deleted -> "Archived"
                                    isLeftTeam -> "Disabled"
                                    isOverdue && status == TaskStatus.PENDING -> "Overdue"
                                    else -> status.label
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Editorial Title + Description
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (task.description.isNotBlank()) {
                            Text(
                                text = task.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Live Tabular Countdown / Completion Timing Callout
                    Surface(
                        color = statusColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.75.dp, statusColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    task.deleted -> Icons.Outlined.DeleteOutline
                                    status == TaskStatus.COMPLETED -> Icons.Outlined.CheckCircle
                                    else -> Icons.Outlined.Alarm
                                },
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    task.deleted -> {
                                        val who = task.deletedByName?.takeIf { it.isNotBlank() } ?: "Teammate"
                                        val whenStr = RelayFormatters.formatDateTime(task.deletedAt)
                                        "Deleted by $who • $whenStr"
                                    }
                                    status == TaskStatus.COMPLETED && task.completedAt != null -> {
                                        RelayFormatters.formatCompletionTiming(task.completedAt, task.dueAt)
                                    }
                                    else -> {
                                        RelayFormatters.formatDueRelative(task.dueMillis(), nowMillis)
                                    }
                                },
                                style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.Bold),
                                color = statusColor
                            )
                        }
                    }
                }
            }

            // 2. Visual Handoff Card (Assigner -> Assignee + Team)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RelaySectionEyebrow("Assignment Handoff")
                RelaySolidCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            HandoffPersonPill(
                                role = "FROM",
                                name = if (isAssigner) "${task.assignerName} (You)" else task.assignerName,
                                accent = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "assigned to",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            HandoffPersonPill(
                                role = "TO",
                                name = if (isAssignee) "${task.assigneeName} (You)" else task.assigneeName,
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        RelayCardDivider(modifier = Modifier.padding(horizontal = 0.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = "Team",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = task.groupName,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 2b. Compact Lifecycle Metrics Strip
            val hasOriginalDueShift = task.originalDueAt != null &&
                task.dueAt != null &&
                task.originalDueAt.toDate().time != task.dueAt.toDate().time
            val hasRichMetrics = hasOriginalDueShift ||
                task.firstOpenedAt != null ||
                task.responseTimeMinutes != null ||
                task.completionDeltaMinutes != null ||
                task.nudgeCount > 0L ||
                task.rescheduleCount > 0L ||
                task.reassignmentCount > 0L

            if (hasRichMetrics) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RelaySectionEyebrow("Lifecycle Metrics")
                    RelaySolidCard {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (hasOriginalDueShift) {
                                LifecycleMetricPill(
                                    label = "ORIGINAL DUE",
                                    value = RelayFormatters.formatDateTime(task.originalDueAt)
                                )
                            }
                            if (task.firstOpenedAt != null) {
                                LifecycleMetricPill(
                                    label = "FIRST VIEWED",
                                    value = RelayFormatters.formatDateTime(task.firstOpenedAt)
                                )
                            }
                            if (task.responseTimeMinutes != null) {
                                LifecycleMetricPill(
                                    label = "RESPONSE TIME",
                                    value = RelayFormatters.formatDurationMinutes(task.responseTimeMinutes)
                                )
                            }
                            if (task.completionDeltaMinutes != null && status == TaskStatus.COMPLETED) {
                                LifecycleMetricPill(
                                    label = "COMPLETION",
                                    value = RelayFormatters.formatDeltaMinutes(task.completionDeltaMinutes),
                                    accent = if (task.completionDeltaMinutes >= 0L) Color(0xFF16A34A) else MaterialTheme.colorScheme.error
                                )
                            }
                            if (task.nudgeCount > 0L) {
                                LifecycleMetricPill(
                                    label = "NUDGES",
                                    value = task.nudgeCount.toString(),
                                    accent = Color(0xFFFB8C00)
                                )
                            }
                            if (task.rescheduleCount > 0L) {
                                LifecycleMetricPill(
                                    label = "RESCHEDULES",
                                    value = task.rescheduleCount.toString(),
                                    accent = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            if (task.reassignmentCount > 0L) {
                                LifecycleMetricPill(
                                    label = "REASSIGNED",
                                    value = "${task.reassignmentCount}x",
                                    accent = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }

            // 3. Live Chronological Event Timeline (Subcollection-backed)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val eventCount = (timelineState as? UiState.Success)?.data?.size ?: 0
                RelaySectionEyebrow(
                    if (eventCount > 0) "Event Timeline ($eventCount)" else "Event Timeline"
                )
                RelaySolidCard(modifier = Modifier.testTag("task_timeline_card")) {
                    AnimatedContent(
                        targetState = timelineState,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                        label = "taskTimelineTransition"
                    ) { state ->
                        when (state) {
                            is UiState.Loading -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Loading event timeline…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            else -> {
                                val timelineEvents = (state as? UiState.Success)?.data.orEmpty()
                                if (timelineEvents.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(0.dp)
                                    ) {
                                        timelineEvents.forEachIndexed { index, event ->
                                            val dotColor = timelineEventColor(event.typeEnum())
                                            val dueTransition = if (event.previousDueAt != null && event.newDueAt != null &&
                                                event.previousDueAt.toDate().time != event.newDueAt.toDate().time
                                            ) {
                                                "${RelayFormatters.formatDateTime(event.previousDueAt)} → ${RelayFormatters.formatDateTime(event.newDueAt)}"
                                            } else null

                                            TimelineMilestoneRow(
                                                title = event.summary,
                                                timestamp = "${event.typeEnum().label} • ${RelayFormatters.formatDateTime(event.createdAt)}",
                                                note = event.note,
                                                dueShift = dueTransition,
                                                dotColor = dotColor,
                                                showBottomLine = index < timelineEvents.lastIndex
                                            )
                                        }
                                    }
                                } else {
                                    // Fallback milestones when no subcollection entries exist yet
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(0.dp)
                                    ) {
                                        TimelineMilestoneRow(
                                            title = "Assigned by ${task.assignerName}",
                                            timestamp = RelayFormatters.formatDateTime(task.createdAt),
                                            dotColor = MaterialTheme.colorScheme.primary,
                                            showBottomLine = true
                                        )
                                        if (task.firstOpenedAt != null) {
                                            TimelineMilestoneRow(
                                                title = "Opened by ${task.assigneeName}",
                                                timestamp = RelayFormatters.formatDateTime(task.firstOpenedAt),
                                                dotColor = MaterialTheme.colorScheme.tertiary,
                                                showBottomLine = true
                                            )
                                        }
                                        TimelineMilestoneRow(
                                            title = "Scheduled Due Deadline",
                                            timestamp = RelayFormatters.formatDateTime(task.dueAt),
                                            dotColor = if (isOverdue && status != TaskStatus.COMPLETED) MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.secondary,
                                            showBottomLine = true
                                        )
                                        val (outcomeTitle, outcomeTime) = when {
                                            task.deleted -> "Deleted by ${task.deletedByName ?: "Teammate"}" to RelayFormatters.formatDateTime(task.deletedAt)
                                            status == TaskStatus.COMPLETED -> "Completed by ${task.assigneeName}" to RelayFormatters.formatDateTime(task.completedAt)
                                            status == TaskStatus.REFUSED -> "Refused by ${task.assigneeName}" to (task.refusalReason?.takeIf { it.isNotBlank() }?.let { "\"$it\"" } ?: "No reason provided")
                                            status == TaskStatus.RESCHEDULE_PROPOSED -> "New Time Suggested" to RelayFormatters.formatDateTime(task.proposedDueAt)
                                            else -> "Awaiting Completion" to if (isOverdue) "Past due — reminders active" else "Active"
                                        }
                                        TimelineMilestoneRow(
                                            title = outcomeTitle,
                                            timestamp = outcomeTime,
                                            dotColor = statusColor,
                                            showBottomLine = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Solid Grouped Delivery & Policy Card
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RelaySectionEyebrow("Delivery & Rules")
                RelaySolidCard {
                    RelayGroupedRow(
                        icon = if (task.notifyImmediately) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                        title = "Delivery Mode",
                        subtitle = if (task.notifyImmediately) "Immediate lockscreen alert" else "Quiet assignment (no alert)",
                        iconTint = if (task.notifyImmediately) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        showChevron = false
                    )
                    RelayCardDivider()
                    RelayGroupedRow(
                        icon = if (task.allowRefusal) Icons.Outlined.EventRepeat else Icons.Outlined.Lock,
                        title = "Refusal & Reschedule",
                        subtitle = if (task.allowRefusal) "Allowed — assignee can refuse or suggest a new time" else "Locked — mandatory task",
                        iconTint = if (task.allowRefusal) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        showChevron = false
                    )
                    RelayCardDivider()
                    RelayGroupedRow(
                        icon = Icons.Outlined.Alarm,
                        title = "Persistent Overdue Reminders",
                        subtitle = if (task.persistentOverdueEnabled) {
                            val base = "Repeats every ${task.intervalMinutesInt()} min after due time"
                            if (task.overdueNudgeMessage.isNotBlank()) "$base • \"${task.overdueNudgeMessage}\"" else base
                        } else {
                            "Disabled"
                        },
                        iconTint = if (task.persistentOverdueEnabled) Color(0xFFFB8C00) else MaterialTheme.colorScheme.onSurfaceVariant,
                        showChevron = false
                    )
                    if (!task.refusalReason.isNullOrBlank() && status != TaskStatus.REFUSED) {
                        RelayCardDivider()
                        RelayGroupedRow(
                            icon = Icons.Outlined.EventRepeat,
                            title = "Assignee Note",
                            subtitle = "\"${task.refusalReason}\"",
                            iconTint = MaterialTheme.colorScheme.tertiary,
                            showChevron = false
                        )
                    }
                }
            }

            // 5. Archived / Left-Team Notice + Policy-Driven Action Dock
            if (task.deleted) {
                RelaySolidCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Visibility,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "This task was archived & deleted on ${RelayFormatters.formatDateTime(task.deletedAt)}. Its timeline remains preserved for audit history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (isLeftTeam) {
                RelaySolidCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "You left ${task.groupName}. Completing, nudging, and reminders are disabled — you can safely delete this task.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            val canComplete = TaskAccessPolicy.canCompleteTask(task, currentUserId, isLeftTeam)
            val canRespond = TaskAccessPolicy.canRespondToTask(task, currentUserId, isLeftTeam)
            val canManageSent = TaskAccessPolicy.canManageSentTask(task, currentUserId, isLeftTeam)
            val canDeleteTask = TaskAccessPolicy.canDeleteTask(task, currentUserId, isLeftTeam)

            if (canComplete || canRespond) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canComplete) {
                        RelayPrimaryButton(
                            onClick = {
                                onComplete()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("detail_complete_button")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Complete")
                        }
                    }
                    if (canRespond) {
                        RelayTonalButton(
                            onClick = {
                                onDismiss()
                                onRespond()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("detail_respond_button")
                        ) {
                            Text("Refuse / Time")
                        }
                    }
                }
            }

            val showNudge = canManageSent && (status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED)
            if (showNudge || canDeleteTask) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showNudge) {
                        RelayTonalButton(
                            onClick = {
                                onNudgeNow()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_nudge_button")
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Nudge Now")
                        }
                    }
                    if (canDeleteTask) {
                        RelayOutlinedButton(
                            onClick = onDelete,
                            contentColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("delete_task_button")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isLeftTeam) "Delete Task" else "Delete")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun HandoffPersonPill(
    role: String,
    name: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = RelayFormatters.initials(name),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = role,
                style = RelayTypeTokens.SectionEyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun timelineEventColor(type: TaskTimelineEventType): Color = when (type) {
    TaskTimelineEventType.CREATED -> MaterialTheme.colorScheme.primary
    TaskTimelineEventType.OPENED -> MaterialTheme.colorScheme.tertiary
    TaskTimelineEventType.NUDGED -> Color(0xFFFB8C00)
    TaskTimelineEventType.RESCHEDULE_PROPOSED -> Color(0xFFF59E0B)
    TaskTimelineEventType.RESCHEDULE_APPROVED -> Color(0xFF16A34A)
    TaskTimelineEventType.RESCHEDULE_DECLINED -> MaterialTheme.colorScheme.secondary
    TaskTimelineEventType.REASSIGNED -> MaterialTheme.colorScheme.secondary
    TaskTimelineEventType.COMPLETED -> Color(0xFF16A34A)
    TaskTimelineEventType.REFUSED -> MaterialTheme.colorScheme.error
    TaskTimelineEventType.SOFT_DELETED -> MaterialTheme.colorScheme.error
}

@Composable
private fun LifecycleMetricPill(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = RelayTypeTokens.SectionEyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}

@Composable
private fun TimelineMilestoneRow(
    title: String,
    timestamp: String,
    dotColor: Color,
    showBottomLine: Boolean,
    note: String? = null,
    dueShift: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(16.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            if (showBottomLine) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(if (!note.isNullOrBlank() || !dueShift.isNullOrBlank()) 48.dp else 32.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (showBottomLine) 12.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = timestamp,
                style = RelayTypeTokens.TabularCaption,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!dueShift.isNullOrBlank()) {
                Text(
                    text = dueShift,
                    style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.SemiBold),
                    color = dotColor
                )
            }
            if (!note.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "\"$note\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
