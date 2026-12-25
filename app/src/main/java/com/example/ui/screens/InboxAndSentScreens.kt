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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskGroup
import com.example.domain.model.TaskImportance
import com.example.domain.model.TaskStatus
import com.example.domain.model.UiState
import com.example.domain.policy.TaskAccessPolicy
import com.example.domain.policy.TaskFilter
import com.example.domain.policy.TaskFilterCriteria
import com.example.ui.components.ExpressiveTaskCard
import com.example.ui.components.LocalAdaptiveLayout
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
import com.example.ui.components.importanceAccentColor
import com.example.ui.components.importanceIcon
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.ProvideRelayScaledDensity
import com.example.ui.theme.RelayTypeTokens

@Composable
fun InboxScreen(
    tasksState: UiState<List<SharedTask>>,
    groups: List<TaskGroup>,
    groupsLoaded: Boolean,
    currentUserId: String,
    nowMillis: Long,
    filterCriteria: TaskFilterCriteria = TaskFilterCriteria(status = TaskFilter.ACTIVE),
    onFilterCriteriaChange: (TaskFilterCriteria) -> Unit = {},
    nestedScrollModifier: Modifier = Modifier,
    topContentPadding: Dp = 0.dp,
    onRetry: (() -> Unit)? = null,
    onTaskClick: (SharedTask) -> Unit,
    onCompleteTask: (SharedTask) -> Unit,
    onRespondTask: (SharedTask) -> Unit,
    onDeleteTask: (SharedTask) -> Unit,
    onCreateGroupClick: () -> Unit,
    onAssignTaskClick: () -> Unit
) {
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    val activeGroupIds = remember(groups) { groups.map { it.id }.toSet() }
    val hasAssignableTeam = remember(groups, currentUserId) {
        groups.any { TaskAccessPolicy.canAssignInGroup(it, currentUserId) }
    }

    val activeFilterCount = activeCriteriaCount(filterCriteria, defaultStatus = TaskFilter.ACTIVE)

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
            0 -> Box(modifier = Modifier.padding(top = topContentPadding)) {
                RelaySkeletonTaskFeed(showCompactHeader = true)
            }
            1 -> Box(modifier = Modifier.padding(top = topContentPadding)) {
                ErrorStateBox(
                    message = (tasksState as? UiState.Error)?.message ?: "Failed to load tasks",
                    onRetry = onRetry
                )
            }
            else -> {
            val allTasks = remember(tasksState) {
                (tasksState as? UiState.Success)?.data.orEmpty().filter { !it.deleted }
            }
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
            val refusedCount = remember(allTasks) {
                allTasks.count { it.statusEnum() == TaskStatus.REFUSED }
            }

            val filtered = remember(allTasks, filterCriteria, activeGroupIds, groupsLoaded, nowMillis) {
                TaskAccessPolicy.filterTasks(
                    tasks = allTasks,
                    criteria = filterCriteria,
                    activeGroupIds = activeGroupIds,
                    groupsLoaded = groupsLoaded,
                    nowMillis = nowMillis
                )
            }

            val adaptive = LocalAdaptiveLayout.current
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(nestedScrollModifier),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = topContentPadding + 6.dp,
                    bottom = 118.dp
                ),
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

                // Inline Search + Combined Filter Trigger Header
                item(key = "inbox_filter_header", contentType = "filter_header") {
                    TaskSearchAndFilterBar(
                        eyebrowText = "Assigned to you (${filtered.size})",
                        criteria = filterCriteria,
                        defaultStatus = TaskFilter.ACTIVE,
                        activeFilterCount = activeFilterCount,
                        onCriteriaChange = onFilterCriteriaChange,
                        onOpenFilterSheet = { showFilterSheet = true },
                        tagPrefix = "inbox"
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "inbox_empty", contentType = "empty_scene") {
                        val isFilteredEmpty = (activeFilterCount > 0 || filterCriteria.searchQuery.isNotBlank()) && allTasks.isNotEmpty()
                        ExpressiveEmptyCard(
                            title = when {
                                isFilteredEmpty -> "No matching tasks"
                                groups.isEmpty() -> "Create a Duo or Squad"
                                else -> "All Caught Up"
                            },
                            subtitle = when {
                                isFilteredEmpty -> "Adjust or reset your search, status, category, and priority filters."
                                groups.isEmpty() -> "Start a Duo or Squad in the Teams tab, share your team code or QR, and relay tasks with live alerts."
                                !hasAssignableTeam -> "Invite at least one teammate using your team code or QR before assigning tasks."
                                else -> "Tasks assigned to you appear here with live countdowns and lockscreen alerts."
                            },
                            buttonLabel = when {
                                isFilteredEmpty -> "Reset Filters"
                                groups.isEmpty() || !hasAssignableTeam -> "Open Teams"
                                else -> null
                            },
                            buttonIcon = if (isFilteredEmpty) Icons.Rounded.RestartAlt else Icons.Rounded.Add,
                            onButtonClick = when {
                                isFilteredEmpty -> {
                                    { onFilterCriteriaChange(TaskFilterCriteria(status = TaskFilter.ACTIVE)) }
                                }
                                groups.isEmpty() || !hasAssignableTeam -> onCreateGroupClick
                                else -> null
                            }
                        )
                    }
                } else {
                    responsiveTaskCards(
                        tasks = filtered,
                        columns = adaptive.gridColumns
                    ) { task ->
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
                            onDelete = { onDeleteTask(task) }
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
                TaskFilterBottomSheet(
                    sectionLabel = "Inbox View",
                    criteria = filterCriteria,
                    defaultStatus = TaskFilter.ACTIVE,
                    activeCount = activeCount,
                    overdueCount = overdueCount,
                    completedCount = completedCount,
                    refusedCount = refusedCount,
                    totalCount = allTasks.size,
                    matchingCount = filtered.size,
                    tagPrefix = "inbox",
                    onCriteriaChange = onFilterCriteriaChange,
                    onReset = { onFilterCriteriaChange(TaskFilterCriteria(status = TaskFilter.ACTIVE)) },
                    onDismiss = { showFilterSheet = false }
                )
            }
            }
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
    filterCriteria: TaskFilterCriteria = TaskFilterCriteria(status = TaskFilter.ALL),
    onFilterCriteriaChange: (TaskFilterCriteria) -> Unit = {},
    nestedScrollModifier: Modifier = Modifier,
    topContentPadding: Dp = 0.dp,
    onRetry: (() -> Unit)? = null,
    onTaskClick: (SharedTask) -> Unit,
    onApproveReschedule: (SharedTask) -> Unit,
    onDeclineReschedule: (SharedTask) -> Unit,
    onNudgeNow: (SharedTask) -> Unit,
    onReassignTask: (SharedTask) -> Unit,
    onEditTask: (SharedTask) -> Unit = {},
    onQueueNextCycle: (SharedTask) -> Unit,
    onDeleteTask: (SharedTask) -> Unit,
    onAssignTaskClick: () -> Unit,
    onCreateGroupClick: () -> Unit
) {
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    val activeGroupIds = remember(groups) { groups.map { it.id }.toSet() }
    val hasAssignableTeam = remember(groups, currentUserId) {
        groups.any { TaskAccessPolicy.canAssignInGroup(it, currentUserId) }
    }
    val activeFilterCount = activeCriteriaCount(filterCriteria, defaultStatus = TaskFilter.ALL)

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
            0 -> Box(modifier = Modifier.padding(top = topContentPadding)) {
                RelaySkeletonTaskFeed(showCompactHeader = true)
            }
            1 -> Box(modifier = Modifier.padding(top = topContentPadding)) {
                ErrorStateBox(
                    message = (tasksState as? UiState.Error)?.message ?: "Failed to load sent tasks",
                    onRetry = onRetry
                )
            }
            else -> {
            val allTasks = remember(tasksState) {
                (tasksState as? UiState.Success)?.data.orEmpty().filter { !it.deleted }
            }
            val activeCount = remember(allTasks, activeGroupIds, groupsLoaded) {
                allTasks.count { task ->
                    !TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded) &&
                        (task.statusEnum() == TaskStatus.PENDING || task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED)
                }
            }
            val proposalCount = remember(allTasks, activeGroupIds, groupsLoaded) {
                allTasks.count { task ->
                    !TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded) &&
                        task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED
                }
            }
            val completedCount = remember(allTasks) {
                allTasks.count { it.statusEnum() == TaskStatus.COMPLETED }
            }
            val refusedCount = remember(allTasks) {
                allTasks.count { it.statusEnum() == TaskStatus.REFUSED }
            }
            val overdueCount = remember(allTasks, activeGroupIds, groupsLoaded, nowMillis) {
                allTasks.count { task ->
                    !TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded) &&
                        task.isOverdue(nowMillis)
                }
            }

            val filtered = remember(allTasks, filterCriteria, activeGroupIds, groupsLoaded, nowMillis) {
                TaskAccessPolicy.filterTasks(
                    tasks = allTasks,
                    criteria = filterCriteria,
                    activeGroupIds = activeGroupIds,
                    groupsLoaded = groupsLoaded,
                    nowMillis = nowMillis
                )
            }

            val adaptive = LocalAdaptiveLayout.current
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(nestedScrollModifier),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = topContentPadding + 6.dp,
                    bottom = 118.dp
                ),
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
                            "Track completion times, edit details, send nudges, or tap Delete."
                        },
                        leftMetricLabel = "Overdue",
                        leftMetricValue = overdueCount.toString(),
                        rightMetricLabel = "Total Sent",
                        rightMetricValue = allTasks.size.toString(),
                        highlightAlert = proposalCount > 0 || overdueCount > 0
                    )
                }

                item(key = "sent_filters", contentType = "filter_header") {
                    TaskSearchAndFilterBar(
                        eyebrowText = "Assigned by you (${filtered.size})",
                        criteria = filterCriteria,
                        defaultStatus = TaskFilter.ALL,
                        activeFilterCount = activeFilterCount,
                        onCriteriaChange = onFilterCriteriaChange,
                        onOpenFilterSheet = { showFilterSheet = true },
                        tagPrefix = "sent"
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "sent_empty", contentType = "empty_scene") {
                        val isFilteredEmpty = (activeFilterCount > 0 || filterCriteria.searchQuery.isNotBlank()) && allTasks.isNotEmpty()
                        ExpressiveEmptyCard(
                            title = when {
                                isFilteredEmpty -> "No matching sent tasks"
                                !hasAssignableTeam -> "Invite a teammate first"
                                else -> "No sent tasks here"
                            },
                            subtitle = when {
                                isFilteredEmpty -> "No delegated tasks match your active search or filters."
                                !hasAssignableTeam -> "Create a Duo or Squad and invite at least one teammate to delegate tasks."
                                else -> "Tap Assign Task to delegate a one-time, daily, or weekly task with custom overdue alerts."
                            },
                            buttonLabel = when {
                                isFilteredEmpty -> "Reset Filters"
                                !hasAssignableTeam -> "Open Teams"
                                else -> "Assign Task"
                            },
                            buttonIcon = if (isFilteredEmpty) Icons.Rounded.RestartAlt else Icons.Rounded.Add,
                            onButtonClick = when {
                                isFilteredEmpty -> {
                                    { onFilterCriteriaChange(TaskFilterCriteria(status = TaskFilter.ALL)) }
                                }
                                !hasAssignableTeam -> onCreateGroupClick
                                else -> onAssignTaskClick
                            },
                            illustrationType = RelayIllustrationType.SENT_EMPTY
                        )
                    }
                } else {
                    responsiveTaskCards(
                        tasks = filtered,
                        columns = adaptive.gridColumns
                    ) { task ->
                        val isLeftTeam = TaskAccessPolicy.isTaskFromLeftTeam(
                            task = task,
                            activeGroupIds = activeGroupIds,
                            groupsLoaded = groupsLoaded
                        )
                        val canManage = TaskAccessPolicy.canManageSentTask(task, currentUserId, isLeftTeam)
                        val canEdit = TaskAccessPolicy.canEditSentTask(task, currentUserId, isLeftTeam)
                        val canNudge = TaskAccessPolicy.canNudgeSentTask(task, currentUserId, isLeftTeam)

                        // Sent cards intentionally omit swipe-to-delete so horizontal tab swiping
                        // works smoothly anywhere over cards as well as free space.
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
                            onNudgeNow = if (canNudge) {
                                { onNudgeNow(task) }
                            } else null,
                            onReassign = if (canManage) {
                                { onReassignTask(task) }
                            } else null,
                            onEdit = if (canEdit) {
                                { onEditTask(task) }
                            } else null,
                            onQueueNextCycle = if (canManage) {
                                { onQueueNextCycle(task) }
                            } else null,
                            onDelete = { onDeleteTask(task) }
                        )
                    }
                }
            }

            if (showFilterSheet) {
                TaskFilterBottomSheet(
                    sectionLabel = "Sent View",
                    criteria = filterCriteria,
                    defaultStatus = TaskFilter.ALL,
                    activeCount = activeCount,
                    overdueCount = overdueCount,
                    completedCount = completedCount,
                    refusedCount = refusedCount,
                    totalCount = allTasks.size,
                    matchingCount = filtered.size,
                    tagPrefix = "sent",
                    onCriteriaChange = onFilterCriteriaChange,
                    onReset = { onFilterCriteriaChange(TaskFilterCriteria(status = TaskFilter.ALL)) },
                    onDismiss = { showFilterSheet = false }
                )
            }
            }
        }
    }
}

