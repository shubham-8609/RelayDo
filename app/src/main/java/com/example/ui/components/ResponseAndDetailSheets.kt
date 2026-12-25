package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ButtonDefaults
import com.example.ui.components.RelayLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.RelayFormatters
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskCadence
import com.example.domain.model.TaskGroup
import com.example.domain.model.TaskImportance
import com.example.domain.model.TaskStatus
import com.example.domain.model.TaskTimelineEvent
import com.example.domain.model.TaskTimelineEventType
import com.example.domain.model.UiState
import com.example.domain.policy.TaskAccessPolicy
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.ProvideRelayScaledDensity
import com.example.ui.theme.RelayTypeTokens
import com.example.ui.theme.relaySuccessColor
import com.example.ui.theme.relayWarningColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefuseOrRescheduleSheet(
    task: SharedTask,
    busy: Boolean,
    extensionLimitReached: Boolean = false,
    onDismiss: () -> Unit,
    onRefuse: (reason: String) -> Unit,
    onProposeNewTime: (proposedDueAtMillis: Long, reason: String) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var modeIndex by rememberSaveable(task.id) {
        mutableIntStateOf(if (extensionLimitReached) 1 else 0) // 0 = Suggest Time, 1 = Refuse
    }
    LaunchedEffect(extensionLimitReached) {
        if (extensionLimitReached && modeIndex == 0) {
            modeIndex = 1
        }
    }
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
        ProvideRelayScaledDensity(contentColor = MaterialTheme.colorScheme.onSurface) {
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
                if (extensionLimitReached) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("extension_limit_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Extension limit reached",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "You already asked for more time twice and ${task.assignerName} kept the original deadline. You can complete this task or switch to Refuse Task.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                } else {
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
            }

            if (modeIndex == 1 || !extensionLimitReached) {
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
            }

            if (modeIndex == 0) {
                RelayPrimaryButton(
                    onClick = { onProposeNewTime(proposedMillis, reason.trim()) },
                    enabled = !busy && !extensionLimitReached,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_suggest_time_button")
                ) {
                    Icon(Icons.Outlined.EventRepeat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (extensionLimitReached) "Extension Limit Reached" else "Send New Due Time Proposal")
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
        ProvideRelayScaledDensity(contentColor = MaterialTheme.colorScheme.onSurface) {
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
    onDelete: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onApproveReschedule: (() -> Unit)? = null,
    onDeclineReschedule: (() -> Unit)? = null,
    onReassign: (() -> Unit)? = null,
    onQueueNextCycle: (() -> Unit)? = null
) {
    val appearance = LocalAppAppearance.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAssignee = task.assigneeId == currentUserId
    val isAssigner = task.assignerId == currentUserId
    val status = task.statusEnum()
    val importance = task.importanceEnum()
    val impAccent = importanceAccentColor(importance)
    val isOverdue = !task.deleted && !isLeftTeam && task.isOverdue(nowMillis)
    val successColor = relaySuccessColor()
    val warningColor = relayWarningColor()

    val statusColor = when {
        task.deleted -> MaterialTheme.colorScheme.error
        isLeftTeam -> MaterialTheme.colorScheme.error
        status == TaskStatus.COMPLETED -> successColor
        status == TaskStatus.REFUSED -> MaterialTheme.colorScheme.error
        status == TaskStatus.RESCHEDULE_PROPOSED -> warningColor
        else -> if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = appearance.sheetCornerRadius, topEnd = appearance.sheetCornerRadius)
    ) {
        ProvideRelayScaledDensity(contentColor = MaterialTheme.colorScheme.onSurface) {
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
                    // Status & Metadata Badges (tap any badge to view its explanation card below)
                    var selectedBadge by rememberSaveable(task.id) { mutableStateOf<String?>(null) }
                    fun toggleBadge(key: String) {
                        selectedBadge = if (selectedBadge == key) null else key
                    }

                    val statusLabelText = when {
                        task.deleted -> "Archived"
                        isLeftTeam -> "Disabled"
                        isOverdue && status == TaskStatus.PENDING -> "Overdue"
                        else -> status.label
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (task.deleted) {
                            SmallIconPill(
                                icon = Icons.Outlined.DeleteOutline,
                                text = "Deleted",
                                container = MaterialTheme.colorScheme.errorContainer,
                                content = MaterialTheme.colorScheme.onErrorContainer,
                                onClick = { toggleBadge("deleted") }
                            )
                        }
                        if (isLeftTeam && !task.deleted) {
                            SmallIconPill(
                                icon = Icons.AutoMirrored.Rounded.ExitToApp,
                                text = "Left Team",
                                container = MaterialTheme.colorScheme.errorContainer,
                                content = MaterialTheme.colorScheme.onErrorContainer,
                                onClick = { toggleBadge("left_team") }
                            )
                        }
                        ImportanceBadge(
                            importance = importance,
                            onClick = { toggleBadge("importance") }
                        )
                        SmallIconPill(
                            icon = categoryIcon(task.categoryEnum()),
                            text = task.categoryEnum().label,
                            container = MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = MaterialTheme.colorScheme.onSurface,
                            onClick = { toggleBadge("category") }
                        )
                        SmallIconPill(
                            icon = Icons.Outlined.Repeat,
                            text = task.cadenceEnum().label,
                            container = MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = MaterialTheme.colorScheme.onSurface,
                            onClick = { toggleBadge("cadence") }
                        )
                        Surface(
                            color = statusColor.copy(alpha = 0.14f),
                            shape = CircleShape,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { toggleBadge("status") }
                                .testTag("detail_status_badge")
                        ) {
                            Text(
                                text = statusLabelText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = selectedBadge != null,
                        enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                        exit = shrinkVertically(tween(140)) + fadeOut(tween(110))
                    ) {
                        val badgeInfo = detailBadgeExplanation(
                            badgeKey = selectedBadge,
                            task = task,
                            statusLabel = statusLabelText,
                            isLeftTeam = isLeftTeam,
                            isOverdue = isOverdue
                        )
                        if (badgeInfo != null) {
                            BadgeInfoCallout(
                                title = badgeInfo.first,
                                stateLabel = badgeInfo.second,
                                description = badgeInfo.third,
                                onDismiss = { selectedBadge = null }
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
                            ExpandableDescriptionText(
                                text = task.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                collapsedMaxLines = 4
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
                                name = if (isAssigner) "You" else task.assignerName,
                                avatarName = task.assignerName,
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
                                name = if (isAssignee) "You" else task.assigneeName,
                                avatarName = task.assigneeName,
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
                                    accent = if (task.completionDeltaMinutes >= 0L) successColor else MaterialTheme.colorScheme.error
                                )
                            }
                            if (task.nudgeCount > 0L) {
                                LifecycleMetricPill(
                                    label = "NUDGES",
                                    value = task.nudgeCount.toString(),
                                    accent = warningColor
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

            // 3. Collapsible Live Chronological Event Timeline (hidden by default to keep details compact)
            var showEventTimeline by rememberSaveable(task.id) { mutableStateOf(false) }
            val timelineHeaderChevron by animateFloatAsState(
                targetValue = if (showEventTimeline) 180f else 0f,
                animationSpec = tween(180),
                label = "timelineHeaderChevron"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val eventCount = (timelineState as? UiState.Success)?.data?.size ?: 0
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showEventTimeline = !showEventTimeline }
                        .testTag("toggle_event_timeline_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                showEventTimeline && eventCount > 0 -> "Hide event timeline ($eventCount)"
                                showEventTimeline -> "Hide event timeline"
                                eventCount > 0 -> "Show event timeline ($eventCount)"
                                else -> "Show event timeline"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (showEventTimeline) "Collapse event timeline" else "Expand event timeline",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(timelineHeaderChevron)
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showEventTimeline,
                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                ) {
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
                                    RelayLoadingIndicator(
                                        strokeWidth = 2.5.dp,
                                        size = 18.dp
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
                                    var timelineExpanded by rememberSaveable(task.id) { mutableStateOf(false) }
                                    val canCollapse = timelineEvents.size > 2
                                    val visibleEvents = if (!canCollapse || timelineExpanded) {
                                        timelineEvents
                                    } else {
                                        timelineEvents.takeLast(2)
                                    }
                                    val chevronRotation by animateFloatAsState(
                                        targetValue = if (timelineExpanded) 180f else 0f,
                                        animationSpec = tween(180),
                                        label = "timelineToggleRotation"
                                    )

                                    Column(
                                        modifier = Modifier
                                            .padding(16.dp)
                                            .animateContentSize(tween(200)),
                                        verticalArrangement = Arrangement.spacedBy(0.dp)
                                    ) {
                                        visibleEvents.forEachIndexed { index, event ->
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
                                                showBottomLine = index < visibleEvents.lastIndex
                                            )
                                        }

                                        if (canCollapse) {
                                            Spacer(Modifier.height(10.dp))
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shape = CircleShape,
                                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { timelineExpanded = !timelineExpanded }
                                                    .testTag("timeline_show_more_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = if (timelineExpanded) {
                                                            "Show less"
                                                        } else {
                                                            "Show more (${timelineEvents.size - 2} earlier)"
                                                        },
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .rotate(chevronRotation)
                                                    )
                                                }
                                            }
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
            }

            // 4. Collapsible Solid Grouped Delivery & Policy Card (hidden by default to save space)
            var showDeliveryRules by rememberSaveable(task.id) { mutableStateOf(false) }
            val deliveryChevronRotation by animateFloatAsState(
                targetValue = if (showDeliveryRules) 180f else 0f,
                animationSpec = tween(180),
                label = "deliveryRulesChevron"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showDeliveryRules = !showDeliveryRules }
                        .testTag("toggle_delivery_rules_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showDeliveryRules) "Hide delivery & rules" else "Show delivery & rules",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (showDeliveryRules) "Collapse delivery and rules" else "Expand delivery and rules",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(deliveryChevronRotation)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showDeliveryRules,
                    enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                ) {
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
                            iconTint = if (task.persistentOverdueEnabled) warningColor else MaterialTheme.colorScheme.onSurfaceVariant,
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
            val canEditSent = TaskAccessPolicy.canEditSentTask(task, currentUserId, isLeftTeam)
            val canNudgeSent = TaskAccessPolicy.canNudgeSentTask(task, currentUserId, isLeftTeam)
            val canDeleteTask = TaskAccessPolicy.canDeleteTask(task, currentUserId, isLeftTeam)

            if (canManageSent && status == TaskStatus.RESCHEDULE_PROPOSED && task.proposedDueAt != null &&
                onApproveReschedule != null && onDeclineReschedule != null
            ) {
                RelaySolidCard(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventRepeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Proposed: ${RelayFormatters.formatDateTime(task.proposedDueAt)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (!task.proposedReason.isNullOrBlank()) {
                            Text(
                                text = "\"${task.proposedReason}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RelayPrimaryButton(
                                onClick = {
                                    onApproveReschedule()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("detail_approve_reschedule_button")
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Approve", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                            RelayOutlinedButton(
                                onClick = {
                                    onDeclineReschedule()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("detail_decline_reschedule_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Keep Time", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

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
                        val extLimitReached = (timelineState as? UiState.Success)?.data
                            ?.let { TaskAccessPolicy.hasReachedExtensionLimit(task, it) } == true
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
                            Text(if (extLimitReached) "Refuse Task" else "Refuse / Time")
                        }
                    }
                }
            }

            if (canManageSent && status == TaskStatus.REFUSED && onReassign != null) {
                RelayPrimaryButton(
                    onClick = {
                        onDismiss()
                        onReassign()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("detail_reassign_button")
                ) {
                    Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reassign Task")
                }
            }

            if (canManageSent && status == TaskStatus.COMPLETED && task.cadenceEnum() != TaskCadence.ONCE && onQueueNextCycle != null) {
                RelayTonalButton(
                    onClick = {
                        onQueueNextCycle()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("detail_next_cycle_button")
                ) {
                    Icon(Icons.Outlined.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Queue Next ${task.cadenceEnum().label} Cycle")
                }
            }

            val showNudge = canNudgeSent
            val editAction = onEdit
            val showEdit = canEditSent && editAction != null
            if (showNudge || showEdit || canDeleteTask) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showNudge) {
                        val nudgeCooldownSecs = rememberNudgeCooldownSeconds(task)
                        val canTapNudge = nudgeCooldownSecs == 0
                        RelayTonalButton(
                            onClick = {
                                onNudgeNow()
                                onDismiss()
                            },
                            enabled = canTapNudge,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_nudge_button")
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (canTapNudge) "Nudge Now" else "Nudge (${nudgeCooldownSecs}s)",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (editAction != null && canEditSent) {
                        RelayOutlinedButton(
                            onClick = {
                                onDismiss()
                                editAction()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_edit_button")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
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
                            Text(if (isLeftTeam) "Delete Task" else "Delete", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
        }
    }
}

@Composable
private fun HandoffPersonPill(
    role: String,
    name: String,
    accent: Color,
    avatarName: String = name,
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
                text = RelayFormatters.initials(avatarName),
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
    TaskTimelineEventType.EDITED -> MaterialTheme.colorScheme.primary
    TaskTimelineEventType.NUDGED -> relayWarningColor()
    TaskTimelineEventType.RESCHEDULE_PROPOSED -> relayWarningColor()
    TaskTimelineEventType.RESCHEDULE_APPROVED -> relaySuccessColor()
    TaskTimelineEventType.RESCHEDULE_DECLINED -> MaterialTheme.colorScheme.secondary
    TaskTimelineEventType.REASSIGNED -> MaterialTheme.colorScheme.secondary
    TaskTimelineEventType.COMPLETED -> relaySuccessColor()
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

private fun detailBadgeExplanation(
    badgeKey: String?,
    task: SharedTask,
    statusLabel: String,
    isLeftTeam: Boolean,
    isOverdue: Boolean
): Triple<String, String, String>? = when (badgeKey) {
    "deleted" -> Triple(
        "Deleted Task",
        "Archived",
        "This task was deleted from active boards. Completion, editing, and alert reminders are turned off while its record stays in history."
    )
    "left_team" -> Triple(
        "Left Team",
        "Disabled",
        "You are no longer a member of ${task.groupName}, so completing, nudging, and deadline reminders for this task are paused."
    )
    "importance" -> {
        val imp = task.importanceEnum()
        val desc = when (imp) {
            TaskImportance.LOW -> "Routine urgency with gentle notifications and standard scheduling priority."
            TaskImportance.MEDIUM -> "Balanced everyday priority with standard due-time alerts and reminders."
            TaskImportance.HIGH -> "Elevated priority highlighted in warm amber so it stands out in the assignee's queue."
            TaskImportance.URGENT -> "Highest urgency — prioritized with red alert accents and high-impact notifications (enable Persistent Overdue Reminders for repeating past-due alarms)."
        }
        Triple("Importance", imp.label, desc)
    }
    "category" -> {
        val cat = task.categoryEnum()
        Triple(
            "Category",
            cat.label,
            "Organizes this task under ${cat.label} so assigners and assignees can filter and track work by context."
        )
    }
    "cadence" -> {
        val cadence = task.cadenceEnum()
        val desc = when (cadence) {
            TaskCadence.ONCE -> "One-time task that closes permanently once marked completed."
            TaskCadence.DAILY -> "Daily recurring schedule — once completed, the assigner can queue the next day's cycle in one tap."
            TaskCadence.WEEKLY -> "Weekly recurring schedule — once completed, the next week's handoff can be queued directly."
        }
        Triple("Schedule Cadence", cadence.label, desc)
    }
    "status" -> {
        val status = task.statusEnum()
        val desc = when {
            task.deleted -> "Archived after deletion — read-only record retained in task history."
            isLeftTeam -> "Disabled because you are no longer an active member of ${task.groupName}."
            status == TaskStatus.COMPLETED -> "Marked done by ${task.assigneeName}. Both sides have an updated completion record."
            status == TaskStatus.REFUSED -> "${task.assigneeName} declined this task, so editing and nudging are disabled — the assigner can reassign it."
            status == TaskStatus.RESCHEDULE_PROPOSED -> "${task.assigneeName} suggested a different deadline and is waiting for approval."
            isOverdue -> "Past its scheduled due time and still active — reminders stay enabled until completed."
            else -> "Waiting on ${task.assigneeName} to complete before ${RelayFormatters.formatDateTime(task.dueAt)}."
        }
        Triple("Current Status", statusLabel, desc)
    }
    else -> null
}

@Composable
private fun BadgeInfoCallout(
    title: String,
    stateLabel: String,
    description: String,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detail_badge_explanation_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Hide badge info",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
