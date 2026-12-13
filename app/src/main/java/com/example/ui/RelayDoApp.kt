package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.JoinGroupSheet
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.ReassignTaskSheet
import com.example.ui.components.RefuseOrRescheduleSheet
import com.example.ui.components.RelayFab
import com.example.ui.components.RelayMotion
import com.example.ui.components.RelayToastMessage
import com.example.ui.components.SlidableToastHost
import com.example.ui.components.TaskDetailSheet
import com.example.ui.components.TouchSlideBottomNavBar
import com.example.ui.components.liquidGlassSurface
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AssignTaskScreen
import com.example.ui.screens.GroupsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.SentScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AppAppearanceState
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

private enum class RelayRoute {
    MAIN,
    ASSIGN_TASK,
    SETTINGS,
    HISTORY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelayDoAppShell(
    viewModel: RelayDoViewModel,
    appearance: AppAppearanceState,
    onUpdateAppearance: ((AppAppearanceState) -> AppAppearanceState) -> Unit,
    onToggleUiSystem: () -> Unit,
    pendingInviteCode: String?,
    onConsumeInviteCode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val groupsState by viewModel.groupsState.collectAsStateWithLifecycle()
    val inboxState by viewModel.inboxTasksState.collectAsStateWithLifecycle()
    val sentState by viewModel.sentTasksState.collectAsStateWithLifecycle()
    val activityState by viewModel.activityState.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val busy by viewModel.busyAction.collectAsStateWithLifecycle()
    val invitePreview by viewModel.invitePreview.collectAsStateWithLifecycle()
    val inviteLookupError by viewModel.inviteLookupError.collectAsStateWithLifecycle()

    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    val allTasksMap = remember(inboxState, sentState) {
        val inbox = (inboxState as? UiState.Success)?.data.orEmpty()
        val sent = (sentState as? UiState.Success)?.data.orEmpty()
        (inbox + sent).associateBy { it.id }
    }
    val allTasksList = remember(allTasksMap) { allTasksMap.values.toList() }
    val unreadAlerts = (activityState as? UiState.Success)?.data?.count { !it.read } ?: 0

    var currentTab by rememberSaveable { mutableStateOf(RelayTab.INBOX) }
    var activeRoute by rememberSaveable { mutableStateOf(RelayRoute.MAIN) }

    var showCreateGroupSheet by remember { mutableStateOf(false) }
    var showJoinGroupSheet by remember { mutableStateOf(false) }
    var joinInitialCode by remember { mutableStateOf("") }
    var preselectedGroupIdForTask by rememberSaveable { mutableStateOf<String?>(null) }
    var taskForResponse by remember { mutableStateOf<SharedTask?>(null) }
    var taskForReassign by remember { mutableStateOf<SharedTask?>(null) }
    var taskForDetail by remember { mutableStateOf<SharedTask?>(null) }
    var showProfileMenu by remember { mutableStateOf(false) }
    var activeToast by remember { mutableStateOf<RelayToastMessage?>(null) }

    var hasNotificationPermission by remember {
        mutableStateOf(RelayDoNotificationManager.hasNotificationPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            viewModel.emitMessage("Instant & lockscreen notifications enabled!")
        }
    }

    // Open Join Group sheet automatically when launched via relaydo://join/<code>
    LaunchedEffect(pendingInviteCode) {
        if (!pendingInviteCode.isNullOrBlank()) {
            activeRoute = RelayRoute.MAIN
            joinInitialCode = pendingInviteCode
            currentTab = RelayTab.GROUPS
            showJoinGroupSheet = true
            onConsumeInviteCode()
        }
    }

    // Collect slidable toast messages
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            activeToast = RelayToastMessage(
                id = System.nanoTime(),
                text = message
            )
        }
    }

    val currentUser = Firebase.auth.currentUser
    val userDisplayName = currentUser?.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser?.email?.substringBefore("@")
        ?: "Teammate"
    val userPhotoUrl = currentUser?.photoUrl?.toString()

    // Root backdrop for Liquid Glass refraction
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LiquidGlassBackdrop(enabled = appearance.liquidGlassEnabled && !appearance.isMiui)

        // Proper Material 3 Expressive Full-Screen Route Transitions
        AnimatedContent(
            targetState = activeRoute,
            transitionSpec = {
                RelayMotion.screenTransition(enteringOverlay = targetState != RelayRoute.MAIN)
            },
            label = "relaydoRouteTransition",
            modifier = Modifier.fillMaxSize()
        ) { route ->
            when (route) {
                RelayRoute.SETTINGS -> {
                    SettingsScreen(
                        appearance = appearance,
                        onUpdateAppearance = onUpdateAppearance,
                        onToggleUiSystem = {
                            onToggleUiSystem()
                            val nextName = if (appearance.isMiui) "Material 3 Expressive" else "MIUI / HyperOS"
                            viewModel.emitMessage("Switched entire UI to $nextName")
                        },
                        onBack = { activeRoute = RelayRoute.MAIN }
                    )
                }

                RelayRoute.HISTORY -> {
                    HistoryScreen(
                        allTasks = allTasksList,
                        currentUserId = viewModel.currentUserId,
                        onTaskClick = { taskForDetail = it },
                        onBack = { activeRoute = RelayRoute.MAIN }
                    )
                }

                RelayRoute.ASSIGN_TASK -> {
                    AssignTaskScreen(
                        groups = groups,
                        preselectedGroupId = preselectedGroupIdForTask,
                        currentUserId = viewModel.currentUserId,
                        busy = busy,
                        onBack = { activeRoute = RelayRoute.MAIN },
                        onCreateTask = { group, assigneeId, title, desc, importance, category, cadence, dueAt, allowRefusal, persistentOverdue, intervalMins, nudgeMsg, notifyImmediately ->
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
                                overdueNudgeMessage = nudgeMsg,
                                notifyImmediately = notifyImmediately
                            ) {
                                activeRoute = RelayRoute.MAIN
                            }
                        }
                    )
                }

                RelayRoute.MAIN -> {
                    // Back gesture returns to Inbox from other tabs
                    BackHandler(enabled = currentTab != RelayTab.INBOX) {
                        currentTab = RelayTab.INBOX
                    }

                    val useFloatingNav = appearance.glassyNavBar || appearance.liquidGlassEnabled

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
                                            icon = { TabIconWithBadge(tab, selected, unreadAlerts) },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                Scaffold(
                                    contentWindowInsets = WindowInsets.safeDrawing,
                                    containerColor = Color.Transparent,
                                    topBar = {
                                        AdaptiveRelayTopBar(
                                            currentTab = currentTab,
                                            userDisplayName = userDisplayName,
                                            userEmail = currentUser?.email,
                                            userPhotoUrl = userPhotoUrl,
                                            appearance = appearance,
                                            showProfileMenu = showProfileMenu,
                                            onToggleProfileMenu = { showProfileMenu = it },
                                            onOpenHistory = { activeRoute = RelayRoute.HISTORY },
                                            onOpenSettings = { activeRoute = RelayRoute.SETTINGS },
                                            onToggleUiSystem = {
                                                onToggleUiSystem()
                                                val nextName = if (appearance.isMiui) "Material 3 Expressive" else "MIUI / HyperOS"
                                                viewModel.emitMessage("Switched UI to $nextName")
                                            },
                                            onSignOut = {
                                                performSignOut(
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    beforeSignOut = { viewModel.clearLocalRemindersOnSignOut() }
                                                )
                                            }
                                        )
                                    },
                                    bottomBar = {
                                        if (!useRail && !useFloatingNav) {
                                            TouchSlideBottomNavBar(
                                                currentTab = currentTab,
                                                unreadAlerts = unreadAlerts,
                                                onSelectTab = { currentTab = it }
                                            )
                                        }
                                    },
                                    floatingActionButton = {
                                        if (currentTab == RelayTab.INBOX || currentTab == RelayTab.SENT) {
                                            RelayFab(
                                                text = if (groups.isEmpty()) "New Group" else "Assign Task",
                                                icon = Icons.Rounded.Add,
                                                onClick = {
                                                    if (groups.isEmpty()) {
                                                        showCreateGroupSheet = true
                                                    } else {
                                                        preselectedGroupIdForTask = groups.first().id
                                                        activeRoute = RelayRoute.ASSIGN_TASK
                                                    }
                                                },
                                                modifier = Modifier
                                                    .padding(bottom = if (!useRail && useFloatingNav) 82.dp else 0.dp)
                                                    .testTag("fab_assign_task")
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
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                                    shape = RoundedCornerShape(if (appearance.isMiui) 16.dp else 20.dp),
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
                                                                text = "Enable notifications for lockscreen & importance task alerts anytime.",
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

                                            // Proper Material 3 Directional Shared-Axis X Tab Transition
                                            AnimatedContent(
                                                targetState = currentTab,
                                                transitionSpec = {
                                                    RelayMotion.tabTransition(
                                                        forward = targetState.ordinal >= initialState.ordinal
                                                    )
                                                },
                                                label = "relaydoTabTransition",
                                                modifier = Modifier.weight(1f)
                                            ) { tab ->
                                                when (tab) {
                                                    RelayTab.INBOX -> InboxScreen(
                                                        tasksState = inboxState,
                                                        groups = groups,
                                                        currentUserId = viewModel.currentUserId,
                                                        nowMillis = nowMillis,
                                                        onTaskClick = { taskForDetail = it },
                                                        onCompleteTask = { viewModel.completeTask(it) },
                                                        onRespondTask = { taskForResponse = it },
                                                        onDeleteTask = { viewModel.deleteTask(it) },
                                                        onCreateGroupClick = { showCreateGroupSheet = true },
                                                        onAssignTaskClick = {
                                                            preselectedGroupIdForTask = groups.firstOrNull()?.id
                                                            activeRoute = RelayRoute.ASSIGN_TASK
                                                        },
                                                        onOpenHistory = { activeRoute = RelayRoute.HISTORY },
                                                        onOpenSettings = { activeRoute = RelayRoute.SETTINGS }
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
                                                        onDeleteTask = { viewModel.deleteTask(it) },
                                                        onAssignTaskClick = {
                                                            preselectedGroupIdForTask = groups.firstOrNull()?.id
                                                            activeRoute = RelayRoute.ASSIGN_TASK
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
                                                            activeRoute = RelayRoute.ASSIGN_TASK
                                                        },
                                                        onLeaveGroup = { viewModel.leaveGroup(it) },
                                                        onRevokeInviteLink = { viewModel.revokeInviteLink(it) },
                                                        onRegenerateInviteLink = { viewModel.regenerateInviteLink(it) },
                                                        onCopyFeedback = { viewModel.emitMessage(it) }
                                                    )

                                                    RelayTab.ACTIVITY -> ActivityScreen(
                                                        activityState = activityState,
                                                        onMarkAllRead = { viewModel.markAllActivityRead(it) },
                                                        onDeleteEvent = { viewModel.deleteActivityEvent(it) },
                                                        onClearAll = { viewModel.clearAllActivity(it) },
                                                        onEventClick = { event ->
                                                            viewModel.markActivityRead(event)
                                                            allTasksMap[event.taskId]?.let { matched ->
                                                                taskForDetail = matched
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Floating Liquid Glass Touch-Slide Bottom Navigation Bar Overlay
                                if (!useRail && useFloatingNav) {
                                    TouchSlideBottomNavBar(
                                        currentTab = currentTab,
                                        unreadAlerts = unreadAlerts,
                                        onSelectTab = { currentTab = it },
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Global Slidable / Swipe-to-Dismiss Floating Toast Banner (works across all screens!)
        SlidableToastHost(
            toast = activeToast,
            onDismiss = { activeToast = null },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (activeRoute == RelayRoute.MAIN) 96.dp else 24.dp)
        )
    }

    // --- Modal Bottom Sheets (Groups, Join, Refuse/Reschedule, Reassign, Detail) ---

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
        val liveTask = allTasksMap[target.id] ?: target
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdaptiveRelayTopBar(
    currentTab: RelayTab,
    userDisplayName: String,
    userEmail: String?,
    userPhotoUrl: String?,
    appearance: AppAppearanceState,
    showProfileMenu: Boolean,
    onToggleProfileMenu: (Boolean) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleUiSystem: () -> Unit,
    onSignOut: () -> Unit
) {
    val screenTitle = when (currentTab) {
        RelayTab.INBOX -> "RelayDo Inbox"
        RelayTab.SENT -> "Assigned by You"
        RelayTab.GROUPS -> "Duos & Squads"
        RelayTab.ACTIVITY -> "Live Activity"
    }

    val profileAvatarWithMenu: @Composable () -> Unit = {
        Box {
            IconButton(
                onClick = { onToggleProfileMenu(true) },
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
                onDismissRequest = { onToggleProfileMenu(false) }
            ) {
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(userDisplayName, style = MaterialTheme.typography.titleSmall)
                            userEmail?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    onClick = { onToggleProfileMenu(false) }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    text = { Text("Settings & Theme") },
                    onClick = {
                        onToggleProfileMenu(false)
                        onOpenSettings()
                    },
                    modifier = Modifier.testTag("profile_settings_menu_item")
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                    text = { Text("Task History") },
                    onClick = {
                        onToggleProfileMenu(false)
                        onOpenHistory()
                    },
                    modifier = Modifier.testTag("profile_history_menu_item")
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                    text = {
                        Text(
                            if (appearance.isMiui) "Switch to M3 Expressive"
                            else "Switch UI to MIUI"
                        )
                    },
                    onClick = {
                        onToggleProfileMenu(false)
                        onToggleUiSystem()
                    },
                    modifier = Modifier.testTag("profile_quick_miui_switch")
                )
                HorizontalDivider()
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
                    text = { Text("Sign out") },
                    onClick = {
                        onToggleProfileMenu(false)
                        onSignOut()
                    },
                    modifier = Modifier.testTag("sign_out_menu_item")
                )
            }
        }
    }

    when {
        // Liquid Glass Floating Top Bar Capsule (matching uploaded Liquid Glass reference!)
        appearance.liquidGlassEnabled && !appearance.isMiui -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlassSurface(shape = CircleShape, elevation = 12.dp, tintAlpha = 0.44f)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = screenTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$userDisplayName • Liquid Glass",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassSurface(shape = CircleShape, elevation = 10.dp, tintAlpha = 0.44f)
                        .clickable { onOpenHistory() }
                        .testTag("topbar_history_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "Task History",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassSurface(shape = CircleShape, elevation = 10.dp, tintAlpha = 0.44f),
                    contentAlignment = Alignment.Center
                ) {
                    profileAvatarWithMenu()
                }
            }
        }

        // Authentic MIUI / HyperOS Large Airy Header (matching uploaded MIUI screenshot!)
        appearance.isMiui -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("topbar_history_button")
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = "Task History")
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("topbar_settings_button")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                    profileAvatarWithMenu()
                }
                Text(
                    text = screenTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$userDisplayName • MIUI",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Standard Material 3 Expressive TopAppBar
        else -> {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                ),
                title = {
                    Column {
                        Text(
                            text = screenTitle,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "$userDisplayName • ${appearance.uiDesignSystem.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("topbar_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Task History"
                        )
                    }
                    profileAvatarWithMenu()
                }
            )
        }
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
