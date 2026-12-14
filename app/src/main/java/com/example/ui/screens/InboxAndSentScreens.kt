package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SharedTask
import com.example.data.model.TaskCategory
import com.example.data.model.TaskGroup
import com.example.data.model.TaskStatus
import com.example.data.model.UiState
import com.example.domain.policy.TaskAccessPolicy
import com.example.domain.policy.TaskFilter
import com.example.ui.components.ExpressiveTaskCard
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.RelayCardDivider
import com.example.ui.components.RelayChip
import com.example.ui.components.RelayEmptyStateScene
import com.example.ui.components.RelayIconBadge
import com.example.ui.components.RelayIllustrationType
import com.example.ui.components.RelayOutlinedButton
import com.example.ui.components.RelayPrimaryButton
import com.example.ui.components.RelaySectionEyebrow
import com.example.ui.components.RelaySkeletonTaskFeed
import com.example.ui.components.RelaySolidCard
import com.example.ui.components.SwipeToDeleteContainer
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.RelayTypeTokens

@Composable
fun InboxScreen(
    tasksState: UiState<List<SharedTask>>,
    groups: List<TaskGroup>,
    groupsLoaded: Boolean,
    currentUserId: String,
    nowMillis: Long,
    onTaskClick: (SharedTask) -> Unit,
    onCompleteTask: (SharedTask) -> Unit,
    onRespondTask: (SharedTask) -> Unit,
    onDeleteTask: (SharedTask) -> Unit,
    onCreateGroupClick: () -> Unit,
    onAssignTaskClick: () -> Unit
) {
    var selectedFilter by rememberSaveable { mutableStateOf(TaskFilter.ACTIVE) }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    val activeGroupIds = remember(groups) { groups.map { it.id }.toSet() }
    val hasAssignableTeam = remember(groups, currentUserId) {
        groups.any { TaskAccessPolicy.canAssignInGroup(it, currentUserId) }
    }

    val activeFilterCount = (if (selectedFilter != TaskFilter.ACTIVE) 1 else 0) +
        (if (selectedCategory != null) 1 else 0)

    AnimatedContent(
        targetState = when (tasksState) {
            is UiState.Loading -> 0
            is UiState.Error -> 1
            is UiState.Success -> 2
        },
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
        label = "inboxLoadFade"
    ) { phase ->
        when (phase) {
            0 -> RelaySkeletonTaskFeed(showCompactHeader = true)
            1 -> ErrorStateBox((tasksState as? UiState.Error)?.message ?: "Failed to load tasks")
            else -> {
            val allTasks = (tasksState as? UiState.Success)?.data.orEmpty().filter { !it.deleted }
            val activeCount = remember(allTasks, activeGroupIds, groupsLoaded) {
                allTasks.count { task ->
                    !TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded) &&
                        (task.statusEnum() == TaskStatus.PENDING || task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED)
                }
            }
            val overdueCount = remember(allTasks, activeGroupIds, groupsLoaded, nowMillis) {
                allTasks.count { task ->
                    !TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded) &&
                        task.isOverdue(nowMillis)
                }
            }
            val completedCount = remember(allTasks) {
                allTasks.count { it.statusEnum() == TaskStatus.COMPLETED }
            }

            val filtered = remember(allTasks, selectedFilter, selectedCategory, activeGroupIds, groupsLoaded, nowMillis) {
                TaskAccessPolicy.filterInboxTasks(
                    tasks = allTasks,
                    statusFilter = selectedFilter,
                    categoryName = selectedCategory,
                    activeGroupIds = activeGroupIds,
                    groupsLoaded = groupsLoaded,
                    nowMillis = nowMillis
                )
            }

            val adaptive = LocalAdaptiveLayout.current
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = adaptive.horizontalPadding, end = adaptive.horizontalPadding, top = 6.dp, bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Clean Solid Hero Dashboard
                item(key = "inbox_hero", contentType = "hero_summary") {
                    ExpressiveHeroSummary(
                        eyebrow = if (overdueCount > 0) "ACTION NEEDED" else "OVERVIEW",
                        headline = if (overdueCount > 0) "$overdueCount overdue" else "$activeCount to relay",
                        subline = if (overdueCount > 0) {
                            "Check off overdue items to stop persistent reminders."
                        } else if (activeCount == 0) {
                            "All caught up across ${groups.size} team${if (groups.size == 1) "" else "s"}."
                        } else {
                            "Complete tasks to send exact completion timestamps."
                        },
                        leftMetricLabel = "Active",
                        leftMetricValue = activeCount.toString(),
                        rightMetricLabel = "Completed",
                        rightMetricValue = completedCount.toString(),
                        highlightAlert = overdueCount > 0
                    )
                }

                // Clean Section Bar with Right-Aligned Filter Button (opens combined bottom sheet)
                item(key = "inbox_filter_header", contentType = "filter_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RelaySectionEyebrow(
                                text = "Assigned to you (${filtered.size})",
                                modifier = Modifier.weight(1f)
                            )

                            Surface(
                                color = if (activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                shape = CircleShape,
                                border = BorderStroke(
                                    width = if (activeFilterCount > 0) 1.dp else 0.75.dp,
                                    color = if (activeFilterCount > 0) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { showFilterSheet = true }
                                    .testTag("inbox_filter_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = "Open task filters",
                                        tint = if (activeFilterCount > 0) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Filter",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (activeFilterCount > 0) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (activeFilterCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = activeFilterCount.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Compact active filter indicator pill with quick-reset when non-default filters are active
                        if (activeFilterCount > 0) {
                            val summaryParts = buildList {
                                if (selectedFilter != TaskFilter.ACTIVE) add(selectedFilter.label)
                                selectedCategory?.let { raw ->
                                    add(TaskCategory.fromRaw(raw).label)
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            selectedFilter = TaskFilter.ACTIVE
                                            selectedCategory = null
                                        }
                                        .testTag("inbox_clear_filters_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = "Filtered: ${summaryParts.joinToString(" • ")}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Reset filters",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "inbox_empty", contentType = "empty_scene") {
                        val isFilteredEmpty = activeFilterCount > 0 && allTasks.isNotEmpty()
                        ExpressiveEmptyCard(
                            title = when {
                                isFilteredEmpty -> "No matching tasks"
                                groups.isEmpty() -> "Create a Duo or Squad"
                                else -> "No tasks in this view"
                            },
                            subtitle = when {
                                isFilteredEmpty -> "Adjust or reset your status and category filters to see other tasks."
                                groups.isEmpty() -> "Start a Duo or Squad in the Teams tab, share your invite link, and relay tasks with live alerts."
                                !hasAssignableTeam -> "Invite at least one teammate to a team before assigning tasks."
                                else -> "Tasks assigned to you appear here with live countdowns and lockscreen alerts."
                            },
                            buttonLabel = when {
                                isFilteredEmpty -> "Reset Filters"
                                groups.isEmpty() || !hasAssignableTeam -> "Open Teams"
                                else -> "Assign a Task"
                            },
                            onButtonClick = when {
                                isFilteredEmpty -> {
                                    {
                                        selectedFilter = TaskFilter.ACTIVE
                                        selectedCategory = null
                                    }
                                }
                                groups.isEmpty() || !hasAssignableTeam -> onCreateGroupClick
                                else -> onAssignTaskClick
                            }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }, contentType = { "task_card" }) { task ->
                        val isLeftTeam = TaskAccessPolicy.isTaskFromLeftTeam(
                            task = task,
                            activeGroupIds = activeGroupIds,
                            groupsLoaded = groupsLoaded
                        )
                        val canComplete = TaskAccessPolicy.canCompleteTask(task, currentUserId, isLeftTeam)
                        val canRespond = TaskAccessPolicy.canRespondToTask(task, currentUserId, isLeftTeam)
                        val canDelete = TaskAccessPolicy.canDeleteTask(task, currentUserId, isLeftTeam)

                        SwipeToDeleteContainer(
                            enabled = canDelete,
                            onDelete = { onDeleteTask(task) },
                            modifier = Modifier.animateItem()
                        ) {
                            ExpressiveTaskCard(
                                task = task,
                                isAssigneeView = true,
                                nowMillis = nowMillis,
                                isLeftTeam = isLeftTeam,
                                onCardClick = { onTaskClick(task) },
                                onComplete = if (canComplete) {
                                    { onCompleteTask(task) }
                                } else null,
                                onRespond = if (canRespond) {
                                    { onRespondTask(task) }
                                } else null,
                                onDelete = if (canDelete) {
                                    { onDeleteTask(task) }
                                } else null
                            )
                        }
                    }
                }
            }

            if (showFilterSheet) {
                InboxFilterBottomSheet(
                    selectedFilter = selectedFilter,
                    selectedCategory = selectedCategory,
                    activeCount = activeCount,
                    overdueCount = overdueCount,
                    completedCount = completedCount,
                    totalCount = allTasks.size,
                    matchingCount = filtered.size,
                    onSelectFilter = { selectedFilter = it },
                    onSelectCategory = { selectedCategory = it },
                    onReset = {
                        selectedFilter = TaskFilter.ACTIVE
                        selectedCategory = null
                    },
                    onDismiss = { showFilterSheet = false }
                )
            }
            }
        }
    }
}

/**
 * Unified Material 3 Expressive / MIUI Bottom Sheet housing both Status and Category filters
 * so the Home feed remains spacious, clean, and uncluttered.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun InboxFilterBottomSheet(
    selectedFilter: TaskFilter,
    selectedCategory: String?,
    activeCount: Int,
    overdueCount: Int,
    completedCount: Int,
    totalCount: Int,
    matchingCount: Int,
    onSelectFilter: (TaskFilter) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hasChanges = selectedFilter != TaskFilter.ACTIVE || selectedCategory != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(
            topStart = appearance.sheetCornerRadius,
            topEnd = appearance.sheetCornerRadius
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    RelaySectionEyebrow("Inbox View")
                    Text(
                        text = "Filter Tasks",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                RelayIconBadge(
                    icon = Icons.Outlined.Tune,
                    tint = MaterialTheme.colorScheme.primary,
                    size = 42.dp,
                    iconSize = 20.dp,
                    circle = true
                )
            }

            // Section 1: Status Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RelaySectionEyebrow("Status")
                RelaySolidCard {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TaskFilter.entries.forEach { filter ->
                            val count = when (filter) {
                                TaskFilter.ACTIVE -> activeCount
                                TaskFilter.OVERDUE -> overdueCount
                                TaskFilter.COMPLETED -> completedCount
                                TaskFilter.ALL -> totalCount
                            }
                            RelayChip(
                                selected = selectedFilter == filter,
                                onClick = { onSelectFilter(filter) },
                                label = "${filter.label} ($count)",
                                modifier = Modifier.testTag("inbox_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Section 2: Category Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RelaySectionEyebrow("Category")
                RelaySolidCard {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RelayChip(
                            selected = selectedCategory == null,
                            onClick = { onSelectCategory(null) },
                            label = "All Categories",
                            modifier = Modifier.testTag("inbox_category_all")
                        )
                        TaskCategory.entries.forEach { category ->
                            RelayChip(
                                selected = selectedCategory == category.name,
                                onClick = {
                                    onSelectCategory(
                                        if (selectedCategory == category.name) null else category.name
                                    )
                                },
                                label = category.label,
                                leadingIcon = categoryIcon(category),
                                modifier = Modifier.testTag("inbox_category_${category.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RelayOutlinedButton(
                    onClick = onReset,
                    enabled = hasChanges,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("inbox_filter_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Reset", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                RelayPrimaryButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("inbox_filter_apply_button")
                ) {
                    Text(
                        "Show $matchingCount Task${if (matchingCount == 1) "" else "s"}",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
fun SentScreen(
    tasksState: UiState<List<SharedTask>>,
    groups: List<TaskGroup>,
    groupsLoaded: Boolean,
    currentUserId: String,
    nowMillis: Long,
    onTaskClick: (SharedTask) -> Unit,
    onApproveReschedule: (SharedTask) -> Unit,
    onDeclineReschedule: (SharedTask) -> Unit,
    onNudgeNow: (SharedTask) -> Unit,
    onReassignTask: (SharedTask) -> Unit,
    onQueueNextCycle: (SharedTask) -> Unit,
    onDeleteTask: (SharedTask) -> Unit,
    onAssignTaskClick: () -> Unit,
    onCreateGroupClick: () -> Unit
) {
    var selectedFilter by rememberSaveable { mutableStateOf(TaskFilter.ALL) }
    val activeGroupIds = remember(groups) { groups.map { it.id }.toSet() }
    val hasAssignableTeam = remember(groups, currentUserId) {
        groups.any { TaskAccessPolicy.canAssignInGroup(it, currentUserId) }
    }

    AnimatedContent(
        targetState = when (tasksState) {
            is UiState.Loading -> 0
            is UiState.Error -> 1
            is UiState.Success -> 2
        },
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
        label = "sentLoadFade"
    ) { phase ->
        when (phase) {
            0 -> RelaySkeletonTaskFeed(showCompactHeader = true)
            1 -> ErrorStateBox((tasksState as? UiState.Error)?.message ?: "Failed to load sent tasks")
            else -> {
            val allTasks = (tasksState as? UiState.Success)?.data.orEmpty().filter { !it.deleted }
            val proposalCount = allTasks.count { task ->
                !TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded) &&
                    task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED
            }
            val completedCount = allTasks.count { it.statusEnum() == TaskStatus.COMPLETED }
            val overdueCount = allTasks.count { task ->
                !TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded) &&
                    task.isOverdue(nowMillis)
            }

            val filtered = remember(allTasks, selectedFilter, activeGroupIds, groupsLoaded, nowMillis) {
                TaskAccessPolicy.filterSentTasks(
                    tasks = allTasks,
                    statusFilter = selectedFilter,
                    activeGroupIds = activeGroupIds,
                    groupsLoaded = groupsLoaded,
                    nowMillis = nowMillis
                )
            }

            val adaptive = LocalAdaptiveLayout.current
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = adaptive.horizontalPadding, end = adaptive.horizontalPadding, top = 6.dp, bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "sent_hero", contentType = "hero_summary") {
                    ExpressiveHeroSummary(
                        eyebrow = if (proposalCount > 0) "TIME REQUEST" else "DELEGATED",
                        headline = if (proposalCount > 0) "$proposalCount proposal${if (proposalCount > 1) "s" else ""}"
                        else "$completedCount finished",
                        subline = if (proposalCount > 0) {
                            "A teammate proposed a new due time — approve or keep the original."
                        } else {
                            "Track completion times, send overdue nudges, or swipe left to remove."
                        },
                        leftMetricLabel = "Overdue",
                        leftMetricValue = overdueCount.toString(),
                        rightMetricLabel = "Total Sent",
                        rightMetricValue = allTasks.size.toString(),
                        highlightAlert = proposalCount > 0 || overdueCount > 0
                    )
                }

                item(key = "sent_filters", contentType = "filter_chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TaskFilter.entries, key = { it.name }) { filter ->
                            RelayChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = filter.label,
                                modifier = Modifier.testTag("sent_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "sent_empty", contentType = "empty_scene") {
                        ExpressiveEmptyCard(
                            title = if (!hasAssignableTeam) "Invite a teammate first" else "No sent tasks here",
                            subtitle = if (!hasAssignableTeam) {
                                "Create a Duo or Squad and invite at least one teammate to delegate tasks."
                            } else {
                                "Tap Assign Task to delegate a one-time, daily, or weekly task with custom overdue alerts."
                            },
                            buttonLabel = if (!hasAssignableTeam) "Open Teams" else "Assign Task",
                            onButtonClick = if (!hasAssignableTeam) onCreateGroupClick else onAssignTaskClick,
                            illustrationType = RelayIllustrationType.SENT_EMPTY
                        )
                    }
                } else {
                    item(key = "sent_list_eyebrow", contentType = "eyebrow") {
                        RelaySectionEyebrow("Assigned by you (${filtered.size})")
                    }
                    items(filtered, key = { it.id }, contentType = { "task_card" }) { task ->
                        val isLeftTeam = TaskAccessPolicy.isTaskFromLeftTeam(
                            task = task,
                            activeGroupIds = activeGroupIds,
                            groupsLoaded = groupsLoaded
                        )
                        val canManage = TaskAccessPolicy.canManageSentTask(task, currentUserId, isLeftTeam)

                        SwipeToDeleteContainer(
                            enabled = true,
                            onDelete = { onDeleteTask(task) },
                            modifier = Modifier.animateItem()
                        ) {
                            ExpressiveTaskCard(
                                task = task,
                                isAssigneeView = false,
                                nowMillis = nowMillis,
                                isLeftTeam = isLeftTeam,
                                onCardClick = { onTaskClick(task) },
                                onApproveReschedule = if (canManage) {
                                    { onApproveReschedule(task) }
                                } else null,
                                onDeclineReschedule = if (canManage) {
                                    { onDeclineReschedule(task) }
                                } else null,
                                onNudgeNow = if (canManage) {
                                    { onNudgeNow(task) }
                                } else null,
                                onReassign = if (canManage) {
                                    { onReassignTask(task) }
                                } else null,
                                onQueueNextCycle = if (canManage) {
                                    { onQueueNextCycle(task) }
                                } else null,
                                onDelete = { onDeleteTask(task) }
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpressiveHeroSummary(
    eyebrow: String,
    headline: String,
    subline: String,
    leftMetricLabel: String,
    leftMetricValue: String,
    rightMetricLabel: String,
    rightMetricValue: String,
    highlightAlert: Boolean
) {
    val appearance = LocalAppAppearance.current
    val accent = if (highlightAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    RelaySolidCard(
        cornerRadius = appearance.heroCornerRadius,
        borderColor = if (highlightAlert) MaterialTheme.colorScheme.error.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    RelayIconBadge(
                        icon = if (highlightAlert) Icons.Outlined.Alarm else Icons.Outlined.TaskAlt,
                        tint = accent,
                        containerColor = accent.copy(alpha = 0.14f),
                        size = 38.dp,
                        iconSize = 20.dp,
                        circle = true
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = headline,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = accent.copy(alpha = 0.14f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = eyebrow,
                                    style = RelayTypeTokens.SectionEyebrow,
                                    color = accent,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = subline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroMetricBlock(
                    label = leftMetricLabel,
                    value = leftMetricValue,
                    accent = if (highlightAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                HeroMetricBlock(
                    label = rightMetricLabel,
                    value = rightMetricValue,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroMetricBlock(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(if (appearance.isMiui) 10.dp else 13.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ExpressiveEmptyCard(
    title: String,
    subtitle: String,
    buttonLabel: String,
    onButtonClick: () -> Unit,
    illustrationType: RelayIllustrationType = RelayIllustrationType.INBOX_EMPTY
) {
    RelayEmptyStateScene(
        type = illustrationType,
        title = title,
        subtitle = subtitle,
        actionLabel = buttonLabel,
        onActionClick = onButtonClick
    )
}

@Composable
fun LoadingStateBox(label: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ErrorStateBox(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        RelaySolidCard(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Something went wrong",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
