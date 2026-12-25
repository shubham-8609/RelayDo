package com.example.ui

import android.Manifest
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.firebase.performSignOut
import com.example.domain.model.ActivityEvent
import com.example.domain.model.RelayFormatters
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskGroup
import com.example.domain.model.UiState
import com.example.domain.policy.TaskAccessPolicy
import com.example.integrations.calendar.CalendarInboundChange
import com.example.integrations.calendar.CalendarPreferencesStore
import com.example.integrations.calendar.CalendarSyncEngine
import com.example.integrations.share.ShareDraftStore
import com.example.notifications.RelayDoLiveSyncService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.example.notifications.RelayDoNotificationManager
import com.example.ui.components.AnimatedProfileDialog
import com.example.ui.components.CreateGroupSheet
import com.example.ui.components.EclipseNavPill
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
import com.example.ui.components.RelayIconButton
import com.example.ui.components.RelayLoadingIndicator
import com.example.ui.components.RelayMotion
import com.example.ui.components.RelaySolidCard
import com.example.ui.components.RelayToastMessage
import com.example.ui.components.RelayWindowWidthClass
import com.example.ui.components.SlidableToastHost
import com.example.ui.components.StandardSolidBottomNavBar
import com.example.ui.components.TaskDetailSheet
import com.example.ui.components.TeamQrInviteSheet
import com.example.ui.components.captureLiquidBackdrop
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.rememberEclipseChromeState
import com.example.ui.components.rememberRelayLiquidBackdrop
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AssignTaskScreen
import com.example.ui.screens.GroupsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.SentScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.screens.shareGroupInvite
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.RelayDoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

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
    EDIT_TASK,
    SETTINGS,
    THEMES,
    ABOUT,
    HISTORY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelayDoAppShell(
    viewModel: RelayDoViewModel,
    appearance: AppAppearanceState,
    onUpdateAppearance: ((AppAppearanceState) -> AppAppearanceState) -> Unit,
    calendarStore: CalendarPreferencesStore? = null,
    pendingInviteCode: String?,
    onConsumeInviteCode: () -> Unit,
    pendingTaskId: String? = null,
    pendingTargetTab: String? = null,
    onConsumeNotificationTarget: () -> Unit = {},
    pendingOpenAssign: Boolean = false,
    onConsumeOpenAssign: () -> Unit = {},
    onBeforeSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val isCurrentlyDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setForegroundActive(true)
                Lifecycle.Event.ON_STOP -> viewModel.setForegroundActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val currentUserProfile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val selectedTaskTimeline by viewModel.selectedTaskTimeline.collectAsStateWithLifecycle()
    val groupsState by viewModel.groupsState.collectAsStateWithLifecycle()
    val inboxState by viewModel.inboxTasksState.collectAsStateWithLifecycle()
    val sentState by viewModel.sentTasksState.collectAsStateWithLifecycle()
    val activityState by viewModel.activityState.collectAsStateWithLifecycle()
    val inboxFilter by viewModel.inboxFilter.collectAsStateWithLifecycle()
    val sentFilter by viewModel.sentFilter.collectAsStateWithLifecycle()
    val workspaceSummary by viewModel.workspaceSummary.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val busy by viewModel.busyAction.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val slowNetworkMessage by viewModel.slowNetworkMessage.collectAsStateWithLifecycle()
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

    val resolvedCalendarStore = remember(calendarStore, context) {
        calendarStore ?: CalendarPreferencesStore(context)
    }
    val calendarSettings by resolvedCalendarStore.settings.collectAsStateWithLifecycle()
    val pendingShareDraft by ShareDraftStore.pendingDraft.collectAsStateWithLifecycle()
    var activeShareDraft by remember { mutableStateOf<com.example.integrations.share.ShareTaskDraft?>(null) }
    var calendarObserverTick by remember { mutableIntStateOf(0) }
    var pendingCalendarChanges by remember { mutableStateOf<List<CalendarInboundChange>>(emptyList()) }

    var currentTab by rememberSaveable { mutableStateOf(RelayTab.INBOX) }
    var activeRoute by rememberSaveable { mutableStateOf(RelayRoute.MAIN) }
    var themesFocusSection by rememberSaveable { mutableStateOf<String?>(null) }
    var themesFocusOption by rememberSaveable { mutableStateOf<String?>(null) }
    val pagerState = rememberPagerState(
        initialPage = currentTab.ordinal,
        pageCount = { RelayTab.entries.size }
    )
    var isAnimatingTabScroll by remember { mutableStateOf(false) }
    var lastTabFromPagerSwipe by remember { mutableStateOf<RelayTab?>(null) }
    var isScrubbingNavPill by remember { mutableStateOf(false) }
    val navScrubChannel = remember { Channel<Float>(Channel.CONFLATED) }

    LaunchedEffect(pagerState) {
        navScrubChannel.consumeAsFlow().collect { pos ->
            val clamped = pos.coerceIn(0f, (RelayTab.entries.size - 1).toFloat())
            val nearestPage = clamped.roundToInt().coerceIn(0, RelayTab.entries.size - 1)
            val offsetFrac = (clamped - nearestPage).coerceIn(-0.5f, 0.5f)
            pagerState.scrollToPage(nearestPage, offsetFrac)
        }
    }

    var showCreateGroupSheet by rememberSaveable { mutableStateOf(false) }
    var showJoinGroupSheet by rememberSaveable { mutableStateOf(false) }
    var joinInitialCode by rememberSaveable { mutableStateOf("") }
    var groupForQr by remember { mutableStateOf<TaskGroup?>(null) }
    var preselectedGroupIdForTask by rememberSaveable { mutableStateOf<String?>(null) }
    var taskForEdit by remember { mutableStateOf<SharedTask?>(null) }
    var taskForResponse by remember { mutableStateOf<SharedTask?>(null) }
    var taskForReassign by remember { mutableStateOf<SharedTask?>(null) }
    var taskForDetail by remember { mutableStateOf<SharedTask?>(null) }
    val restoredSelectedTaskId by viewModel.selectedTaskId.collectAsStateWithLifecycle()
    var unavailableEventDialog by remember { mutableStateOf<ActivityEvent?>(null) }
    var showProfileDialog by rememberSaveable { mutableStateOf(false) }
    var dismissedCalendarKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeToast by remember { mutableStateOf<RelayToastMessage?>(null) }
    val liquidBackdrop = rememberRelayLiquidBackdrop(MaterialTheme.colorScheme.background)
    val chromeState = rememberEclipseChromeState()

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

    // Sync tab selection -> HorizontalPager smoothly using configurable animation duration
    LaunchedEffect(currentTab) {
        chromeState.onResetScroll()
        if (lastTabFromPagerSwipe == currentTab) {
            lastTabFromPagerSwipe = null
        } else if (!isScrubbingNavPill &&
            (pagerState.currentPage != currentTab.ordinal || abs(pagerState.currentPageOffsetFraction) > 0.005f)
        ) {
            isAnimatingTabScroll = true
            try {
                pagerState.animateScrollToPage(
                    page = currentTab.ordinal,
                    animationSpec = tween(
                        durationMillis = 420,
                        easing = FastOutSlowInEasing
                    )
                )
            } finally {
                isAnimatingTabScroll = false
            }
        }
    }

    // Sync user horizontal swipe or bottom-pill scrub gestures -> currentTab & bottom navigation bar
    LaunchedEffect(pagerState) {
        snapshotFlow {
            Triple(pagerState.currentPage, pagerState.settledPage, pagerState.isScrollInProgress)
        }.collect { (current, settled, scrolling) ->
            if (!isAnimatingTabScroll) {
                val activeIdx = if (scrolling || isScrubbingNavPill) current else settled
                val nextTab = RelayTab.entries.getOrElse(activeIdx) { RelayTab.INBOX }
                if (currentTab != nextTab) {
                    lastTabFromPagerSwipe = nextTab
                    currentTab = nextTab
                }
            }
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

    // Deep-link to target tab / task detail when launched from a push or overdue notification
    LaunchedEffect(pendingTaskId, pendingTargetTab, allTasksMap, inboxState, sentState) {
        if (pendingTargetTab.isNullOrBlank() && pendingTaskId.isNullOrBlank()) return@LaunchedEffect

        if (!pendingTargetTab.isNullOrBlank()) {
            val targetTab = RelayTab.entries.firstOrNull {
                it.name.equals(pendingTargetTab, ignoreCase = true)
            }
            if (targetTab != null) {
                activeRoute = RelayRoute.MAIN
                currentTab = targetTab
            }
        }

        if (!pendingTaskId.isNullOrBlank()) {
            val matched = allTasksMap[pendingTaskId]
            if (matched != null) {
                activeRoute = RelayRoute.MAIN
                currentTab = if (matched.assigneeId == viewModel.currentUserId) {
                    RelayTab.INBOX
                } else {
                    RelayTab.SENT
                }
                taskForDetail = matched
                viewModel.openTaskDetails(matched)
                onConsumeNotificationTarget()
            } else if (inboxState is UiState.Success && sentState is UiState.Success) {
                onConsumeNotificationTarget()
            }
        } else {
            onConsumeNotificationTarget()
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

    // Open Assign Task screen directly when launched from home screen widget's "+ Assign" pill,
    // Quick Settings Tile, or Share-Sheet "Relay This"
    LaunchedEffect(pendingOpenAssign, pendingShareDraft, groupsState, assignableGroups) {
        val draft = pendingShareDraft
        if (draft != null && groupsLoaded) {
            if (assignableGroups.isNotEmpty()) {
                activeShareDraft = draft
                openAssignTaskGuarded(null)
            } else {
                // Keep the draft persisted so the user can relay it after creating/joining a team
                viewModel.emitMessage("Create or join a team with a teammate to relay your saved draft.")
                currentTab = RelayTab.GROUPS
            }
            onConsumeOpenAssign()
            return@LaunchedEffect
        }
        if (!pendingOpenAssign) return@LaunchedEffect
        when {
            groupsLoaded -> {
                openAssignTaskGuarded(null)
                onConsumeOpenAssign()
            }
            groupsState is UiState.Error -> {
                currentTab = RelayTab.GROUPS
                onConsumeOpenAssign()
            }
        }
    }

    // Lightweight signature avoids re-running ContentResolver scans on firstOpenedAt/lastNudgeAt updates
    val calendarSyncSignature = remember(allTasksList) {
        allTasksList.map { t ->
            "${t.id}|${t.status}|${t.dueMillis()}|${t.title}|${t.deleted}|${t.description.hashCode()}"
        }
    }

    // Debounced outbound Google Calendar sync (RelayDo -> CalendarContract)
    LaunchedEffect(
        calendarSettings.enabled,
        calendarSettings.selectedCalendarId,
        calendarSettings.defaultDurationMinutes,
        calendarSettings.defaultReminderMinutes,
        calendarSettings.keepCompletedWithCheckmark,
        calendarSettings.syncSentTasksToo,
        calendarSyncSignature,
        activeGroupIds,
        groupsLoaded
    ) {
        if (!calendarSettings.enabled || !CalendarSyncEngine.hasCalendarPermission(context)) return@LaunchedEffect
        delay(450L)
        withContext(Dispatchers.IO) {
            CalendarSyncEngine.syncTasksOutbound(
                context = context,
                store = resolvedCalendarStore,
                tasks = allTasksList,
                currentUserId = viewModel.currentUserId,
                activeGroupIds = activeGroupIds,
                groupsLoaded = groupsLoaded
            )
        }
    }

    // Foreground ContentObserver detects drag-to-reschedule edits made directly in Google Calendar
    DisposableEffect(calendarSettings.enabled, context) {
        if (!calendarSettings.enabled || !CalendarSyncEngine.hasReadPermission(context)) {
            onDispose {}
        } else {
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    calendarObserverTick += 1
                }
            }
            runCatching {
                context.contentResolver.registerContentObserver(
                    CalendarContract.Events.CONTENT_URI,
                    true,
                    observer
                )
            }
            onDispose {
                runCatching { context.contentResolver.unregisterContentObserver(observer) }
            }
        }
    }

    // Two-way inbound change detector (Google Calendar -> RelayDo confirmation banner)
    LaunchedEffect(calendarSettings.enabled, calendarSyncSignature, calendarObserverTick, dismissedCalendarKeys) {
        if (!calendarSettings.enabled || !CalendarSyncEngine.hasReadPermission(context)) {
            pendingCalendarChanges = emptyList()
            return@LaunchedEffect
        }
        delay(350L)
        val detected = withContext(Dispatchers.IO) {
            CalendarSyncEngine.detectInboundChanges(
                context = context,
                store = resolvedCalendarStore,
                tasks = allTasksList,
                currentUserId = viewModel.currentUserId
            )
        }
        pendingCalendarChanges = detected.filterNot {
            "${it.task.id}@${it.calendarDueMillis}" in dismissedCalendarKeys
        }
    }

    // Reopen task detail sheet after OS process death if a task ID was saved
    LaunchedEffect(restoredSelectedTaskId, allTasksMap) {
        val targetId = restoredSelectedTaskId ?: return@LaunchedEffect
        if (taskForDetail == null) {
            allTasksMap[targetId]?.let { matched ->
                taskForDetail = matched
            }
        }
    }

    val currentUser = Firebase.auth.currentUser
    val userDisplayName = currentUserProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser?.email?.substringBefore("@")
        ?: "Teammate"
    val userPhotoUrl = currentUserProfile?.photoUrl?.takeIf { it.isNotBlank() }
        ?: currentUser?.photoUrl?.toString()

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
                // Avoid double radial-gradient overdraw on MAIN where .captureLiquidBackdrop renders it
                if (activeRoute != RelayRoute.MAIN) {
                    LiquidGlassBackdrop(enabled = appearance.liquidGlassEnabled)
                }

                // Material 3 Expressive Full-Screen Route Transitions
                AnimatedContent(
                    targetState = activeRoute,
                    transitionSpec = {
                        val backingOut = (initialState == RelayRoute.THEMES && targetState == RelayRoute.SETTINGS) ||
                            (initialState == RelayRoute.ABOUT && targetState == RelayRoute.SETTINGS) ||
                            targetState == RelayRoute.MAIN
                        RelayMotion.screenTransition(enteringOverlay = !backingOut)
                    },
                    label = "relaydoRouteTransition",
                    modifier = Modifier.fillMaxSize()
                ) { route ->
                    when (route) {
                        RelayRoute.SETTINGS -> {
                            SettingsScreen(
                                appearance = appearance,
                                onUpdateAppearance = onUpdateAppearance,
                                calendarStore = resolvedCalendarStore,
                                onCalendarMessage = { viewModel.emitMessage(it) },
                                onOpenThemes = { sectionKey, optionId ->
                                    themesFocusSection = sectionKey
                                    themesFocusOption = optionId
                                    activeRoute = RelayRoute.THEMES
                                },
                                onOpenAbout = { activeRoute = RelayRoute.ABOUT },
                                onBack = { activeRoute = RelayRoute.MAIN }
                            )
                        }

                        RelayRoute.ABOUT -> {
                            AboutScreen(
                                userEmail = currentUser?.email,
                                onFeedback = { viewModel.emitMessage(it) },
                                onDeleteAccount = {
                                    viewModel.deleteAccount(
                                        onDeleted = {
                                            withContext(Dispatchers.Main) {
                                                onBeforeSignOut()
                                            }
                                        },
                                        onFailure = { /* message already emitted via snackbar */ }
                                    )
                                },
                                onBack = { activeRoute = RelayRoute.SETTINGS }
                            )
                        }

                        RelayRoute.THEMES -> {
                            ThemesScreen(
                                appearance = appearance,
                                onUpdateAppearance = onUpdateAppearance,
                                initialExpandSection = themesFocusSection,
                                initialHighlightOption = themesFocusOption,
                                onBack = {
                                    themesFocusSection = null
                                    themesFocusOption = null
                                    activeRoute = RelayRoute.SETTINGS
                                }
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
                        initialShareDraft = activeShareDraft,
                        calendarSettings = calendarSettings,
                        onDiscardShareDraft = {
                            activeShareDraft = null
                            ShareDraftStore.clear(context)
                        },
                        onBack = {
                            activeShareDraft = null
                            ShareDraftStore.clear(context)
                            activeRoute = RelayRoute.MAIN
                        },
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
                                activeShareDraft = null
                                ShareDraftStore.clear(context)
                                activeRoute = RelayRoute.MAIN
                            }
                        }
                    )
                }

                RelayRoute.EDIT_TASK -> {
                    val editingTask = taskForEdit
                    if (editingTask != null) {
                        AssignTaskScreen(
                            groups = groups,
                            preselectedGroupId = editingTask.groupId,
                            currentUserId = viewModel.currentUserId,
                            busy = busy,
                            taskToEdit = editingTask,
                            calendarSettings = calendarSettings,
                            onBack = {
                                taskForEdit = null
                                activeRoute = RelayRoute.MAIN
                            },
                            onCreateTask = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                            onUpdateTask = { task, group, assigneeId, title, desc, importance, category, cadence, dueAt, allowRefusal, persistentOverdue, intervalMins, nudgeMsg, notifyImmediately ->
                                viewModel.editTask(
                                    task = task,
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
                                    taskForEdit = null
                                    activeRoute = RelayRoute.MAIN
                                }
                            }
                        )
                    } else {
                        LaunchedEffect(Unit) { activeRoute = RelayRoute.MAIN }
                    }
                }

                RelayRoute.MAIN -> {
                    BackHandler(enabled = currentTab != RelayTab.INBOX) {
                        currentTab = RelayTab.INBOX
                    }

                    val useRail = adaptiveLayout.useNavigationRail
                    var topBarHeightPx by remember { mutableIntStateOf(0) }
                    val topBarHeightDp = with(density) { topBarHeightPx.toDp() }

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
                                // Captured LayerBackdrop sits under floating TopBar, FAB, and EclipseNavPill
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .captureLiquidBackdrop(liquidBackdrop),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    LiquidGlassBackdrop(
                                        enabled = appearance.liquidGlassEnabled
                                    )

                                    val showNetworkBanner = !isOnline || slowNetworkMessage != null
                                    val showNotifBanner =
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission
                                    val topCalendarChange = pendingCalendarChanges.firstOrNull()
                                    val listTopPadding =
                                        if (showNetworkBanner || showNotifBanner || topCalendarChange != null) 0.dp else topBarHeightDp

                                    Column(
                                        modifier = Modifier
                                            .widthIn(max = adaptiveLayout.contentMaxWidth)
                                            .fillMaxSize()
                                    ) {
                                        AnimatedVisibility(
                                            visible = showNetworkBanner,
                                            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                                            exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
                                        ) {
                                            val isOfflineState = !isOnline
                                            RelaySolidCard(
                                                containerColor = if (isOfflineState) MaterialTheme.colorScheme.errorContainer
                                                else MaterialTheme.colorScheme.tertiaryContainer,
                                                borderColor = if (isOfflineState) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                                else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(
                                                        start = 16.dp,
                                                        end = 16.dp,
                                                        top = topBarHeightDp + 6.dp,
                                                        bottom = 4.dp
                                                    )
                                                    .testTag("main_connectivity_banner")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    if (isOfflineState) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.WifiOff,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    } else {
                                                        RelayLoadingIndicator(
                                                            size = 16.dp,
                                                            strokeWidth = 2.dp,
                                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                                        )
                                                    }
                                                    Text(
                                                        text = if (isOfflineState) {
                                                            "Offline — reconnect to send updates or sync teams."
                                                        } else {
                                                            slowNetworkMessage.orEmpty()
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (isOfflineState) MaterialTheme.colorScheme.onErrorContainer
                                                        else MaterialTheme.colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }

                                        if (showNotifBanner) {
                                            RelaySolidCard(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(
                                                        start = 16.dp,
                                                        end = 16.dp,
                                                        top = if (showNetworkBanner) 4.dp else topBarHeightDp + 6.dp,
                                                        bottom = 4.dp
                                                    )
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

                                        // Two-way Google Calendar inbound change banner
                                        if (topCalendarChange != null) {
                                            val movedTask = topCalendarChange.task
                                            RelaySolidCard(
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(
                                                        start = 16.dp,
                                                        end = 16.dp,
                                                        top = if (showNetworkBanner || showNotifBanner) 4.dp else topBarHeightDp + 6.dp,
                                                        bottom = 4.dp
                                                    )
                                                    .testTag("calendar_inbound_change_banner")
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        RelayIconBadge(
                                                            icon = Icons.Outlined.CalendarMonth,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            size = 34.dp,
                                                            iconSize = 18.dp
                                                        )
                                                        Text(
                                                            text = "\"${movedTask.title}\" moved in Calendar to ${RelayFormatters.formatDateTimeMillis(topCalendarChange.calendarDueMillis)}.",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.End
                                                    ) {
                                                        TextButton(
                                                            onClick = {
                                                                val dismissKey = "${movedTask.id}@${topCalendarChange.calendarDueMillis}"
                                                                dismissedCalendarKeys = dismissedCalendarKeys + dismissKey
                                                                pendingCalendarChanges = pendingCalendarChanges.drop(1)
                                                            }
                                                        ) {
                                                            Text("Dismiss")
                                                        }
                                                        TextButton(
                                                            onClick = {
                                                                scope.launch(Dispatchers.IO) {
                                                                    CalendarSyncEngine.revertEventToTaskDue(
                                                                        context = context,
                                                                        store = resolvedCalendarStore,
                                                                        task = movedTask
                                                                    )
                                                                    withContext(Dispatchers.Main) {
                                                                        calendarObserverTick += 1
                                                                    }
                                                                }
                                                                pendingCalendarChanges = pendingCalendarChanges.drop(1)
                                                            }
                                                        ) {
                                                            Text("Revert")
                                                        }
                                                        TextButton(
                                                            onClick = {
                                                                if (topCalendarChange.isAssigner) {
                                                                    val group = groups.firstOrNull { it.id == movedTask.groupId }
                                                                    if (group != null) {
                                                                        viewModel.editTask(
                                                                            task = movedTask,
                                                                            group = group,
                                                                            assigneeId = movedTask.assigneeId,
                                                                            title = movedTask.title,
                                                                            description = movedTask.description,
                                                                            importance = movedTask.importanceEnum(),
                                                                            category = movedTask.categoryEnum(),
                                                                            cadence = movedTask.cadenceEnum(),
                                                                            dueAtMillis = topCalendarChange.calendarDueMillis,
                                                                            allowRefusal = movedTask.allowRefusal,
                                                                            persistentOverdueEnabled = movedTask.persistentOverdueEnabled,
                                                                            overdueIntervalMinutes = movedTask.intervalMinutesInt(),
                                                                            overdueNudgeMessage = movedTask.overdueNudgeMessage,
                                                                            notifyImmediately = movedTask.notifyImmediately
                                                                        )
                                                                    }
                                                                } else if (topCalendarChange.canProposeReschedule) {
                                                                    viewModel.proposeNewDueTime(
                                                                        task = movedTask,
                                                                        proposedDueAtMillis = topCalendarChange.calendarDueMillis,
                                                                        reason = "Updated from Google Calendar"
                                                                    )
                                                                }
                                                                pendingCalendarChanges = pendingCalendarChanges.drop(1)
                                                            }
                                                        ) {
                                                            Text(if (topCalendarChange.isAssigner) "Update Due" else "Propose Time")
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Horizontal Pager synced both ways with bottom nav & rail; card swiping
                                        // yields cleanly inside Activity cards while working seamlessly on free space & Sent cards.
                                        HorizontalPager(
                                            state = pagerState,
                                            userScrollEnabled = appearance.swipeTabsEnabled,
                                            beyondViewportPageCount = 1,
                                            key = { RelayTab.entries[it].name },
                                            modifier = Modifier.weight(1f)
                                        ) { pageIndex ->
                                            val tab = RelayTab.entries[pageIndex]
                                            val nestedModifier = Modifier.nestedScroll(chromeState.nestedScrollConnection)
                                            when (tab) {
                                                RelayTab.INBOX -> InboxScreen(
                                                    tasksState = inboxState,
                                                    groups = groups,
                                                    groupsLoaded = groupsLoaded,
                                                    currentUserId = viewModel.currentUserId,
                                                    nowMillis = nowMillis,
                                                    filterCriteria = inboxFilter,
                                                    onFilterCriteriaChange = { viewModel.updateInboxFilter(it) },
                                                    nestedScrollModifier = nestedModifier,
                                                    topContentPadding = listTopPadding,
                                                    onRetry = { viewModel.retryStreams() },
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
                                                    filterCriteria = sentFilter,
                                                    onFilterCriteriaChange = { viewModel.updateSentFilter(it) },
                                                    nestedScrollModifier = nestedModifier,
                                                    topContentPadding = listTopPadding,
                                                    onRetry = { viewModel.retryStreams() },
                                                    onTaskClick = openTaskDetail,
                                                    onApproveReschedule = { viewModel.respondToReschedule(it, approve = true) },
                                                    onDeclineReschedule = { viewModel.respondToReschedule(it, approve = false) },
                                                    onNudgeNow = { viewModel.sendManualNudge(it) },
                                                    onReassignTask = { taskForReassign = it },
                                                    onEditTask = { editing ->
                                                        taskForEdit = editing
                                                        activeRoute = RelayRoute.EDIT_TASK
                                                    },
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
                                                    nestedScrollModifier = nestedModifier,
                                                    topContentPadding = listTopPadding,
                                                    onRetry = { viewModel.retryStreams() },
                                                    onCreateGroupClick = { showCreateGroupSheet = true },
                                                    onJoinLinkClick = {
                                                        joinInitialCode = ""
                                                        viewModel.clearInvitePreview()
                                                        showJoinGroupSheet = true
                                                    },
                                                    onAssignInGroup = { group -> openAssignTaskGuarded(group.id) },
                                                    onLeaveGroup = { group, deleteTasks ->
                                                        viewModel.leaveGroup(group, deleteTasks)
                                                    },
                                                    onRemoveMember = { group, memberUid ->
                                                        viewModel.removeMemberFromGroup(group, memberUid)
                                                    },
                                                    onDeleteGroup = { group, deleteTasks ->
                                                        viewModel.deleteGroup(group, deleteTasks)
                                                    },
                                                    onRevokeInviteLink = { viewModel.revokeInviteLink(it) },
                                                    onRegenerateInviteLink = { viewModel.regenerateInviteLink(it) },
                                                    onShowQrCode = { groupForQr = it },
                                                    onCopyFeedback = { viewModel.emitMessage(it) }
                                                )

                                                RelayTab.ACTIVITY -> ActivityScreen(
                                                    activityState = activityState,
                                                    nestedScrollModifier = nestedModifier,
                                                    topContentPadding = listTopPadding,
                                                    onRetry = { viewModel.retryStreams() },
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

                                // Top Header Overlay with progressive Eclipse-2 scroll-edge chrome
                                AdaptiveRelayTopBar(
                                    currentTab = currentTab,
                                    userDisplayName = userDisplayName,
                                    userPhotoUrl = userPhotoUrl,
                                    statusSubtitle = workspaceSummary.statusSubtitle,
                                    hasOverdueAlert = workspaceSummary.overdueInboxCount > 0,
                                    topEdgeProgress = chromeState.topEdgeProgress,
                                    appearance = appearance,
                                    onOpenProfile = { showProfileDialog = true },
                                    onOpenHistory = { activeRoute = RelayRoute.HISTORY },
                                    onOpenSettings = { activeRoute = RelayRoute.SETTINGS },
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .onSizeChanged { topBarHeightPx = it.height }
                                )

                                // Floating Primary Action Button anchored cleanly above navigation bar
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
                                            .align(Alignment.BottomEnd)
                                            .navigationBarsPadding()
                                            .padding(
                                                end = 16.dp,
                                                bottom = if (!useRail) {
                                                    if (appearance.glassyNavBar) 92.dp else 88.dp
                                                } else 18.dp
                                            )
                                            .testTag("fab_assign_task")
                                    )
                                }

                                // Bottom Navigation: Floating Glassy Scrub Pill OR Standard Solid Bar
                                if (!useRail) {
                                    if (appearance.glassyNavBar) {
                                        EclipseNavPill(
                                            tabs = RelayTab.entries,
                                            currentTab = currentTab,
                                            unreadAlerts = unreadAlerts,
                                            pagerPositionProvider = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                                            onScrubPosition = { pos ->
                                                navScrubChannel.trySend(pos)
                                            },
                                            onScrubStateChanged = { scrubbing ->
                                                isScrubbingNavPill = scrubbing
                                            },
                                            onSelectTab = { targetTab ->
                                                lastTabFromPagerSwipe = null
                                                if (currentTab != targetTab) {
                                                    currentTab = targetTab
                                                } else if (pagerState.currentPage != targetTab.ordinal ||
                                                    abs(pagerState.currentPageOffsetFraction) > 0.005f
                                                ) {
                                                    scope.launch {
                                                        isAnimatingTabScroll = true
                                                        try {
                                                            pagerState.animateScrollToPage(
                                                                page = targetTab.ordinal,
                                                                animationSpec = tween(
                                                                    durationMillis = 420,
                                                                    easing = FastOutSlowInEasing
                                                                )
                                                            )
                                                        } finally {
                                                            isAnimatingTabScroll = false
                                                        }
                                                    }
                                                }
                                            },
                                            onToggleDarkLight = {
                                                val nextMode = if (isCurrentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
                                                onUpdateAppearance { it.copy(themeMode = nextMode) }
                                                viewModel.emitMessage("Switched to ${nextMode.label} theme")
                                            },
                                            modifier = Modifier.align(Alignment.BottomCenter)
                                        )
                                    } else {
                                        StandardSolidBottomNavBar(
                                            tabs = RelayTab.entries,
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

            // Global Top-Anchored Slidable / Swipe-to-Dismiss Floating Toast Banner
            SlidableToastHost(
                toast = activeToast,
                onDismiss = { activeToast = null },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 6.dp)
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
            isStatsLoading = workspaceSummary.isLoading && currentUserProfile == null,
            hasNotificationPermission = hasNotificationPermission,
            appearance = appearance,
            onDismiss = { showProfileDialog = false },
            onOpenSettings = { activeRoute = RelayRoute.SETTINGS },
            onOpenHistory = { activeRoute = RelayRoute.HISTORY },
            onRequestNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onSignOut = {
                performSignOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    beforeSignOut = {
                        viewModel.awaitClearLocalRemindersOnSignOut()
                        withContext(Dispatchers.Main) {
                            onBeforeSignOut()
                        }
                    }
                )
            }
        )
    }

    // --- Modal Bottom Sheets ---

    if (showCreateGroupSheet) {
        CreateGroupSheet(
            busy = busy,
            onDismiss = { showCreateGroupSheet = false },
            onCreate = { name, type ->
                viewModel.createGroup(name, type) { createdGroup ->
                    showCreateGroupSheet = false
                    currentTab = RelayTab.GROUPS
                    groupForQr = createdGroup
                }
            }
        )
    }

    groupForQr?.let { qrGroup ->
        TeamQrInviteSheet(
            group = qrGroup,
            onDismiss = { groupForQr = null },
            onCopyFeedback = { viewModel.emitMessage(it) },
            onShareGroup = { shareGroupInvite(context, qrGroup) }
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
                viewModel.joinPreviewedInvite {
                    showJoinGroupSheet = false
                    currentTab = RelayTab.GROUPS
                }
            }
        )
    }

    taskForResponse?.let { target ->
        var extensionLimitReached by remember(target.id) { mutableStateOf(false) }
        LaunchedEffect(target.id) {
            runCatching {
                viewModel.observeTaskTimeline(target.id).collect { events ->
                    extensionLimitReached = TaskAccessPolicy.hasReachedExtensionLimit(target, events)
                }
            }
        }
        RefuseOrRescheduleSheet(
            task = target,
            busy = busy,
            extensionLimitReached = extensionLimitReached,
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
                    viewModel.reassignTask(target, newAssigneeId, newDueMillis) {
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
            },
            onEdit = {
                taskForEdit = liveTask
                activeRoute = RelayRoute.EDIT_TASK
            },
            onApproveReschedule = { viewModel.respondToReschedule(liveTask, approve = true) },
            onDeclineReschedule = { viewModel.respondToReschedule(liveTask, approve = false) },
            onReassign = { taskForReassign = liveTask },
            onQueueNextCycle = { viewModel.queueNextRecurringCycle(liveTask) }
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
    topEdgeProgress: Float,
    appearance: AppAppearanceState,
    onOpenProfile: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val screenTitle = when (currentTab) {
        RelayTab.INBOX -> "RelayDo"
        RelayTab.SENT -> "Assigned by You"
        RelayTab.GROUPS -> "Teams"
        RelayTab.ACTIVITY -> "Live Activity"
    }

    val scrollFillAlpha = (topEdgeProgress * 0.90f).coerceIn(0f, 0.90f)

    val profileAvatarButton: @Composable () -> Unit = {
        RelayIconButton(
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
        // Liquid Glass Top Bar Chrome (when enabled in Settings)
        appearance.liquidGlassEnabled -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = scrollFillAlpha * 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                    if (appearance.showTopBarHistoryButton) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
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
                    }

                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .liquidGlassSurface(shape = CircleShape, elevation = 10.dp, tintAlpha = 0.44f)
                            .clickable { onOpenSettings() }
                            .testTag("topbar_settings_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .liquidGlassSurface(shape = CircleShape, elevation = 10.dp, tintAlpha = 0.44f),
                        contentAlignment = Alignment.Center
                    ) {
                        profileAvatarButton()
                    }
                }
            }
        }

        // Standard Material 3 Expressive TopAppBar with Progressive Scroll Edge
        else -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = scrollFillAlpha))
            ) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface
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
                        if (appearance.showTopBarHistoryButton) {
                            IconButton(
                                onClick = onOpenHistory,
                                modifier = Modifier.testTag("topbar_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.History,
                                    contentDescription = "Task History",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("topbar_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        profileAvatarButton()
                    }
                )
                if (topEdgeProgress > 0.08f) {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = topEdgeProgress * 0.6f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: RelayTab,
    selected: Boolean,
    unreadAlerts: Int
) {
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "railTabScale"
    )
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    val iconModifier = Modifier.graphicsLayer {
        scaleX = iconScale
        scaleY = iconScale
    }
    if (tab == RelayTab.ACTIVITY && unreadAlerts > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (unreadAlerts > 9) "9+" else unreadAlerts.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label, modifier = iconModifier)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label, modifier = iconModifier)
    }
}
