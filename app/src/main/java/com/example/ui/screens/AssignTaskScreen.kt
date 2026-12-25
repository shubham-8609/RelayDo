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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import coil.compose.AsyncImage
import com.example.ui.components.RelayLoadingIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.RelayFormatters
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskCadence
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskGroup
import com.example.domain.model.TaskImportance
import com.example.integrations.calendar.CalendarConflictInfo
import com.example.integrations.calendar.CalendarSyncEngine
import com.example.integrations.calendar.CalendarSyncSettings
import com.example.integrations.share.ScreenshotTextExtractor
import com.example.integrations.share.ShareTaskDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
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
import com.example.ui.theme.relaySuccessColor
import com.example.ui.theme.relayWarningColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignTaskScreen(
    groups: List<TaskGroup>,
    preselectedGroupId: String?,
    currentUserId: String,
    busy: Boolean,
    taskToEdit: SharedTask? = null,
    initialShareDraft: ShareTaskDraft? = null,
    calendarSettings: CalendarSyncSettings = CalendarSyncSettings(),
    onDiscardShareDraft: () -> Unit = {},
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
    ) -> Unit,
    onUpdateTask: (
        task: SharedTask,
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
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
) {
    val appearance = LocalAppAppearance.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEditMode = taskToEdit != null
    val stateKey = taskToEdit?.id ?: initialShareDraft?.id ?: "new"

    // Prioritize a group that already has teammates
    val defaultGroupId = taskToEdit?.groupId
        ?: preselectedGroupId?.takeIf { id -> groups.any { it.id == id } }
        ?: groups.firstOrNull { it.memberUids.any { uid -> uid != currentUserId } }?.id
        ?: groups.firstOrNull()?.id.orEmpty()

    var selectedGroupId by rememberSaveable(stateKey) { mutableStateOf(defaultGroupId) }
    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId } ?: groups.firstOrNull()
    val otherMembers = selectedGroup?.memberUids?.filter { it != currentUserId }.orEmpty()

    var selectedAssigneeId by rememberSaveable(stateKey) {
        mutableStateOf(
            taskToEdit?.assigneeId?.takeIf { it in otherMembers }
                ?: otherMembers.firstOrNull().orEmpty()
        )
    }

    // Keep selectedAssigneeId synced whenever user switches group (never self)
    LaunchedEffect(selectedGroup?.id, otherMembers) {
        if (selectedAssigneeId !in otherMembers) {
            selectedAssigneeId = otherMembers.firstOrNull().orEmpty()
        }
    }

    // All user inputs saved with rememberSaveable so rotating the phone NEVER clears text!
    var title by rememberSaveable(stateKey) {
        mutableStateOf(taskToEdit?.title ?: initialShareDraft?.title.orEmpty())
    }
    var description by rememberSaveable(stateKey) {
        mutableStateOf(taskToEdit?.description ?: initialShareDraft?.description.orEmpty())
    }
    var ocrBusy by remember { mutableStateOf(false) }
    var ocrStatus by remember(stateKey) { mutableStateOf<String?>(null) }
    var conflictInfo by remember { mutableStateOf<CalendarConflictInfo?>(null) }
    var importanceName by rememberSaveable(stateKey) {
        mutableStateOf(taskToEdit?.importance ?: TaskImportance.HIGH.name)
    }
    var categoryName by rememberSaveable(stateKey) {
        mutableStateOf(taskToEdit?.category ?: TaskCategory.PRODUCTIVITY.name)
    }
    var cadenceName by rememberSaveable(stateKey) {
        mutableStateOf(taskToEdit?.cadence ?: TaskCadence.ONCE.name)
    }

    val importance = TaskImportance.fromRaw(importanceName)
    val category = TaskCategory.fromRaw(categoryName)
    val cadence = TaskCadence.fromRaw(cadenceName)

    val initialDue = rememberSaveable(stateKey) {
        taskToEdit?.dueMillis()?.takeIf { it > 0L }
            ?: (System.currentTimeMillis() + 2 * 60 * 60 * 1000L)
    }
    var dueAtMillis by rememberSaveable(stateKey) { mutableLongStateOf(initialDue) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    var notifyImmediately by rememberSaveable(stateKey) {
        mutableStateOf(taskToEdit?.notifyImmediately ?: true)
    }
    var allowRefusal by rememberSaveable(stateKey) {
        mutableStateOf(taskToEdit?.allowRefusal ?: true)
    }
    var persistentOverdue by rememberSaveable(stateKey) {
        mutableStateOf(taskToEdit?.persistentOverdueEnabled ?: false)
    }
    var overdueIntervalMinutes by rememberSaveable(stateKey) {
        mutableIntStateOf(taskToEdit?.intervalMinutesInt() ?: 15)
    }
    var customMinutesText by rememberSaveable(stateKey) {
        mutableStateOf((taskToEdit?.intervalMinutesInt() ?: 15).toString())
    }
    var nudgeMessage by rememberSaveable(stateKey) {
        mutableStateOf(taskToEdit?.overdueNudgeMessage.orEmpty())
    }
    var showExitConfirmDialog by rememberSaveable { mutableStateOf(false) }

    // Live local Google Calendar conflict detection while picking a due time
    val editingTaskId = taskToEdit?.id
    LaunchedEffect(dueAtMillis, calendarSettings.enabled, calendarSettings.conflictCheckEnabled, calendarSettings.defaultDurationMinutes, editingTaskId) {
        if (!calendarSettings.conflictCheckEnabled || !CalendarSyncEngine.hasReadPermission(context)) {
            conflictInfo = null
            return@LaunchedEffect
        }
        conflictInfo = withContext(Dispatchers.IO) {
            val excludeEventId = editingTaskId?.takeIf { it.isNotBlank() }?.let { id ->
                com.example.integrations.calendar.CalendarPreferencesStore(context)
                    .loadBindings()[id]?.eventId
            }
            CalendarSyncEngine.findConflict(
                context = context,
                dueMillis = dueAtMillis,
                durationMinutes = calendarSettings.defaultDurationMinutes,
                excludeEventId = excludeEventId
            )
        }
    }

    val hasUnsavedDraft = if (taskToEdit != null) {
        title != taskToEdit.title ||
            description != taskToEdit.description ||
            selectedAssigneeId != taskToEdit.assigneeId ||
            importanceName != taskToEdit.importance ||
            categoryName != taskToEdit.category ||
            cadenceName != taskToEdit.cadence ||
            dueAtMillis != initialDue ||
            allowRefusal != taskToEdit.allowRefusal ||
            persistentOverdue != taskToEdit.persistentOverdueEnabled ||
            overdueIntervalMinutes != taskToEdit.intervalMinutesInt() ||
            nudgeMessage != taskToEdit.overdueNudgeMessage ||
            notifyImmediately != taskToEdit.notifyImmediately
    } else {
        title.isNotBlank() ||
            description.isNotBlank() ||
            nudgeMessage.isNotBlank() ||
            dueAtMillis != initialDue
    }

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
                    containerColor = MaterialTheme.colorScheme.background,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = { attemptExit() },
                        modifier = Modifier.testTag("assign_task_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = if (isEditMode) "Edit Task" else "Assign Task",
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
                                    if (taskToEdit != null) {
                                        onUpdateTask(
                                            taskToEdit,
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
                                    } else {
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
                                    }
                                },
                                enabled = canAssign,
                                modifier = Modifier
                                    .widthIn(max = 640.dp)
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("submit_assign_task_button")
                            ) {
                                if (busy) {
                                    RelayLoadingIndicator(
                                        size = 18.dp,
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = when {
                                            isEditMode -> Icons.Rounded.Check
                                            notifyImmediately -> Icons.AutoMirrored.Rounded.Send
                                            else -> Icons.Outlined.NotificationsOff
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        when {
                                            otherMembers.isEmpty() -> "Invite a Teammate First"
                                            isEditMode -> "Save Changes"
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
                                if (!isEditMode) {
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
                                                text = "No other teammate in ${selectedGroup.name} yet. Share the team code or QR in Teams before assigning.",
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
                        val sharedImagePath by androidx.compose.runtime.produceState<String?>(
                            initialValue = null,
                            key1 = initialShareDraft?.imagePath,
                            key2 = isEditMode
                        ) {
                            val candidate = initialShareDraft?.imagePath
                            value = if (!isEditMode && !candidate.isNullOrBlank()) {
                                withContext(Dispatchers.IO) {
                                    candidate.takeIf { File(it).exists() }
                                }
                            } else null
                        }
                        val activeSharedImage = sharedImagePath
                        if (activeSharedImage != null) {
                            RelaySolidCard(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AsyncImage(
                                        model = File(activeSharedImage),
                                        contentDescription = "Shared screenshot preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Shared screenshot",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = ocrStatus ?: "Extract text offline to fill task notes.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable(enabled = !ocrBusy) {
                                                        ocrBusy = true
                                                        ocrStatus = "Reading text on-device…"
                                                        scope.launch {
                                                            val res = withContext(Dispatchers.IO) {
                                                                ScreenshotTextExtractor.extractTaskText(context, activeSharedImage)
                                                            }
                                                            ocrBusy = false
                                                            res.onSuccess { extracted ->
                                                                if (extracted.title.isBlank() && extracted.description.isBlank()) {
                                                                    ocrStatus = "No readable text found."
                                                                } else {
                                                                    if (title.isBlank() || initialShareDraft?.isScreenshotOnly == true) {
                                                                        title = extracted.title.take(120)
                                                                    }
                                                                    val merged = if (description.isBlank()) {
                                                                        extracted.description.ifBlank { extracted.title }
                                                                    } else {
                                                                        "$description\n${extracted.description.ifBlank { extracted.title }}"
                                                                    }
                                                                    description = merged.take(500)
                                                                    ocrStatus = "Text extracted offline!"
                                                                }
                                                            }.onFailure {
                                                                ocrStatus = "OCR unavailable right now — type details below."
                                                            }
                                                        }
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    if (ocrBusy) {
                                                        RelayLoadingIndicator(
                                                            size = 12.dp,
                                                            strokeWidth = 1.8.dp,
                                                            color = MaterialTheme.colorScheme.onPrimary
                                                        )
                                                    } else {
                                                        Icon(
                                                            Icons.Outlined.DocumentScanner,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = if (ocrBusy) "Scanning…" else "Extract Text",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    IconButton(onClick = onDiscardShareDraft) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove shared screenshot",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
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
                                    val urgentAccent = MaterialTheme.colorScheme.error
                                    val highAccent = relayWarningColor()
                                    val mediumAccent = MaterialTheme.colorScheme.primary
                                    val lowAccent = relaySuccessColor()
                                    RelaySegmentedBar(
                                        options = TaskImportance.entries,
                                        selected = importance,
                                        labelOf = { it.label },
                                        onSelect = { importanceName = it.name },
                                        accentOf = {
                                            when (it) {
                                                TaskImportance.URGENT -> urgentAccent
                                                TaskImportance.HIGH -> highAccent
                                                TaskImportance.MEDIUM -> mediumAccent
                                                TaskImportance.LOW -> lowAccent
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
                                        listOf("+15m", "+1h", "+3h", "Tomorrow").forEach { label ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        val cal = Calendar.getInstance()
                                                        when (label) {
                                                            "+15m" -> cal.add(Calendar.MINUTE, 15)
                                                            "+1h" -> cal.add(Calendar.HOUR_OF_DAY, 1)
                                                            "+3h" -> cal.add(Calendar.HOUR_OF_DAY, 3)
                                                            "Tomorrow" -> cal.add(Calendar.DAY_OF_YEAR, 1)
                                                        }
                                                        dueAtMillis = cal.timeInMillis
                                                    }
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

                                    // Non-blocking Google Calendar scheduling conflict warning + 1-tap Next free slot
                                    val conflict = conflictInfo
                                    AnimatedVisibility(
                                        visible = conflict != null,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        if (conflict != null) {
                                            Surface(
                                                color = relayWarningColor().copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("calendar_conflict_banner")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.EventBusy,
                                                        contentDescription = null,
                                                        tint = relayWarningColor(),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Conflicts with \"${conflict.conflictingTitle}\" (${RelayFormatters.formatTimeOnlyMillis(conflict.conflictStartMillis)}–${RelayFormatters.formatTimeOnlyMillis(conflict.conflictEndMillis)})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    conflict.suggestedNextFreeMillis?.let { nextFree ->
                                                        Surface(
                                                            color = MaterialTheme.colorScheme.primary,
                                                            shape = CircleShape,
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .clickable { dueAtMillis = nextFree }
                                                        ) {
                                                            Text(
                                                                text = "Next free",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = MaterialTheme.colorScheme.onPrimary,
                                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                            )
                                                        }
                                                    }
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
                                                    val parsed = digits.toIntOrNull()
                                                    overdueIntervalMinutes = (parsed ?: 15).coerceIn(1, 1440)
                                                },
                                                label = if (customMinutesText.isBlank()) "Minutes (default 15)" else "Minutes",
                                                placeholder = "15",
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
