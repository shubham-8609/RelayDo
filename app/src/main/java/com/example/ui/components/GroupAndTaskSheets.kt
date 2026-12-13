package com.example.ui.components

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.GroupInvite
import com.example.data.model.GroupType
import com.example.data.model.RelayFormatters
import com.example.data.model.TaskCadence
import com.example.data.model.TaskCategory
import com.example.data.model.TaskGroup
import com.example.data.model.TaskImportance
import com.example.ui.theme.MonoFontFamily
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupSheet(
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, type: GroupType, accentIndex: Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(GroupType.DUO) }
    var accentIndex by remember { mutableIntStateOf(0) }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Create Duo or Squad",
                style = MaterialTheme.typography.headlineSmall
            )

            // Expressive Duo vs Squad selector cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GroupTypeOptionCard(
                    title = "Duo",
                    subtitle = "2 people • Partner or roommate",
                    icon = Icons.Rounded.People,
                    selected = selectedType == GroupType.DUO,
                    onClick = { selectedType = GroupType.DUO },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("select_type_duo")
                )
                GroupTypeOptionCard(
                    title = "Squad",
                    subtitle = "Up to 20 • Friends or project team",
                    icon = Icons.Rounded.Groups,
                    selected = selectedType == GroupType.SQUAD,
                    onClick = { selectedType = GroupType.SQUAD },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("select_type_squad")
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
                label = { Text(if (selectedType == GroupType.DUO) "Duo name" else "Squad name") },
                placeholder = { Text(if (selectedType == GroupType.DUO) "e.g. Apartment Duo" else "e.g. Weekend Trip Squad") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("group_name_input")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Accent tone:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(
                    0 to MaterialTheme.colorScheme.primaryContainer,
                    1 to MaterialTheme.colorScheme.secondaryContainer,
                    2 to MaterialTheme.colorScheme.tertiaryContainer
                ).forEach { (idx, color) ->
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(color)
                            .clickable { accentIndex = idx },
                        contentAlignment = Alignment.Center
                    ) {
                        if (accentIndex == idx) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Selected accent",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onCreate(name.trim(), selectedType, accentIndex) },
                enabled = !busy && name.trim().isNotEmpty(),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_create_group_button")
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Create & Generate Invite Link")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun GroupTypeOptionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        tonalElevation = if (selected) 4.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinGroupSheet(
    initialCodeOrLink: String,
    invitePreview: GroupInvite?,
    lookupError: String?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onLookup: (String) -> Unit,
    onConfirmJoin: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var input by remember { mutableStateOf(initialCodeOrLink) }

    LaunchedEffect(initialCodeOrLink) {
        if (initialCodeOrLink.isNotBlank() && invitePreview == null) {
            input = initialCodeOrLink
            onLookup(initialCodeOrLink)
        }
    }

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
                text = "Join Duo or Squad",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Paste a shared relaydo://join/... link or enter the 6-character invite code.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Invite link or code") },
                    placeholder = { Text("relaydo://join/ABC123") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("join_invite_input")
                )
                Button(
                    onClick = { onLookup(input) },
                    enabled = !busy && input.isNotBlank(),
                    shape = CircleShape,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("lookup_invite_button")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Find invite")
                }
            }

            if (lookupError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = lookupError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (invitePreview != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${invitePreview.typeEnum().label.uppercase()} INVITE",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = invitePreview.groupName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Code ${invitePreview.inviteCode} • Up to ${invitePreview.maxMembers} members",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = onConfirmJoin,
                            enabled = !busy,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("confirm_join_group_button")
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Join ${invitePreview.groupName}")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateTaskSheet(
    groups: List<TaskGroup>,
    preselectedGroupId: String?,
    currentUserId: String,
    busy: Boolean,
    onDismiss: () -> Unit,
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
        overdueNudgeMessage: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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

    var dueAtMillis by remember {
        mutableLongStateOf(System.currentTimeMillis() + 2 * 60 * 60 * 1000L) // default +2h
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    var allowRefusal by remember { mutableStateOf(true) }
    var persistentOverdue by remember { mutableStateOf(true) }
    var overdueIntervalMinutes by remember { mutableIntStateOf(15) }
    var customMinutesText by remember { mutableStateOf("15") }
    var nudgeMessage by remember { mutableStateOf("") }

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
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Assign New Task",
                style = MaterialTheme.typography.headlineSmall
            )

            if (selectedGroup == null) {
                Text(
                    text = "Create or join a Duo or Squad first before assigning tasks.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                // Group selector
                Text("Team (Duo / Squad)", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groups.forEach { group ->
                        FilterChip(
                            selected = group.id == selectedGroup.id,
                            onClick = { selectedGroupId = group.id },
                            label = { Text("${group.name} (${group.groupType().label})") },
                            shape = CircleShape
                        )
                    }
                }

                // Single Assignee Picker
                Text("Assign To (Single Owner)", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedGroup.memberUids.forEach { memberUid ->
                        val memberName = selectedGroup.memberDisplayName(memberUid)
                        val label = if (memberUid == currentUserId) "$memberName (You)" else memberName
                        FilterChip(
                            selected = selectedAssigneeId == memberUid,
                            onClick = { selectedAssigneeId = memberUid },
                            label = { Text(label) },
                            shape = CircleShape,
                            modifier = Modifier.testTag("assignee_chip_$memberUid")
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Task title") },
                    placeholder = { Text("e.g. Submit design deck or Pick up groceries") },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 500) description = it },
                    label = { Text("Details (optional)") },
                    maxLines = 3,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_description_input")
                )

                // Importance
                Text("Importance", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskImportance.entries.forEach { item ->
                        FilterChip(
                            selected = importance == item,
                            onClick = { importance = item },
                            label = { Text(item.label) },
                            shape = CircleShape
                        )
                    }
                }

                // Category
                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskCategory.entries.forEach { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item.label) },
                            shape = CircleShape
                        )
                    }
                }

                // Cadence
                Text("Schedule", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskCadence.entries.forEach { item ->
                        FilterChip(
                            selected = cadence == item,
                            onClick = { cadence = item },
                            label = { Text(item.label) },
                            shape = CircleShape
                        )
                    }
                }

                // Due Date & Time Pickers
                Text("Due Date & Time", style = MaterialTheme.typography.labelLarge)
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
                            .testTag("pick_due_date_button")
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(RelayFormatters.formatDateOnlyMillis(dueAtMillis))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(18.dp),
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

                // Quick due presets
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "+15m" to 15 * 60_000L,
                        "+1h" to 60 * 60_000L,
                        "+3h" to 3 * 60 * 60_000L,
                        "Tomorrow" to 24 * 60 * 60_000L
                    ).forEach { (label, delta) ->
                        FilterChip(
                            selected = false,
                            onClick = { dueAtMillis = System.currentTimeMillis() + delta },
                            label = { Text(label) },
                            shape = CircleShape
                        )
                    }
                }

                // Allow Refusal / Reschedule Toggle
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow refuse or suggest new time",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "If disabled, the task is locked as mandatory.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = allowRefusal,
                            onCheckedChange = { allowRefusal = it },
                            modifier = Modifier.testTag("allow_refusal_switch")
                        )
                    }
                }

                // Persistent Overdue Notification Custom Timing Settings
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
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
                                    Text(
                                        text = "Persistent overdue notifications",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Repeatedly alerts the assignee after due time until completed.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = persistentOverdue,
                                onCheckedChange = { persistentOverdue = it },
                                modifier = Modifier.testTag("persistent_overdue_switch")
                            )
                        }

                        if (persistentOverdue) {
                            Text(
                                text = "Repeat interval when overdue:",
                                style = MaterialTheme.typography.labelMedium
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(1, 5, 10, 15, 30, 60).forEach { mins ->
                                    FilterChip(
                                        selected = overdueIntervalMinutes == mins,
                                        onClick = {
                                            overdueIntervalMinutes = mins
                                            customMinutesText = mins.toString()
                                        },
                                        label = { Text("${mins}m") },
                                        shape = CircleShape
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = customMinutesText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(4)
                                    customMinutesText = digits
                                    digits.toIntOrNull()?.let { parsed ->
                                        overdueIntervalMinutes = parsed.coerceIn(1, 1440)
                                    }
                                },
                                label = { Text("Custom repeat minutes (1–1440)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("overdue_interval_input")
                            )
                            OutlinedTextField(
                                value = nudgeMessage,
                                onValueChange = { if (it.length <= 160) nudgeMessage = it },
                                label = { Text("Custom overdue reminder note (optional)") },
                                placeholder = { Text("e.g. Please wrap this up before 6 PM!") },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Button(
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
                            nudgeMessage.trim()
                        )
                    },
                    enabled = !busy && title.trim().isNotEmpty() && selectedAssigneeId.isNotBlank(),
                    shape = CircleShape,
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
                        Text("Assign & Notify Immediately")
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelayDatePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onDateSelected: (Long) -> Unit
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val selectedUtc = state.selectedDateMillis
                if (selectedUtc != null) {
                    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                        timeInMillis = selectedUtc
                    }
                    val localCal = Calendar.getInstance().apply {
                        timeInMillis = initialMillis
                        set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                        set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                        set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                    }
                    onDateSelected(localCal.timeInMillis)
                } else {
                    onDismiss()
                }
            }) { Text("Set Date") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelayTimePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onTimeSelected: (Long) -> Unit
) {
    val initCal = remember(initialMillis) {
        Calendar.getInstance().apply { timeInMillis = initialMillis }
    }
    val timeState = rememberTimePickerState(
        initialHour = initCal.get(Calendar.HOUR_OF_DAY),
        initialMinute = initCal.get(Calendar.MINUTE),
        is24Hour = false
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Due Time") },
        text = { TimePicker(state = timeState) },
        confirmButton = {
            TextButton(onClick = {
                val updated = Calendar.getInstance().apply {
                    timeInMillis = initialMillis
                    set(Calendar.HOUR_OF_DAY, timeState.hour)
                    set(Calendar.MINUTE, timeState.minute)
                    set(Calendar.SECOND, 0)
                }
                onTimeSelected(updated.timeInMillis)
            }) { Text("Set Time") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
