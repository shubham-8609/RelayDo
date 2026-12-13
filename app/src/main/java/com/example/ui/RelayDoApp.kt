package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.firebase.performSignOut
import com.example.data.model.RelayFormatters
import com.example.data.model.SharedTask
import com.example.data.model.TaskGroup
import com.example.data.model.UiState
import com.example.notifications.RelayDoNotificationManager
import com.example.ui.components.CreateGroupSheet
import com.example.ui.components.CreateTaskSheet
import com.example.ui.components.JoinGroupSheet
import com.example.ui.components.ReassignTaskSheet
import com.example.ui.components.RefuseOrRescheduleSheet
import com.example.ui.components.TaskDetailSheet
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.GroupsScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.SentScreen
import com.example.ui.viewmodel.RelayDoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

enum class RelayTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    INBOX("Inbox", Icons.Rounded.Inbox, Icons.Outlined.Inbox),
    SENT("Sent", Icons.AutoMirrored.Rounded.Send, Icons.AutoMirrored.Rounded.Send),
    GROUPS("Groups", Icons.Rounded.Groups, Icons.Outlined.Groups),
    ACTIVITY("Activity", Icons.Rounded.Notifications, Icons.Outlined.Notifications)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelayDoAppShell(
    viewModel: RelayDoViewModel,
    pendingInviteCode: String?,
    onConsumeInviteCode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val groupsState by viewModel.groupsState.collectAsStateWithLifecycle()
    val inboxState by viewModel.inboxTasksState.collectAsStateWithLifecycle()
    val sentState by viewModel.sentTasksState.collectAsStateWithLifecycle()
    val activityState by viewModel.activityState.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val busy by viewModel.busyAction.collectAsStateWithLifecycle()
    val invitePreview by viewModel.invitePreview.collectAsStateWithLifecycle()
    val inviteLookupError by viewModel.inviteLookupError.collectAsStateWithLifecycle()

    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    val allTasks = remember(inboxState, sentState) {
        val inbox = (inboxState as? UiState.Success)?.data.orEmpty()
        val sent = (sentState as? UiState.Success)?.data.orEmpty()
        (inbox + sent).associateBy { it.id }
    }
    val unreadAlerts = (activityState as? UiState.Success)?.data?.count { !it.read } ?: 0

    var currentTab by rememberSaveable { mutableStateOf(RelayTab.INBOX) }
    var showCreateGroupSheet by remember { mutableStateOf(false) }
    var showJoinGroupSheet by remember { mutableStateOf(false) }
    var joinInitialCode by remember { mutableStateOf("") }
    var showCreateTaskSheet by remember { mutableStateOf(false) }
    var preselectedGroupIdForTask by remember { mutableStateOf<String?>(null) }
    var taskForResponse by remember { mutableStateOf<SharedTask?>(null) }
    var taskForReassign by remember { mutableStateOf<SharedTask?>(null) }
    var taskForDetail by remember { mutableStateOf<SharedTask?>(null) }
    var showProfileMenu by remember { mutableStateOf(false) }

    var hasNotificationPermission by remember {
        mutableStateOf(RelayDoNotificationManager.hasNotificationPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            viewModel.emitMessage("Instant & overdue notifications enabled!")
        }
    }

    // Back gesture returns to Inbox from other tabs
    BackHandler(enabled = currentTab != RelayTab.INBOX) {
        currentTab = RelayTab.INBOX
    }

    // Open Join Group sheet automatically when launched via relaydo://join/<code>
    LaunchedEffect(pendingInviteCode) {
        if (!pendingInviteCode.isNullOrBlank()) {
            joinInitialCode = pendingInviteCode
            currentTab = RelayTab.GROUPS
            showJoinGroupSheet = true
            onConsumeInviteCode()
        }
    }

    // Show snackbar feedback
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val currentUser = Firebase.auth.currentUser
    val userDisplayName = currentUser?.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser?.email?.substringBefore("@")
        ?: "Teammate"
    val userPhotoUrl = currentUser?.photoUrl?.toString()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.size(16.dp))
                    RelayTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                TabIconWithBadge(tab, selected, unreadAlerts)
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        title = {
                            Column {
                                Text(
                                    text = when (currentTab) {
                                        RelayTab.INBOX -> "RelayDo Inbox"
                                        RelayTab.SENT -> "Assigned by You"
                                        RelayTab.GROUPS -> "Duos & Squads"
                                        RelayTab.ACTIVITY -> "Live Activity"
                                    },
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Text(
                                    text = "Signed in as $userDisplayName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        actions = {
                            Box {
                                IconButton(
                                    onClick = { showProfileMenu = true },
                                    modifier = Modifier.testTag("profile_menu_button")
                                ) {
                                    if (!userPhotoUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = userPhotoUrl,
                                            contentDescription = "Account menu",
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = RelayFormatters.initials(userDisplayName),
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }

                                DropdownMenu(
                                    expanded = showProfileMenu,
                                    onDismissRequest = { showProfileMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(userDisplayName, style = MaterialTheme.typography.titleSmall)
                                                currentUser?.email?.let {
                                                    Text(
                                                        it,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        },
                                        onClick = { showProfileMenu = false }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                                        },
                                        text = { Text("Sign out") },
                                        onClick = {
                                            showProfileMenu = false
                                            performSignOut(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                beforeSignOut = { viewModel.clearLocalRemindersOnSignOut() }
                                            )
                                        },
                                        modifier = Modifier.testTag("sign_out_menu_item")
                                    )
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            RelayTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = { TabIconWithBadge(tab, selected, unreadAlerts) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_bar_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (currentTab == RelayTab.INBOX || currentTab == RelayTab.SENT) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                if (groups.isEmpty()) {
                                    showCreateGroupSheet = true
                                } else {
                                    preselectedGroupIdForTask = groups.first().id
                                    showCreateTaskSheet = true
                                }
                            },
                            shape = RoundedCornerShape(22.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text(if (groups.isEmpty()) "New Group" else "Assign Task") },
                            modifier = Modifier.testTag("fab_assign_task")
                        )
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
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                    ) {
                        // Android 13+ Notification Permission Prompt Banner
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Text(
                                            text = "Enable notifications for instant task alerts & persistent overdue nudges.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    TextButton(
                                        onClick = {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        },
                                        modifier = Modifier.testTag("enable_notifications_button")
                                    ) {
                                        Text("Allow")
                                    }
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = currentTab,
                            label = "relaydoTabTransition",
                            modifier = Modifier.weight(1f)
                        ) { tab ->
                            when (tab) {
                                RelayTab.INBOX -> InboxScreen(
                                    tasksState = inboxState,
                                    groups = groups,
                                    nowMillis = nowMillis,
                                    onTaskClick = { taskForDetail = it },
                                    onCompleteTask = { viewModel.completeTask(it) },
                                    onRespondTask = { taskForResponse = it },
                                    onCreateGroupClick = { showCreateGroupSheet = true },
                                    onAssignTaskClick = {
                                        preselectedGroupIdForTask = groups.firstOrNull()?.id
                                        showCreateTaskSheet = true
                                    }
                                )

                                RelayTab.SENT -> SentScreen(
                                    tasksState = sentState,
                                    groups = groups,
                                    nowMillis = nowMillis,
                                    onTaskClick = { taskForDetail = it },
                                    onApproveReschedule = { viewModel.respondToReschedule(it, approve = true) },
                                    onDeclineReschedule = { viewModel.respondToReschedule(it, approve = false) },
                                    onNudgeNow = { viewModel.sendManualNudge(it) },
                                    onReassignTask = { taskForReassign = it },
                                    onQueueNextCycle = { viewModel.queueNextRecurringCycle(it) },
                                    onAssignTaskClick = {
                                        preselectedGroupIdForTask = groups.firstOrNull()?.id
                                        showCreateTaskSheet = true
                                    },
                                    onCreateGroupClick = { showCreateGroupSheet = true }
                                )

                                RelayTab.GROUPS -> GroupsScreen(
                                    groupsState = groupsState,
                                    currentUserId = viewModel.currentUserId,
                                    onCreateGroupClick = { showCreateGroupSheet = true },
                                    onJoinLinkClick = {
                                        joinInitialCode = ""
                                        viewModel.clearInvitePreview()
                                        showJoinGroupSheet = true
                                    },
                                    onAssignInGroup = { group ->
                                        preselectedGroupIdForTask = group.id
                                        showCreateTaskSheet = true
                                    },
                                    onLeaveGroup = { viewModel.leaveGroup(it) },
                                    onCopyFeedback = { viewModel.emitMessage(it) }
                                )

                                RelayTab.ACTIVITY -> ActivityScreen(
                                    activityState = activityState,
                                    onMarkAllRead = { viewModel.markAllActivityRead(it) },
                                    onEventClick = { event ->
                                        viewModel.markActivityRead(event)
                                        allTasks[event.taskId]?.let { matched ->
                                            taskForDetail = matched
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Modal Bottom Sheets ---

    if (showCreateGroupSheet) {
        CreateGroupSheet(
            busy = busy,
            onDismiss = { showCreateGroupSheet = false },
            onCreate = { name, type, accent ->
                viewModel.createGroup(name, type, accent) {
                    showCreateGroupSheet = false
                    currentTab = RelayTab.GROUPS
                }
            }
        )
    }

    if (showJoinGroupSheet) {
        JoinGroupSheet(
            initialCodeOrLink = joinInitialCode,
            invitePreview = invitePreview,
            lookupError = inviteLookupError,
            busy = busy,
            onDismiss = {
                showJoinGroupSheet = false
                viewModel.clearInvitePreview()
            },
            onLookup = { viewModel.lookupInvite(it) },
            onConfirmJoin = {
                viewModel.joinPreviewedGroup {
                    showJoinGroupSheet = false
                    currentTab = RelayTab.GROUPS
                }
            }
        )
    }

    if (showCreateTaskSheet) {
        CreateTaskSheet(
            groups = groups,
            preselectedGroupId = preselectedGroupIdForTask,
            currentUserId = viewModel.currentUserId,
            busy = busy,
            onDismiss = { showCreateTaskSheet = false },
            onCreateTask = { group, assigneeId, title, desc, importance, category, cadence, dueAt, allowRefusal, persistentOverdue, intervalMins, nudgeMsg ->
                viewModel.createTask(
                    group = group,
                    assigneeId = assigneeId,
                    title = title,
                    description = desc,
                    importance = importance,
                    category = category,
                    cadence = cadence,
                    dueAtMillis = dueAt,
                    allowRefusal = allowRefusal,
                    persistentOverdueEnabled = persistentOverdue,
                    overdueIntervalMinutes = intervalMins,
                    overdueNudgeMessage = nudgeMsg
                ) {
                    showCreateTaskSheet = false
                }
            }
        )
    }

    taskForResponse?.let { target ->
        RefuseOrRescheduleSheet(
            task = target,
            busy = busy,
            onDismiss = { taskForResponse = null },
            onRefuse = { reason ->
                viewModel.refuseTask(target, reason) {
                    taskForResponse = null
                }
            },
            onProposeNewTime = { proposedMillis, reason ->
                viewModel.proposeNewDueTime(target, proposedMillis, reason) {
                    taskForResponse = null
                }
            }
        )
    }

    taskForReassign?.let { target ->
        val group: TaskGroup? = groups.firstOrNull { it.id == target.groupId }
        if (group != null) {
            ReassignTaskSheet(
                task = target,
                group = group,
                currentUserId = viewModel.currentUserId,
                busy = busy,
                onDismiss = { taskForReassign = null },
                onReassign = { newAssigneeId, newDueMillis ->
                    viewModel.reassignTask(target, group, newAssigneeId, newDueMillis) {
                        taskForReassign = null
                    }
                }
            )
        } else {
            taskForReassign = null
        }
    }

    taskForDetail?.let { target ->
        val liveTask = allTasks[target.id] ?: target
        TaskDetailSheet(
            task = liveTask,
            currentUserId = viewModel.currentUserId,
            nowMillis = nowMillis,
            onDismiss = { taskForDetail = null },
            onComplete = { viewModel.completeTask(liveTask) },
            onRespond = { taskForResponse = liveTask },
            onNudgeNow = { viewModel.sendManualNudge(liveTask) },
            onDelete = {
                viewModel.deleteTask(liveTask) {
                    taskForDetail = null
                }
            }
        )
    }
}

@Composable
private fun TabIconWithBadge(
    tab: RelayTab,
    selected: Boolean,
    unreadAlerts: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == RelayTab.ACTIVITY && unreadAlerts > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (unreadAlerts > 9) "9+" else unreadAlerts.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