private fun activeCriteriaCount(criteria: TaskFilterCriteria, defaultStatus: TaskFilter): Int =
    (if (criteria.status != defaultStatus) 1 else 0) +
        (if (criteria.category != null) 1 else 0) +
        (if (criteria.importance != null) 1 else 0) +
        (if (criteria.sortOption != com.example.domain.policy.TaskSortOption.DUE_SOONEST) 1 else 0)

private fun LazyListScope.responsiveTaskCards(
    tasks: List<SharedTask>,
    columns: Int,
    itemContent: @Composable (SharedTask) -> Unit
) {
    if (columns <= 1) {
        items(tasks, key = { it.id }, contentType = { "task_card" }) { task ->
            Box(modifier = Modifier.animateItem()) {
                itemContent(task)
            }
        }
    } else {
        val rows = tasks.chunked(columns)
        items(
            items = rows,
            key = { row -> row.joinToString("|") { it.id } },
            contentType = { "task_grid_row" }
        ) { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { task ->
                    Box(modifier = Modifier.weight(1f)) {
                        itemContent(task)
                    }
                }
                repeat(columns - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TaskSearchAndFilterBar(
    eyebrowText: String,
    criteria: TaskFilterCriteria,
    defaultStatus: TaskFilter,
    activeFilterCount: Int,
    onCriteriaChange: (TaskFilterCriteria) -> Unit,
    onOpenFilterSheet: () -> Unit,
    tagPrefix: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = criteria.searchQuery,
            onValueChange = { q -> onCriteriaChange(criteria.copy(searchQuery = q)) },
            placeholder = { Text("Search tasks, people, teams…") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (criteria.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onCriteriaChange(criteria.copy(searchQuery = "")) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_search_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RelaySectionEyebrow(
                text = eyebrowText,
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
                    .clickable(onClick = onOpenFilterSheet)
                    .testTag("${tagPrefix}_filter_button")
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

        if (activeFilterCount > 0) {
            val summaryParts = buildList {
                if (criteria.status != defaultStatus) add(criteria.status.label)
                criteria.category?.let { add(it.label) }
                criteria.importance?.let { add(it.label) }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CircleShape,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        onCriteriaChange(TaskFilterCriteria(status = defaultStatus, searchQuery = criteria.searchQuery))
                    }
                    .testTag("${tagPrefix}_clear_filters_pill")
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TaskFilterBottomSheet(
    sectionLabel: String,
    criteria: TaskFilterCriteria,
    defaultStatus: TaskFilter,
    activeCount: Int,
    overdueCount: Int,
    completedCount: Int,
    refusedCount: Int,
    totalCount: Int,
    matchingCount: Int,
    tagPrefix: String,
    onCriteriaChange: (TaskFilterCriteria) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hasChanges = activeCriteriaCount(criteria, defaultStatus) > 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(
            topStart = appearance.sheetCornerRadius,
            topEnd = appearance.sheetCornerRadius
        )
    ) {
        ProvideRelayScaledDensity(contentColor = MaterialTheme.colorScheme.onSurface) {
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
                    RelaySectionEyebrow(sectionLabel)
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
                                TaskFilter.REFUSED -> refusedCount
                                TaskFilter.ALL -> totalCount
                            }
                            RelayChip(
                                selected = criteria.status == filter,
                                onClick = { onCriteriaChange(criteria.copy(status = filter)) },
                                label = "${filter.label} ($count)",
                                modifier = Modifier.testTag("${tagPrefix}_filter_${filter.name.lowercase()}")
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
                            selected = criteria.category == null,
                            onClick = { onCriteriaChange(criteria.copy(category = null)) },
                            label = "All Categories",
                            modifier = Modifier.testTag("${tagPrefix}_category_all")
                        )
                        TaskCategory.entries.forEach { category ->
                            RelayChip(
                                selected = criteria.category == category,
                                onClick = {
                                    onCriteriaChange(
                                        criteria.copy(category = if (criteria.category == category) null else category)
                                    )
                                },
                                label = category.label,
                                leadingIcon = categoryIcon(category),
                                modifier = Modifier.testTag("${tagPrefix}_category_${category.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Section 3: Priority Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RelaySectionEyebrow("Priority")
                RelaySolidCard {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RelayChip(
                            selected = criteria.importance == null,
                            onClick = { onCriteriaChange(criteria.copy(importance = null)) },
                            label = "All Priorities",
                            modifier = Modifier.testTag("${tagPrefix}_importance_all")
                        )
                        TaskImportance.entries.forEach { imp ->
                            val impAccent = importanceAccentColor(imp)
                            RelayChip(
                                selected = criteria.importance == imp,
                                onClick = {
                                    onCriteriaChange(
                                        criteria.copy(importance = if (criteria.importance == imp) null else imp)
                                    )
                                },
                                label = imp.label,
                                leadingIcon = importanceIcon(imp),
                                accentColor = impAccent,
                                modifier = Modifier.testTag("${tagPrefix}_importance_${imp.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Section 4: Sort Order
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RelaySectionEyebrow("Sort By")
                RelaySolidCard {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.example.domain.policy.TaskSortOption.entries.forEach { option ->
                            RelayChip(
                                selected = criteria.sortOption == option,
                                onClick = { onCriteriaChange(criteria.copy(sortOption = option)) },
                                label = option.label,
                                modifier = Modifier.testTag("${tagPrefix}_sort_${option.name.lowercase()}")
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
                        .testTag("${tagPrefix}_filter_reset_button")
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
                        .testTag("${tagPrefix}_filter_apply_button")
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
        shape = RoundedCornerShape(13.dp),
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
    buttonLabel: String? = null,
    buttonIcon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.Add,
    onButtonClick: (() -> Unit)? = null,
    illustrationType: RelayIllustrationType = RelayIllustrationType.INBOX_EMPTY
) {
    RelayEmptyStateScene(
        type = illustrationType,
        title = title,
        subtitle = subtitle,
        actionLabel = buttonLabel,
        actionIcon = buttonIcon,
        onActionClick = onButtonClick
    )
}

@Composable
fun ErrorStateBox(
    message: String,
    onRetry: (() -> Unit)? = null
) {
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
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = "Something went wrong",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )
                if (onRetry != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    RelayPrimaryButton(onClick = onRetry) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            }
        }
    }
}
