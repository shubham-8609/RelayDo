package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SharedTask
import com.example.data.model.TaskCategory
import com.example.data.model.TaskGroup
import com.example.data.model.TaskStatus
import com.example.data.model.UiState
import com.example.ui.components.ExpressiveTaskCard
import com.example.ui.theme.MonoFontFamily

private enum class TaskFilter(val label: String) {
    ACTIVE("Active"),
    OVERDUE("Overdue"),
    COMPLETED("Done"),
    ALL("All")
}

@Composable
fun InboxScreen(
    tasksState: UiState<List<SharedTask>>,
    groups: List<TaskGroup>,
    nowMillis: Long,
    onTaskClick: (SharedTask) -> Unit,
    onCompleteTask: (SharedTask) -> Unit,
    onRespondTask: (SharedTask) -> Unit,
    onCreateGroupClick: () -> Unit,
    onAssignTaskClick: () -> Unit
) {
    var selectedFilter by rememberSaveable { mutableStateOf(TaskFilter.ACTIVE) }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }

    when (tasksState) {
        is UiState.Loading -> LoadingStateBox("Syncing your tasks...")
        is UiState.Error -> ErrorStateBox(tasksState.message)
        is UiState.Success -> {
            val allTasks = tasksState.data
            val activeCount = allTasks.count {
                it.statusEnum() == TaskStatus.PENDING || it.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED
            }
            val overdueCount = allTasks.count { it.isOverdue(nowMillis) }
            val completedCount = allTasks.count { it.statusEnum() == TaskStatus.COMPLETED }

            val filtered = remember(allTasks, selectedFilter, selectedCategory, nowMillis) {
                allTasks.filter { task ->
                    val statusMatches = when (selectedFilter) {
                        TaskFilter.ACTIVE -> task.statusEnum() == TaskStatus.PENDING ||
                            task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED
                        TaskFilter.OVERDUE -> task.isOverdue(nowMillis)
                        TaskFilter.COMPLETED -> task.statusEnum() == TaskStatus.COMPLETED
                        TaskFilter.ALL -> true
                    }
                    val catMatches = selectedCategory == null || task.category == selectedCategory
                    statusMatches && catMatches
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "inbox_hero") {
                    ExpressiveHeroSummary(
                        headline = if (overdueCount > 0) "$overdueCount overdue" else "$activeCount to relay",
                        subline = if (overdueCount > 0) {
                            "Check off overdue items to stop persistent reminders."
                        } else if (activeCount == 0) {
                            "All caught up! Your Duos and Squads are in sync."
                        } else {
                            "Tap the check circle to send your exact completion time."
                        },
                        leftMetricLabel = "Active",
                        leftMetricValue = activeCount.toString(),
                        rightMetricLabel = "Completed",
                        rightMetricValue = completedCount.toString(),
                        highlightAlert = overdueCount > 0
                    )
                }

                item(key = "inbox_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TaskFilter.entries) { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    label = { Text(filter.label) },
                                    shape = CircleShape,
                                    modifier = Modifier.testTag("inbox_filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategory = null },
                                    label = { Text("All Categories") },
                                    shape = CircleShape
                                )
                            }
                            items(TaskCategory.entries) { category ->
                                FilterChip(
                                    selected = selectedCategory == category.name,
                                    onClick = {
                                        selectedCategory = if (selectedCategory == category.name) null else category.name
                                    },
                                    label = { Text(category.label) },
                                    shape = CircleShape
                                )
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "inbox_empty") {
                        ExpressiveEmptyCard(
                            title = if (groups.isEmpty()) "Create a Duo or Squad first" else "No tasks in this view",
                            subtitle = if (groups.isEmpty()) {
                                "Start a Duo with a partner or a Squad with your team, share your invite link, and assign your first task."
                            } else {
                                "Tasks assigned to you will appear here instantly with due countdowns and alerts."
                            },
                            buttonLabel = if (groups.isEmpty()) "Create Duo or Squad" else "Assign a Task",
                            onButtonClick = if (groups.isEmpty()) onCreateGroupClick else onAssignTaskClick
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { task ->
                        ExpressiveTaskCard(
                            task = task,
                            isAssigneeView = true,
                            nowMillis = nowMillis,
                            onCardClick = { onTaskClick(task) },
                            onComplete = { onCompleteTask(task) },
                            onRespond = if (task.allowRefusal) {
                                { onRespondTask(task) }
                            } else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SentScreen(
    tasksState: UiState<List<SharedTask>>,
    groups: List<TaskGroup>,
    nowMillis: Long,
    onTaskClick: (SharedTask) -> Unit,
    onApproveReschedule: (SharedTask) -> Unit,
    onDeclineReschedule: (SharedTask) -> Unit,
    onNudgeNow: (SharedTask) -> Unit,
    onReassignTask: (SharedTask) -> Unit,
    onQueueNextCycle: (SharedTask) -> Unit,
    onAssignTaskClick: () -> Unit,
    onCreateGroupClick: () -> Unit
) {
    var selectedFilter by rememberSaveable { mutableStateOf(TaskFilter.ALL) }

    when (tasksState) {
        is UiState.Loading -> LoadingStateBox("Loading assigned tasks...")
        is UiState.Error -> ErrorStateBox(tasksState.message)
        is UiState.Success -> {
            val allTasks = tasksState.data
            val proposalCount = allTasks.count { it.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED }
            val completedCount = allTasks.count { it.statusEnum() == TaskStatus.COMPLETED }
            val overdueCount = allTasks.count { it.isOverdue(nowMillis) }

            val filtered = remember(allTasks, selectedFilter, nowMillis) {
                allTasks.filter { task ->
                    when (selectedFilter) {
                        TaskFilter.ACTIVE -> task.statusEnum() == TaskStatus.PENDING ||
                            task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED
                        TaskFilter.OVERDUE -> task.isOverdue(nowMillis)
                        TaskFilter.COMPLETED -> task.statusEnum() == TaskStatus.COMPLETED
                        TaskFilter.ALL -> true
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "sent_hero") {
                    ExpressiveHeroSummary(
                        headline = if (proposalCount > 0) "$proposalCount time request${if (proposalCount > 1) "s" else ""}"
                        else "$completedCount finished",
                        subline = if (proposalCount > 0) {
                            "A teammate proposed a new due time—approve or keep the original."
                        } else {
                            "Monitor completion timestamps, send instant nudges, or reassign refused tasks."
                        },
                        leftMetricLabel = "Overdue",
                        leftMetricValue = overdueCount.toString(),
                        rightMetricLabel = "Total Sent",
                        rightMetricValue = allTasks.size.toString(),
                        highlightAlert = proposalCount > 0 || overdueCount > 0
                    )
                }

                item(key = "sent_filters") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TaskFilter.entries) { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter.label) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("sent_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "sent_empty") {
                        ExpressiveEmptyCard(
                            title = if (groups.isEmpty()) "No teams yet" else "No sent tasks here",
                            subtitle = if (groups.isEmpty()) {
                                "Create a Duo or Squad and invite someone with a link to start delegating tasks."
                            } else {
                                "Tap Assign Task to delegate a one-time, daily, or weekly task with custom overdue alerts."
                            },
                            buttonLabel = if (groups.isEmpty()) "Create Duo or Squad" else "Assign Task",
                            onButtonClick = if (groups.isEmpty()) onCreateGroupClick else onAssignTaskClick
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { task ->
                        ExpressiveTaskCard(
                            task = task,
                            isAssigneeView = false,
                            nowMillis = nowMillis,
                            onCardClick = { onTaskClick(task) },
                            onApproveReschedule = { onApproveReschedule(task) },
                            onDeclineReschedule = { onDeclineReschedule(task) },
                            onNudgeNow = { onNudgeNow(task) },
                            onReassign = { onReassignTask(task) },
                            onQueueNextCycle = { onQueueNextCycle(task) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExpressiveHeroSummary(
    headline: String,
    subline: String,
    leftMetricLabel: String,
    leftMetricValue: String,
    rightMetricLabel: String,
    rightMetricValue: String,
    highlightAlert: Boolean
) {
    val startColor = if (highlightAlert) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val endColor = if (highlightAlert) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
    }
    val textColor = if (highlightAlert) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(Brush.linearGradient(listOf(startColor, endColor)))
            .padding(22.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.displaySmall,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor.copy(alpha = 0.85f)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (highlightAlert) Icons.Rounded.Alarm else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Asymmetric split stat pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1.25f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = leftMetricLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = leftMetricValue,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = rightMetricLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = rightMetricValue,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExpressiveEmptyCard(
    title: String,
    subtitle: String,
    buttonLabel: String,
    onButtonClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(32.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_squad_1797166098193),
                contentDescription = "Teammates handing off a task",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(24.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onButtonClick,
                shape = CircleShape,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_state_cta")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(buttonLabel)
            }
        }
    }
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
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(36.dp)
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
