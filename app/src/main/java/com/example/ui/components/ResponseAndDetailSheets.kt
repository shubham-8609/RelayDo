package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoNotDisturbAlt
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.RelayFormatters
import com.example.data.model.SharedTask
import com.example.data.model.TaskGroup
import com.example.data.model.TaskStatus
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefuseOrRescheduleSheet(
    task: SharedTask,
    busy: Boolean,
    onDismiss: () -> Unit,
    onRefuse: (reason: String) -> Unit,
    onProposeNewTime: (proposedDueAtMillis: Long, reason: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Suggest New Time, 1 = Refuse
    var proposedMillis by remember {
        mutableLongStateOf(
            maxOf(task.dueMillis(), System.currentTimeMillis()) + 2 * 60 * 60 * 1000L
        )
    }
    var reason by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Respond to Task",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "\"${task.title}\" • Currently due ${RelayFormatters.formatDateTime(task.dueAt)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = modeIndex == 0,
                    onClick = { modeIndex = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Rounded.EventRepeat, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("tab_suggest_time")
                ) {
                    Text("Suggest Time")
                }
                SegmentedButton(
                    selected = modeIndex == 1,
                    onClick = { modeIndex = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Rounded.DoNotDisturbAlt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("tab_refuse_task")
                ) {
                    Text("Refuse Task")
                }
            }

            if (modeIndex == 0) {
                Text("Proposed New Due Date & Time", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(RelayFormatters.formatDateOnlyMillis(proposedMillis))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(RelayFormatters.formatTimeOnlyMillis(proposedMillis))
                    }
                }
            }

            OutlinedTextField(
                value = reason,
                onValueChange = { if (it.length <= 240) reason = it },
                label = {
                    Text(if (modeIndex == 0) "Note for ${task.assignerName} (optional)" else "Reason for refusing (optional)")
                },
                placeholder = {
                    Text(
                        if (modeIndex == 0) "e.g. Finishing a meeting, can wrap up by 7 PM"
                        else "e.g. Out of town today"
                    )
                },
                maxLines = 3,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("respond_reason_input")
            )

            if (modeIndex == 0) {
                Button(
                    onClick = { onProposeNewTime(proposedMillis, reason.trim()) },
                    enabled = !busy,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirm_suggest_time_button")
                ) {
                    Icon(Icons.Rounded.EventRepeat, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Send New Due Time Proposal")
                }
            } else {
                Button(
                    onClick = { onRefuse(reason.trim()) },
                    enabled = !busy,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirm_refuse_button")
                ) {
                    Icon(Icons.Rounded.DoNotDisturbAlt, contentDescription = null)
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedAssigneeId by remember {
        mutableStateOf(
            group.memberUids.firstOrNull { it != task.assigneeId } ?: group.memberUids.firstOrNull().orEmpty()
        )
    }
    var dueAtMillis by remember {
        mutableLongStateOf(maxOf(task.dueMillis(), System.currentTimeMillis() + 60 * 60 * 1000L))
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Reassign Task", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Pick a teammate in ${group.name} and confirm the due time for \"${task.title}\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                group.memberUids.forEach { uid ->
                    val name = group.memberDisplayName(uid)
                    FilterChip(
                        selected = selectedAssigneeId == uid,
                        onClick = { selectedAssigneeId = uid },
                        label = { Text(if (uid == currentUserId) "$name (You)" else name) },
                        shape = CircleShape
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(RelayFormatters.formatDateOnlyMillis(dueAtMillis))
                }
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(RelayFormatters.formatTimeOnlyMillis(dueAtMillis))
                }
            }

            Button(
                onClick = { onReassign(selectedAssigneeId, dueAtMillis) },
                enabled = !busy && selectedAssigneeId.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailSheet(
    task: SharedTask,
    currentUserId: String,
    nowMillis: Long,
    onDismiss: () -> Unit,
    onComplete: () -> Unit,
    onRespond: () -> Unit,
    onNudgeNow: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAssignee = task.assigneeId == currentUserId
    val isAssigner = task.assignerId == currentUserId
    val status = task.statusEnum()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImportanceBadge(task.importanceEnum())
                SmallIconPill(
                    icon = categoryIcon(task.categoryEnum()),
                    text = task.categoryEnum().label,
                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                    content = MaterialTheme.colorScheme.onSurface
                )
                SmallIconPill(
                    icon = Icons.Rounded.Schedule,
                    text = task.cadenceEnum().label,
                    container = MaterialTheme.colorScheme.primaryContainer,
                    content = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Text(text = task.title, style = MaterialTheme.typography.headlineSmall)
            if (task.description.isNotBlank()) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailRow("Team", task.groupName)
                    DetailRow("Assigned By", task.assignerName)
                    DetailRow("Assigned To", task.assigneeName)
                    DetailRow("Assigned On", RelayFormatters.formatDateTime(task.createdAt))
                    DetailRow("Status", status.label)
                    DetailRow("Due Time", RelayFormatters.formatDateTime(task.dueAt))
                    if (status != TaskStatus.COMPLETED) {
                        DetailRow("Countdown", RelayFormatters.formatDueRelative(task.dueMillis(), nowMillis))
                    }
                    DetailRow(
                        "Delivery Alert",
                        if (task.notifyImmediately) "Immediate lockscreen alert" else "Quiet assignment (no alert)"
                    )
                    DetailRow(
                        "Refusal / Reschedule",
                        if (task.allowRefusal) "Allowed by assigner" else "Mandatory (locked)"
                    )
                    DetailRow(
                        "Persistent Overdue",
                        if (task.persistentOverdueEnabled) {
                            "Every ${task.intervalMinutesInt()} min after due time"
                        } else {
                            "Off"
                        }
                    )
                    if (task.overdueNudgeMessage.isNotBlank()) {
                        DetailRow("Overdue Note", "\"${task.overdueNudgeMessage}\"")
                    }
                    if (task.completedAt != null) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        DetailRow(
                            "Completed Timing",
                            RelayFormatters.formatCompletionTiming(task.completedAt, task.dueAt)
                        )
                    }
                    if (!task.refusalReason.isNullOrBlank()) {
                        DetailRow("Refusal Note", "\"${task.refusalReason}\"")
                    }
                    if (task.proposedDueAt != null) {
                        DetailRow("Proposed Time", RelayFormatters.formatDateTime(task.proposedDueAt))
                    }
                }
            }

            if (isAssignee && (status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onComplete()
                            onDismiss()
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Complete")
                    }
                    if (task.allowRefusal) {
                        FilledTonalButton(
                            onClick = {
                                onDismiss()
                                onRespond()
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) {
                            Text("Refuse / Time")
                        }
                    }
                }
            }

            val canDeleteTask = isAssigner ||
                (isAssignee && (status == TaskStatus.COMPLETED || status == TaskStatus.REFUSED))
            if (isAssigner || canDeleteTask) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isAssigner && (status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED)) {
                        FilledTonalButton(
                            onClick = {
                                onNudgeNow()
                                onDismiss()
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Nudge Now")
                        }
                    }
                    if (canDeleteTask) {
                        OutlinedButton(
                            onClick = onDelete,
                            shape = CircleShape,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("delete_task_button")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delete")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = if (label.contains("Time") || label == "Countdown") MonoFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
