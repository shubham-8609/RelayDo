package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.firebase.performSignOut
import com.example.data.model.ActivityEvent
import com.example.data.model.RelayFormatters
import com.example.data.model.SharedTask
import com.example.data.model.TaskGroup
import com.example.data.model.UiState
import com.example.domain.policy.TaskAccessPolicy
import com.example.notifications.RelayDoLiveSyncService
import com.example.notifications.RelayDoNotificationManager
import com.example.ui.components.AnimatedProfileDialog
import com.example.ui.components.CreateGroupSheet
import com.example.ui.components.FloatingWalkthroughGuideOverlay
import com.example.ui.components.JoinGroupSheet
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.LocalLiquidBackdrop
import com.example.ui.components.ReassignTaskSheet
import com.example.ui.components.RefuseOrRescheduleSheet
import com.example.ui.components.RelayAdaptiveLayout
import com.example.ui.components.RelayConfirmDialog
import com.example.ui.components.RelayFab
import com.example.ui.components.RelayIconBadge
import com.example.ui.components.RelayMotion
import com.example.ui.components.RelaySolidCard
import com.example.ui.components.RelayToastMessage
import com.example.ui.components.RelayWindowWidthClass
import com.example.ui.components.SlidableToastHost
import com.example.ui.components.TaskDetailSheet
import com.example.ui.components.TouchSlideBottomNavBar
import com.example.ui.components.captureLiquidBackdrop
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.rememberLiquidBackdropState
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
    SENT("Sent", Icons.AutoMirrored.Rounded.Send, Icons.AutoMirrored.Outlined.Send),
    GROUPS("Teams", Icons.Rounded.Groups, Icons.Outlined.Groups),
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

    val currentUserProfile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val selectedTaskTimeline by viewModel.selectedTaskTimeline.collectAsStateWithLifecycle()
    val groupsState by viewModel.groupsState.collectAsStateWithLifecycle()
    val inboxState by viewModel.inboxTasksState.collectAsStateWithLifecycle()
    val sentState by viewModel.sentTasksState.collectAsStateWithLifecycle()
    val activityState by viewModel.activityState.collectAsStateWithLifecycle()
    val workspaceSummary by viewModel.workspaceSummary.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val busy by viewModel.busyAction.collectAsStateWithLifecycle()
    val invitePreview by viewModel.invitePreview.collectAsStateWithLifecycle()
    val inviteLookupError by viewModel.inviteLookupError.collectAsStateWithLifecycle()

    val groupsLoaded = groupsState is UiState.Success
    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    val activeGroupIds = remember(groups) { groups.map { it.id }.toSet() }
    val assignableGroups = remember(groups, viewModel.currentUserId) {
        groups.filter { TaskAccessPolicy.canAssignInGroup(it, viewModel.currentUserId) }
    }
    val allTasksMap = workspaceSummary.allTasksMap
    val allTasksList = workspaceSummary.allTasksList
    val completedTotalCount = workspaceSummary.completedTotalCount
    val unreadAlerts = workspaceSummary.unreadAlertsCount

    var currentTab by rememberSaveable { mutableStateOf(RelayTab.INBOX) }
    var activeRoute by rememberSaveable { mutableStateOf(RelayRoute.MAIN) }

    var showCreateGroupSheet by rememberSaveable { mutableStateOf(false) }
    var showJoinGroupSheet by rememberSaveable { mutableStateOf(false) }
    var joinInitialCode by rememberSaveable { mutableStateOf("") }
    var preselectedGroupIdForTask by rememberSaveable { mutableStateOf<String?>(null) }
    var taskForResponse by remember { mutableStateOf<SharedTask?>(null) }
    var taskForReassign by remember { mutableStateOf<SharedTask?>(null) }
    var taskForDetail by remember { mutableStateOf<SharedTask?>(null) }
    var unavailableEventDialog by remember { mutableStateOf<ActivityEvent?>(null) }
    var showProfileDialog by remember { mutableStateOf(false) }
    // On-demand animated walkthrough guide — strictly never auto-shown on login
    var showWalkthroughGuide by rememberSaveable { mutableStateOf(false) }
    var activeToast by remember { mutableStateOf<RelayToastMessage?>(null) }
    val liquidBackdrop = rememberLiquidBackdropState()

    var hasNotificationPermission by remember {
        mutableStateOf(RelayDoNotificationManager.hasNotificationPermission(context))
    }
    var askedNotifOnce by rememberSaveable { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            if (appearance.liveBackgroundSyncEnabled) {
                RelayDoLiveSyncService.start(context)
            }
            viewModel.recheckUnreadNotifications()
            viewModel.emitMessage("Instant lockscreen notifications enabled!")
        }
    }

    // Automatically request POST_NOTIFICATIONS once on Android 13+ so users immediately receive lockscreen alerts
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission && !askedNotifOnce) {
            askedNotifOnce = true
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (hasNotificationPermission && appearance.liveBackgroundSyncEnabled) {
            RelayDoLiveSyncService.start(context)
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

    val openTaskDetail: (SharedTask) -> Unit = { task ->
        taskForDetail = task
        viewModel.openTaskDetails(task)
    }

    val dismissTaskDetail: () -> Unit = {
        taskForDetail = null
        viewModel.closeTaskDetails()
    }

    // Guarded Assign Task launcher: enforces at least 1 other teammate in an active team
    val openAssignTaskGuarded: (String?) -> Unit = { requestedGroupId ->
        val requested = requestedGroupId?.let { id ->
            assignableGroups.firstOrNull { it.id == id }
        }
        val target = requested ?: assignableGroups.firstOrNull()
        if (target == null) {
            currentTab = RelayTab.GROUPS
            if (groups.isEmpty()) {
                showCreateGroupSheet = true
            } else {
                viewModel.emitMessage("Invite at least one teammate to a Duo or Squad first")
            }
        } else {
            preselectedGroupIdForTask = target.id
            activeRoute = RelayRoute.ASSIGN_TASK
        }
    }

    val currentUser = Firebase.auth.currentUser
    val userDisplayName = currentUser?.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser?.email?.substringBefore("@")
        ?: "Teammate"
    val userPhotoUrl = currentUser?.photoUrl?.toString()

    // Root responsive container providing both live Liquid Glass backdrop and Adaptive Window Width Class
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val adaptiveLayout = remember(maxWidth) {
            RelayAdaptiveLayout(
                widthClass = RelayWindowWidthClass.fromWidth(maxWidth),
                availableWidth = maxWidth
            )
        }

        CompositionLocalProvider(
            LocalLiquidBackdrop provides liquidBackdrop,
            LocalAdaptiveLayout provides adaptiveLayout
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                LiquidGlassBackdrop(enabled = appearance.liquidGlassEnabled && !appearance.isMiui)

                // Material 3 Expressive Full-Screen Route Transitions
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
                                    viewModel.emitMessage("Switched Theme Engine to $nextName")
                                },
                                onOpenWalkthroughGuide = {
                                    activeRoute = RelayRoute.MAIN
                                    showWalkthroughGuide = true
                                },
                                onBack = { activeRoute = RelayRoute.MAIN }
                            )
                        }

                RelayRoute.HISTORY -> {
                    HistoryScreen(
                        allTasks = allTasksList,
                        currentUserId = viewModel.currentUserId,
                        onTaskClick = openTaskDetail,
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
                    BackHandler(enabled = currentTab != RelayTab.INBOX) {
                        currentTab = RelayTab.INBOX
                    }

                    val useFloatingNav = appearance.glassyNavBar || appearance.liquidGlassEnabled
                    val useRail = adaptiveLayout.useNavigationRail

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
                                            userPhotoUrl = userPhotoUrl,
                                            statusSubtitle = workspaceSummary.statusSubtitle,
                                            hasOverdueAlert = workspaceSummary.overdueInboxCount > 0,
                                            appearance = appearance,
                                            onOpenProfile = { showProfileDialog = true },
                                            onOpenHistory = { activeRoute = RelayRoute.HISTORY },
                                            onOpenSettings = { activeRoute = RelayRoute.SETTINGS }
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
                                                text = when {
                                                    groups.isEmpty() -> "New Team"
                                                    assignableGroups.isEmpty() -> "Invite Team"
                                                    else -> "Assign Task"
                                                },
                                                icon = Icons.Rounded.Add,
                                                onClick = { openAssignTaskGuarded(null) },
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
                                            .captureLiquidBackdrop(
                                                state = liquidBackdrop,
                                                enabled = useFloatingNav
                                            )
                                            .padding(innerPadding),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .widthIn(max = adaptiveLayout.contentMaxWidth)
                                                .fillMaxSize()
                                        ) {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                                RelaySolidCard(
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        RelayIconBadge(
                                                            icon = Icons.Outlined.NotificationsActive,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            size = 36.dp,
                                                            iconSize = 18.dp
                                                        )
                                                        Text(
                                                            text = "Allow notifications so assigned tasks ring even when locked.",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.weight(1f)
                                                        )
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

                                            // Material 3 Directional Shared-Axis X Tab Transition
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
                                                        groupsLoaded = groupsLoaded,
                                                        currentUserId = viewModel.currentUserId,
                                                        nowMillis = nowMillis,
                                                        onTaskClick = openTaskDetail,
                                                        onCompleteTask = { viewModel.completeTask(it) },
                                                        onRespondTask = { taskForResponse = it },
                                                        onDeleteTask = { viewModel.deleteTask(it) },
                                                        onCreateGroupClick = {
                                                            if (groups.isEmpty()) showCreateGroupSheet = true
                                                            else currentTab = RelayTab.GROUPS
                                                        },
                                                        onAssignTaskClick = { openAssignTaskGuarded(null) }
                                                    )

                                                    RelayTab.SENT -> SentScreen(
                                                        tasksState = sentState,
                                                        groups = groups,
                                                        groupsLoaded = groupsLoaded,
                                                        currentUserId = viewModel.currentUserId,
                                                        nowMillis = nowMillis,
                                                        onTaskClick = openTaskDetail,
                                                        onApproveReschedule = { viewModel.respondToReschedule(it, approve = true) },
                                                        onDeclineReschedule = { viewModel.respondToReschedule(it, approve = false) },
                                                        onNudgeNow = { viewModel.sendManualNudge(it) },
                                                        onReassignTask = { taskForReassign = it },
                                                        onQueueNextCycle = { viewModel.queueNextRecurringCycle(it) },
                                                        onDeleteTask = { viewModel.deleteTask(it) },
                                                        onAssignTaskClick = { openAssignTaskGuarded(null) },
                                                        onCreateGroupClick = {
                                                            if (groups.isEmpty()) showCreateGroupSheet = true
                                                            else currentTab = RelayTab.GROUPS
                                                        }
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
                                                        onAssignInGroup = { group -> openAssignTaskGuarded(group.id) },
                                                        onLeaveGroup = { viewModel.leaveGroup(it) },
                                                        onDeleteGroup = { viewModel.deleteGroup(it) },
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
                                                            if (event.typeEnum().isGroupScoped()) {
                                                                currentTab = RelayTab.GROUPS
                                                            } else {
                                                                val matched = allTasksMap[event.taskId]
                                                                if (matched != null) {
                                                                    openTaskDetail(matched)
                                                                } else {
                                                                    unavailableEventDialog = event
                                                                }
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Floating Glassy Touch-Slide Bottom Navigation Bar Overlay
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

            // On-Demand Animated Floating Walkthrough Guide Overlay
            FloatingWalkthroughGuideOverlay(
                visible = showWalkthroughGuide,
                onDismiss = { showWalkthroughGuide = false }
            )

            // Global Slidable / Swipe-to-Dismiss Floating Toast Banner
            SlidableToastHost(
                toast = activeToast,
                onDismiss = { activeToast = null },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (activeRoute == RelayRoute.MAIN) 96.dp else 24.dp)
            )
        }
    }
    }

    // --- Animated Solid-Card Profile Modal ---
    if (showProfileDialog) {
        AnimatedProfileDialog(
            displayName = userDisplayName,
            email = currentUser?.email,
            photoUrl = userPhotoUrl,
            teamsCount = groups.size,
            completedCount = completedTotalCount,
            totalLoggedCount = allTasksList.size,
            userProfile = currentUserProfile,
            hasNotificationPermission = hasNotificationPermission,
            appearance = appearance,
            onDismiss = { showProfileDialog = false },
            onOpenSettings = { activeRoute = RelayRoute.SETTINGS },
            onOpenHistory = { activeRoute = RelayRoute.HISTORY },
            onOpenWalkthroughGuide = { showWalkthroughGuide = true },
            onSelectDesignSystem = { engine ->
                if (engine != appearance.uiDesignSystem) {
                    onUpdateAppearance { it.copy(uiDesignSystem = engine) }
                    viewModel.emitMessage("Switched Theme Engine to ${engine.label}")
                }
            },
            onRequestNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onSignOut = {
                performSignOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    beforeSignOut = { viewModel.clearLocalRemindersOnSignOut() }
                )
            }
        )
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
        val isLeftTeam = TaskAccessPolicy.isTaskFromLeftTeam(
            task = liveTask,
            activeGroupIds = activeGroupIds,
            groupsLoaded = groupsLoaded
        )
        TaskDetailSheet(
            task = liveTask,
            currentUserId = viewModel.currentUserId,
            nowMillis = nowMillis,
            isLeftTeam = isLeftTeam,
            timelineState = selectedTaskTimeline,
            onDismiss = dismissTaskDetail,
            onComplete = { viewModel.completeTask(liveTask) },
            onRespond = { taskForResponse = liveTask },
            onNudgeNow = { viewModel.sendManualNudge(liveTask) },
            onDelete = {
                viewModel.deleteTask(liveTask) {
                    dismissTaskDetail()
                }
            }
        )
    }

    unavailableEventDialog?.let { missingEvent ->
        RelayConfirmDialog(
            icon = Icons.Outlined.DeleteOutline,
            title = "Task No Longer Available",
            body = "\"${missingEvent.taskTitle}\" was deleted or can no longer be found, so there is no task information to display.",
            confirmLabel = "Remove Alert",
            dismissLabel = "OK",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteActivityEvent(missingEvent)
                unavailableEventDialog = null
            },
            onDismiss = {
                unavailableEventDialog = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdaptiveRelayTopBar(
    currentTab: RelayTab,
    userDisplayName: String,
    userPhotoUrl: String?,
    statusSubtitle: String,
    hasOverdueAlert: Boolean,
    appearance: AppAppearanceState,
    onOpenProfile: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val screenTitle = when (currentTab) {
        RelayTab.INBOX -> "RelayDo"
        RelayTab.SENT -> "Assigned by You"
        RelayTab.GROUPS -> "Teams"
        RelayTab.ACTIVITY -> "Live Activity"
    }

    val profileAvatarButton: @Composable () -> Unit = {
        IconButton(
            onClick = onOpenProfile,
            modifier = Modifier.testTag("profile_menu_button")
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (!userPhotoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = userPhotoUrl,
                        contentDescription = "Open profile",
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = RelayFormatters.initials(userDisplayName),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }

    when {
        // Optional Liquid Glass Top Bar Chrome (when enabled in Settings)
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
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (hasOverdueAlert) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.primary
                                    )
                            )
                            Text(
                                text = statusSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasOverdueAlert) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                        imageVector = Icons.Outlined.History,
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
                    profileAvatarButton()
                }
            }
        }

        // MIUI / HyperOS Clean Large Editorial Header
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
                        Icon(Icons.Outlined.History, contentDescription = "Task History")
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("topbar_settings_button")
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                    profileAvatarButton()
                }
                Text(
                    text = screenTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (hasOverdueAlert) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.primary
                            )
                    )
                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (hasOverdueAlert) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (hasOverdueAlert) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.primary
                                    )
                            )
                            Text(
                                text = statusSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasOverdueAlert) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("topbar_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = "Task History"
                        )
                    }
                    profileAvatarButton()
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
