package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.RelayFormatters
import com.example.data.model.TaskCadence
import com.example.data.model.TaskCategory
import com.example.data.model.TaskGroup
import com.example.data.model.TaskImportance
import com.example.ui.components.RelayChip
import com.example.ui.components.RelayConfirmDialog
import com.example.ui.components.RelayDatePickerDialog
import com.example.ui.components.RelayOutlinedButton
import com.example.ui.components.RelayPrimaryButton
import com.example.ui.components.RelaySwitch
import com.example.ui.components.RelayTextField
import com.example.ui.components.RelayTimePickerDialog
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.LocalAppAppearance

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssignTaskScreen(
    groups: List<TaskGroup>,
    preselectedGroupId: String?,
    currentUserId: String,
    busy: Boolean,
    onBack: () -> Unit,
    onCreateTask: (
        group: TaskGroup,
        assigneeId: String,
        title: String,
        description: String,
        importance: TaskImportance,
        category: TaskCategory,
        cadence: TaskCadence,
        dueAtMillis: Long,
        allowRefusal: Boolean,
        persistentOverdueEnabled: Boolean,
        overdueIntervalMinutes: Int,
        overdueNudgeMessage: String,
        notifyImmediately: Boolean
    ) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val cardShape = RoundedCornerShape(appearance.cardCornerRadius)

    var selectedGroupId by remember {
        mutableStateOf(
            preselectedGroupId?.takeIf { id -> groups.any { it.id == id } }
                ?: groups.firstOrNull()?.id.orEmpty()
        )
    }
    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId } ?: groups.firstOrNull()

    var selectedAssigneeId by remember(selectedGroup?.id) {
        mutableStateOf(
            selectedGroup?.memberUids?.firstOrNull { it != currentUserId }
                ?: selectedGroup?.memberUids?.firstOrNull().orEmpty()
        )
    }

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var importance by remember { mutableStateOf(TaskImportance.HIGH) }
    var category by remember { mutableStateOf(TaskCategory.PRODUCTIVITY) }
    var cadence by remember { mutableStateOf(TaskCadence.ONCE) }

    val initialDue = remember { System.currentTimeMillis() + 2 * 60 * 60 * 1000L }
    var dueAtMillis by remember { mutableLongStateOf(initialDue) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    var notifyImmediately by remember { mutableStateOf(true) }
    var allowRefusal by remember { mutableStateOf(true) }
    var persistentOverdue by remember { mutableStateOf(true) }
    var overdueIntervalMinutes by remember { mutableIntStateOf(15) }
    var customMinutesText by remember { mutableStateOf("15") }
    var nudgeMessage by remember { mutableStateOf("") }

    var showExitConfirmDialog by remember { mutableStateOf(false) }

    val hasUnsavedDraft = title.isNotBlank() ||
        description.isNotBlank() ||
        nudgeMessage.isNotBlank() ||
        dueAtMillis != initialDue

    fun attemptExit() {
        if (hasUnsavedDraft && !busy) {
            showExitConfirmDialog = true
        } else {
            onBack()
        }
    }

    // Intercept system back button so accidental back never loses typed task draft
    BackHandler { attemptExit() }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = if (appearance.liquidGlassEnabled && !appearance.isMiui) Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                ),
                navigationIcon = {
                    IconButton(
                        onClick = { attemptExit() },
                        modifier = Modifier.testTag("assign_task_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Assign New Task",
                            style = if (appearance.isMiui) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge
                        )
                        if (selectedGroup != null) {
                            Text(
                                text = "${selectedGroup.name} • ${selectedGroup.groupType().label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (selectedGroup == null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = cardShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Create or join a Duo or Squad first before assigning tasks.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                } else {
                    // Section 1: Team & Single Assignee
                    AssignSectionCard(shape = cardShape) {
                        Text("Team (Duo / Squad)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            groups.forEach { group ->
                                RelayChip(
                                    selected = group.id == selectedGroup.id,
                                    onClick = { selectedGroupId = group.id },
                                    label = "${group.name} (${group.groupType().label})"
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text("Assign To (Single Owner)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            selectedGroup.memberUids.forEach { memberUid ->
                                val memberName = selectedGroup.memberDisplayName(memberUid)
                                val label = if (memberUid == currentUserId) "$memberName (You)" else memberName
                                RelayChip(
                                    selected = selectedAssigneeId == memberUid,
                                    onClick = { selectedAssigneeId = memberUid },
                                    label = label,
                                    modifier = Modifier.testTag("assignee_chip_$memberUid")
                                )
                            }
                        }
                    }

                    // Section 2: Task Details
                    AssignSectionCard(shape = cardShape) {
                        Text("Task Details", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        RelayTextField(
                            value = title,
                            onValueChange = { if (it.length <= 120) title = it },
                            label = "Task title",
                            placeholder = "e.g. Submit design deck or Pick up groceries",
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("task_title_input")
                        )
                        RelayTextField(
                            value = description,
                            onValueChange = { if (it.length <= 500) description = it },
                            label = "Details (optional)",
                            placeholder = "Add checklist notes, links, or instructions",
                            singleLine = false,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("task_description_input")
                        )
                    }

                    // Section 3: Priority, Category & Schedule
                    AssignSectionCard(shape = cardShape) {
                        Text("Importance (Controls Notification Icon)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TaskImportance.entries.forEach { item ->
                                RelayChip(
                                    selected = importance == item,
                                    onClick = { importance = item },
                                    label = item.label
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TaskCategory.entries.forEach { item ->
                                RelayChip(
                                    selected = category == item,
                                    onClick = { category = item },
                                    label = item.label
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text("Schedule", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TaskCadence.entries.forEach { item ->
                                RelayChip(
                                    selected = cadence == item,
                                    onClick = { cadence = item },
                                    label = item.label
                                )
                            }
                        }
                    }

                    // Section 4: Due Date & Time
                    AssignSectionCard(shape = cardShape) {
                        Text("Due Date & Time", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RelayOutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("pick_due_date_button")
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(RelayFormatters.formatDateOnlyMillis(dueAtMillis))
                            }
                            RelayOutlinedButton(
                                onClick = { showTimePicker = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("pick_due_time_button")
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(RelayFormatters.formatTimeOnlyMillis(dueAtMillis))
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "+15m" to 15 * 60_000L,
                                "+1h" to 60 * 60_000L,
                                "+3h" to 3 * 60 * 60_000L,
                                "Tomorrow" to 24 * 60 * 60_000L
                            ).forEach { (label, delta) ->
                                RelayChip(
                                    selected = false,
                                    onClick = { dueAtMillis = System.currentTimeMillis() + delta },
                                    label = label
                                )
                            }
                        }
                    }

                    // Section 5: Delivery & Controls
                    AssignSectionCard(shape = cardShape) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (notifyImmediately) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                    contentDescription = null,
                                    tint = if (notifyImmediately) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column {
                                    Text("Notify assignee immediately", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (notifyImmediately) "Pushes an instant lockscreen alert with importance icon."
                                        else "Quiet mode: assigns silently without pushing an alert right now.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            RelaySwitch(
                                checked = notifyImmediately,
                                onCheckedChange = { notifyImmediately = it },
                                modifier = Modifier.testTag("notify_immediately_switch")
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Allow refuse or suggest new time", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "If disabled, the task is locked as mandatory.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            RelaySwitch(
                                checked = allowRefusal,
                                onCheckedChange = { allowRefusal = it },
                                modifier = Modifier.testTag("allow_refusal_switch")
                            )
                        }
                    }

                    // Section 6: Persistent Overdue Notifications
                    AssignSectionCard(shape = cardShape) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Column {
                                    Text("Persistent overdue notifications", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Repeatedly alerts the assignee after due time until completed.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            RelaySwitch(
                                checked = persistentOverdue,
                                onCheckedChange = { persistentOverdue = it },
                                modifier = Modifier.testTag("persistent_overdue_switch")
                            )
                        }

                        AnimatedVisibility(
                            visible = persistentOverdue,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Repeat interval when overdue:", style = MaterialTheme.typography.labelMedium)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(1, 5, 10, 15, 30, 60).forEach { mins ->
                                        RelayChip(
                                            selected = overdueIntervalMinutes == mins,
                                            onClick = {
                                                overdueIntervalMinutes = mins
                                                customMinutesText = mins.toString()
                                            },
                                            label = "${mins}m"
                                        )
                                    }
                                }
                                RelayTextField(
                                    value = customMinutesText,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(4)
                                        customMinutesText = digits
                                        digits.toIntOrNull()?.let { parsed ->
                                            overdueIntervalMinutes = parsed.coerceIn(1, 1440)
                                        }
                                    },
                                    label = "Custom repeat minutes (1–1440)",
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("overdue_interval_input")
                                )
                                RelayTextField(
                                    value = nudgeMessage,
                                    onValueChange = { if (it.length <= 160) nudgeMessage = it },
                                    label = "Custom overdue reminder note (optional)",
                                    placeholder = "e.g. Please wrap this up before 6 PM!",
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Primary Submit Button
                    RelayPrimaryButton(
                        onClick = {
                            onCreateTask(
                                selectedGroup,
                                selectedAssigneeId,
                                title.trim(),
                                description.trim(),
                                importance,
                                category,
                                cadence,
                                dueAtMillis,
                                allowRefusal,
                                persistentOverdue,
                                overdueIntervalMinutes.coerceIn(1, 1440),
                                nudgeMessage.trim(),
                                notifyImmediately
                            )
                        },
                        enabled = !busy && title.trim().isNotEmpty() && selectedAssigneeId.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("submit_assign_task_button")
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text(
                                if (notifyImmediately) "Assign & Notify Immediately"
                                else "Assign Quietly (No Alert)"
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showDatePicker) {
        RelayDatePickerDialog(
            initialMillis = dueAtMillis,
            onDismiss = { showDatePicker = false },
            onDateSelected = { updated ->
                dueAtMillis = updated
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        RelayTimePickerDialog(
            initialMillis = dueAtMillis,
            onDismiss = { showTimePicker = false },
            onTimeSelected = { updated ->
                dueAtMillis = updated
                showTimePicker = false
            }
        )
    }

    if (showExitConfirmDialog) {
        RelayConfirmDialog(
            icon = Icons.Rounded.EditNote,
            title = "Discard task draft?",
            body = "You have entered task details. Leaving now will discard your unsaved draft.",
            confirmLabel = "Discard",
            dismissLabel = "Keep Editing",
            isDestructive = true,
            onConfirm = {
                showExitConfirmDialog = false
                onBack()
            },
            onDismiss = {
                showExitConfirmDialog = false
            }
        )
    }
}

@Composable
private fun AssignSectionCard(
    shape: RoundedCornerShape,
    content: @Composable () -> Unit
) {
    val appearance = LocalAppAppearance.current
    if (appearance.liquidGlassEnabled && !appearance.isMiui) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(shape = shape, elevation = 10.dp, tintAlpha = 0.44f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        }
    } else {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = shape,
            border = if (appearance.isMiui) BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant) else null,
            tonalElevation = if (appearance.isMiui) 0.dp else 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        }
    }
}
