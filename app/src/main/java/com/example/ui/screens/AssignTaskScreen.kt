package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RelayFormatters
import com.example.data.model.TaskCadence
import com.example.data.model.TaskCategory
import com.example.data.model.TaskGroup
import com.example.data.model.TaskImportance
import com.example.ui.components.RelayCardDivider
import com.example.ui.components.RelayChip
import com.example.ui.components.RelayConfirmDialog
import com.example.ui.components.RelayDatePickerDialog
import com.example.ui.components.RelayIconBadge
import com.example.ui.components.RelayPrimaryButton
import com.example.ui.components.RelaySectionEyebrow
import com.example.ui.components.RelaySegmentedBar
import com.example.ui.components.RelaySolidCard
import com.example.ui.components.RelaySwitch
import com.example.ui.components.RelayTextField
import com.example.ui.components.RelayTimePickerDialog
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.RelayTypeTokens

@OptIn(ExperimentalMaterial3Api::class)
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

    // Prioritize a group that already has teammates
    val defaultGroupId = preselectedGroupId?.takeIf { id -> groups.any { it.id == id } }
        ?: groups.firstOrNull { it.memberUids.any { uid -> uid != currentUserId } }?.id
        ?: groups.firstOrNull()?.id.orEmpty()

    var selectedGroupId by rememberSaveable { mutableStateOf(defaultGroupId) }
    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId } ?: groups.firstOrNull()
    val otherMembers = selectedGroup?.memberUids?.filter { it != currentUserId }.orEmpty()

    var selectedAssigneeId by rememberSaveable {
        mutableStateOf(otherMembers.firstOrNull().orEmpty())
    }

    // Keep selectedAssigneeId synced whenever user switches group (never self)
    LaunchedEffect(selectedGroup?.id, otherMembers) {
        if (selectedAssigneeId !in otherMembers) {
            selectedAssigneeId = otherMembers.firstOrNull().orEmpty()
        }
    }

    // All user inputs saved with rememberSaveable so rotating the phone NEVER clears text!
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var importanceName by rememberSaveable { mutableStateOf(TaskImportance.HIGH.name) }
    var categoryName by rememberSaveable { mutableStateOf(TaskCategory.PRODUCTIVITY.name) }
    var cadenceName by rememberSaveable { mutableStateOf(TaskCadence.ONCE.name) }

    val importance = TaskImportance.fromRaw(importanceName)
    val category = TaskCategory.fromRaw(categoryName)
    val cadence = TaskCadence.fromRaw(cadenceName)

    val initialDue = rememberSaveable { System.currentTimeMillis() + 2 * 60 * 60 * 1000L }
    var dueAtMillis by rememberSaveable { mutableLongStateOf(initialDue) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    var notifyImmediately by rememberSaveable { mutableStateOf(true) }
    var allowRefusal by rememberSaveable { mutableStateOf(true) }
    var persistentOverdue by rememberSaveable { mutableStateOf(true) }
    var overdueIntervalMinutes by rememberSaveable { mutableIntStateOf(15) }
    var customMinutesText by rememberSaveable { mutableStateOf("15") }
    var nudgeMessage by rememberSaveable { mutableStateOf("") }
    var showExitConfirmDialog by rememberSaveable { mutableStateOf(false) }

    val hasUnsavedDraft = title.isNotBlank() ||
        description.isNotBlank() ||
        nudgeMessage.isNotBlank() ||
        dueAtMillis != initialDue

    val canAssign = !busy &&
        selectedGroup != null &&
        otherMembers.isNotEmpty() &&
        selectedAssigneeId in otherMembers &&
        title.trim().isNotEmpty()

    fun attemptExit() {
        if (hasUnsavedDraft && !busy) {
            showExitConfirmDialog = true
        } else {
            onBack()
        }
    }

    BackHandler { attemptExit() }

    // IMPORTANT: Use WindowInsets.statusBars ONLY on Scaffold and apply navigationBarsPadding + imePadding
    // ONCE on bottomBar so there is ZERO double-padded blank space above the soft keyboard!
    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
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
                            text = "Assign Task",
                            style = MaterialTheme.typography.headlineSmall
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
        },
        bottomBar = {
            if (selectedGroup != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    Column {
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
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
                                enabled = canAssign,
                                modifier = Modifier
                                    .widthIn(max = 640.dp)
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("submit_assign_task_button")
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (notifyImmediately) Icons.Rounded.Send else Icons.Outlined.NotificationsOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        when {
                                            otherMembers.isEmpty() -> "Invite a Teammate First"
                                            notifyImmediately -> "Assign & Notify Instantly"
                                            else -> "Assign Quietly"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 660.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedGroup == null) {
                    RelaySolidCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RelayIconBadge(
                                icon = Icons.Outlined.PersonAddAlt1,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                            )
                            Text(
                                text = "Create a Duo or Squad and invite a teammate first before assigning tasks.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                } else {
                    // 1. TEAM & ASSIGNEE (Compact Grouped Card)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RelaySectionEyebrow("Team & Assignee")
                        RelaySolidCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(end = 4.dp)
                                ) {
                                    items(groups, key = { it.id }) { group ->
                                        val teammateCount = group.memberUids.count { it != currentUserId }
                                        RelayChip(
                                            selected = group.id == selectedGroup.id,
                                            onClick = { selectedGroupId = group.id },
                                            label = "${group.name} ($teammateCount)"
                                        )
                                    }
                                }

                                if (otherMembers.isEmpty()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("solo_team_warning")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PersonAddAlt1,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "No other teammate in ${selectedGroup.name} yet. Share the invite link in Teams before assigning.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                } else {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        items(otherMembers, key = { it }) { memberUid ->
                                            val memberName = selectedGroup.memberDisplayName(memberUid)
                                            val isSelected = selectedAssigneeId == memberUid
                                            Surface(
                                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { selectedAssigneeId = memberUid }
                                                    .testTag("assignee_chip_$memberUid")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(24.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                                                                else MaterialTheme.colorScheme.primaryContainer
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (isSelected) {
                                                            Icon(
                                                                Icons.Rounded.Check,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        } else {
                                                            Text(
                                                                text = RelayFormatters.initials(memberName),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = memberName,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                        else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. TASK DETAILS & PRIORITY (Compact Structured Card)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RelaySectionEyebrow("Task Details")
                        RelaySolidCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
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
                                    label = "Notes (optional)",
                                    placeholder = "Add checklist steps or instructions",
                                    singleLine = false,
                                    maxLines = 3,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("task_description_input")
                                )

                                // Compact 4-segment Importance selector (controls status bar icon!)
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Importance",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Sets status bar icon",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    RelaySegmentedBar(
                                        options = TaskImportance.entries,
                                        selected = importance,
                                        labelOf = { it.label },
                                        onSelect = { importanceName = it.name },
                                        accentOf = {
                                            when (it) {
                                                TaskImportance.URGENT -> Color(0xFFE53935)
                                                TaskImportance.HIGH -> Color(0xFFFB8C00)
                                                TaskImportance.MEDIUM -> MaterialTheme.colorScheme.primary
                                                TaskImportance.LOW -> Color(0xFF16A085)
                                            }
                                        }
                                    )
                                }

                                // Single-row compact Category chips with icons
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(TaskCategory.entries) { item ->
                                        RelayChip(
                                            selected = category == item,
                                            onClick = { categoryName = item.name },
                                            label = item.label,
                                            leadingIcon = categoryIcon(item)
                                        )
                                    }
                                }

                                // Compact 3-segment Schedule bar
                                RelaySegmentedBar(
                                    options = TaskCadence.entries,
                                    selected = cadence,
                                    labelOf = { it.label },
                                    onSelect = { cadenceName = it.name }
                                )
                            }
                        }
                    }

                    // 3. DUE DATE & DELIVERY CONTROLS (Compact Grouped Card)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RelaySectionEyebrow("Schedule & Alerts")
                        RelaySolidCard {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Compact Date + Time + Quick Presets Block
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CompactPickerTile(
                                            icon = Icons.Outlined.CalendarToday,
                                            label = "Date",
                                            value = RelayFormatters.formatDateOnlyMillis(dueAtMillis),
                                            onClick = { showDatePicker = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("pick_due_date_button")
                                        )
                                        CompactPickerTile(
                                            icon = Icons.Outlined.Schedule,
                                            label = "Time",
                                            value = RelayFormatters.formatTimeOnlyMillis(dueAtMillis),
                                            onClick = { showTimePicker = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("pick_due_time_button")
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(
                                            "+15m" to 15 * 60_000L,
                                            "+1h" to 60 * 60_000L,
                                            "+3h" to 3 * 60 * 60_000L,
                                            "Tomorrow" to 24 * 60 * 60_000L
                                        ).forEach { (label, delta) ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { dueAtMillis = System.currentTimeMillis() + delta }
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(vertical = 7.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                RelayCardDivider()

                                // Toggle 1: Notify Immediately
                                CompactToggleRow(
                                    icon = if (notifyImmediately) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                    title = "Notify immediately",
                                    subtitle = if (notifyImmediately) "Instant alert with importance icon" else "Silent assignment (no alert)",
                                    checked = notifyImmediately,
                                    onCheckedChange = { notifyImmediately = it },
                                    switchTag = "notify_immediately_switch"
                                )

                                RelayCardDivider()

                                // Toggle 2: Allow Refuse / Suggest New Time
                                CompactToggleRow(
                                    icon = Icons.Outlined.EventRepeat,
                                    title = "Allow refuse or reschedule",
                                    subtitle = if (allowRefusal) "Teammate can refuse or suggest a new time" else "Locked as mandatory",
                                    checked = allowRefusal,
                                    onCheckedChange = { allowRefusal = it },
                                    switchTag = "allow_refusal_switch"
                                )

                                RelayCardDivider()

                                // Toggle 3: Persistent Overdue Notifications
                                CompactToggleRow(
                                    icon = Icons.Outlined.Timer,
                                    title = "Persistent overdue nudges",
                                    subtitle = if (persistentOverdue) "Repeats every ${overdueIntervalMinutes}m after due time" else "Off",
                                    checked = persistentOverdue,
                                    onCheckedChange = { persistentOverdue = it },
                                    switchTag = "persistent_overdue_switch"
                                )

                                AnimatedVisibility(
                                    visible = persistentOverdue,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(listOf(1, 5, 10, 15, 30, 60)) { mins ->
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
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            RelayTextField(
                                                value = customMinutesText,
                                                onValueChange = { raw ->
                                                    val digits = raw.filter { it.isDigit() }.take(4)
                                                    customMinutesText = digits
                                                    digits.toIntOrNull()?.let { parsed ->
                                                        overdueIntervalMinutes = parsed.coerceIn(1, 1440)
                                                    }
                                                },
                                                label = "Minutes",
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier
                                                    .width(104.dp)
                                                    .testTag("overdue_interval_input")
                                            )
                                            RelayTextField(
                                                value = nudgeMessage,
                                                onValueChange = { if (it.length <= 160) nudgeMessage = it },
                                                label = "Overdue note (optional)",
                                                placeholder = "Wrap up before 6 PM!",
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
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
            icon = Icons.Outlined.EditNote,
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
private fun CompactPickerTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = RelayTypeTokens.TabularCaption.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }
    }
}

@Composable
private fun CompactToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RelayIconBadge(
            icon = icon,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            size = 34.dp,
            iconSize = 18.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        RelaySwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTag)
        )
    }
}
