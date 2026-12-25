package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.RelayFormatters
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskStatus
import com.example.ui.components.ImportanceBadge
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.RelayChip
import com.example.ui.components.RelayEmptyStateScene
import com.example.ui.components.RelayIllustrationType
import com.example.ui.components.RelayPredictiveBackContainer
import com.example.ui.components.RelaySectionEyebrow
import com.example.ui.components.RelaySolidCard
import com.example.ui.components.SmallIconPill
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.RelayTypeTokens
import com.example.ui.theme.relaySuccessColor
import com.example.ui.theme.relayWarningColor

private enum class HistoryFilter(val label: String) {
    ALL("All"),
    TO_ME("Assigned to Me"),
    BY_ME("Assigned by Me"),
    COMPLETED("Completed"),
    REFUSED("Refused"),
    RESCHEDULED("Rescheduled"),
    DELETED("Deleted")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    allTasks: List<SharedTask>,
    currentUserId: String,
    onTaskClick: (SharedTask) -> Unit,
    onBack: () -> Unit
) {
    var selectedFilter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val adaptive = LocalAdaptiveLayout.current
    val successColor = relaySuccessColor()

    val sortedHistory = remember(allTasks) {
        allTasks.sortedByDescending {
            it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
        }
    }

    val filtered = remember(sortedHistory, selectedFilter, searchQuery, currentUserId) {
        val needle = searchQuery.trim().lowercase()
        sortedHistory.filter { task ->
            val matchesFilter = when (selectedFilter) {
                HistoryFilter.ALL -> true
                HistoryFilter.TO_ME -> task.assigneeId == currentUserId
                HistoryFilter.BY_ME -> task.assignerId == currentUserId
                HistoryFilter.COMPLETED -> task.statusEnum() == TaskStatus.COMPLETED
                HistoryFilter.REFUSED -> task.statusEnum() == TaskStatus.REFUSED
                HistoryFilter.RESCHEDULED -> task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED || task.rescheduleCount > 0L
                HistoryFilter.DELETED -> task.deleted
            }
            val matchesQuery = needle.isEmpty() ||
                task.title.lowercase().contains(needle) ||
                task.description.lowercase().contains(needle) ||
                task.groupName.lowercase().contains(needle) ||
                task.assignerName.lowercase().contains(needle) ||
                task.assigneeName.lowercase().contains(needle)
            matchesFilter && matchesQuery
        }
    }

    val totalCount = remember(sortedHistory) { sortedHistory.size }
    val completedCount = remember(sortedHistory) {
        sortedHistory.count { !it.deleted && it.statusEnum() == TaskStatus.COMPLETED }
    }
    val refusedCount = remember(sortedHistory) {
        sortedHistory.count { !it.deleted && it.statusEnum() == TaskStatus.REFUSED }
    }
    val deletedCount = remember(sortedHistory) { sortedHistory.count { it.deleted } }

    RelayPredictiveBackContainer(onBack = onBack) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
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
                        onClick = onBack,
                        modifier = Modifier.testTag("history_back_button")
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
                            text = "Task History",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Who assigned what, when, and outcomes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Solid Summary Metrics Strip
                item(key = "history_summary", contentType = "summary") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HistoryStatCard(
                            label = "TOTAL",
                            value = totalCount.toString(),
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatCard(
                            label = "DONE",
                            value = completedCount.toString(),
                            accent = successColor,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatCard(
                            label = "REFUSED",
                            value = refusedCount.toString(),
                            accent = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatCard(
                            label = "DELETED",
                            value = deletedCount.toString(),
                            accent = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Search Bar
                item(key = "history_search", contentType = "search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search history, people, teams…") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_search_input")
                    )
                }

                // Filter Chips
                item(key = "history_filters", contentType = "filter_chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(HistoryFilter.entries, key = { it.name }) { filter ->
                            RelayChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = filter.label,
                                modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "history_empty", contentType = "empty_scene") {
                        RelayEmptyStateScene(
                            type = RelayIllustrationType.HISTORY_EMPTY,
                            title = if (searchQuery.isNotBlank()) "No Matching History" else "No Task History",
                            subtitle = if (searchQuery.isNotBlank()) {
                                "Try a different keyword or reset your search filter."
                            } else {
                                "Every task you assign or receive is logged here with assignment timestamp, who assigned it, and outcome."
                            }
                        )
                    }
                } else {
                    item(key = "history_log_eyebrow", contentType = "eyebrow") {
                        RelaySectionEyebrow("Timeline Log (${filtered.size})")
                    }
                    if (adaptive.gridColumns > 1) {
                        val rows = filtered.chunked(adaptive.gridColumns)
                        items(
                            items = rows,
                            key = { row -> row.joinToString("|") { it.id } },
                            contentType = { "history_grid_row" }
                        ) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                row.forEach { task ->
                                    HistoryEntryCard(
                                        task = task,
                                        currentUserId = currentUserId,
                                        onClick = { onTaskClick(task) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(adaptive.gridColumns - row.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }, contentType = { "history_card" }) { task ->
                            HistoryEntryCard(
                                task = task,
                                currentUserId = currentUserId,
                                onClick = { onTaskClick(task) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
    }
}

@Composable
private fun HistoryStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    RelaySolidCard(modifier = modifier, cornerRadius = 18.dp) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = RelayTypeTokens.TabularMetric,
                color = accent
            )
            Text(
                text = label,
                style = RelayTypeTokens.SectionEyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryEntryCard(
    task: SharedTask,
    currentUserId: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = task.statusEnum()
    val assignedByLabel = if (task.assignerId == currentUserId) "You" else task.assignerName
    val assignedToLabel = if (task.assigneeId == currentUserId) "You" else task.assigneeName
    val successColor = relaySuccessColor()
    val warningColor = relayWarningColor()

    val (statusIcon, statusLabel, statusColor) = when (status) {
        TaskStatus.COMPLETED -> Triple(Icons.Outlined.CheckCircle, "Completed", successColor)
        TaskStatus.REFUSED -> Triple(Icons.Outlined.DoNotDisturbOn, "Refused", MaterialTheme.colorScheme.error)
        TaskStatus.RESCHEDULE_PROPOSED -> Triple(Icons.Outlined.EventRepeat, "Reschedule Requested", warningColor)
        TaskStatus.PENDING -> Triple(Icons.Outlined.Schedule, "Active", MaterialTheme.colorScheme.primary)
    }

    RelaySolidCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_item_${task.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallIconPill(
                    icon = statusIcon,
                    text = statusLabel,
                    container = statusColor.copy(alpha = 0.14f),
                    content = statusColor
                )
                if (task.deleted) {
                    SmallIconPill(
                        icon = Icons.Outlined.DeleteOutline,
                        text = "Deleted",
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = task.groupName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            // Who assigned to whom + timestamps
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = assignedByLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "assigned to",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = assignedToLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "Assigned ${RelayFormatters.formatDateTime(task.createdAt)} • Due ${RelayFormatters.formatDateTime(task.dueAt)}",
                        style = RelayTypeTokens.TabularCaption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (status == TaskStatus.COMPLETED && task.completedAt != null) {
                        Text(
                            text = RelayFormatters.formatCompletionTiming(task.completedAt, task.dueAt),
                            style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.SemiBold),
                            color = successColor
                        )
                    }

                    if (status == TaskStatus.REFUSED) {
                        Text(
                            text = if (!task.refusalReason.isNullOrBlank()) {
                                "Refused — \"${task.refusalReason}\""
                            } else {
                                "Refused by ${task.assigneeName}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (task.deleted) {
                        val who = task.deletedByName?.takeIf { it.isNotBlank() } ?: "Teammate"
                        Text(
                            text = "Deleted by $who • ${RelayFormatters.formatDateTime(task.deletedAt)}",
                            style = RelayTypeTokens.TabularCaption,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ImportanceBadge(task.importanceEnum())
                SmallIconPill(
                    icon = categoryIcon(task.categoryEnum()),
                    text = task.categoryEnum().label,
                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                    content = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (task.nudgeCount > 0L) {
                    SmallIconPill(
                        icon = Icons.Outlined.NotificationsActive,
                        text = "${task.nudgeCount} nudge${if (task.nudgeCount == 1L) "" else "s"}",
                        container = MaterialTheme.colorScheme.surfaceContainerHigh,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (task.rescheduleCount > 0L) {
                    SmallIconPill(
                        icon = Icons.Outlined.EventRepeat,
                        text = "${task.rescheduleCount}x moved",
                        container = MaterialTheme.colorScheme.surfaceContainerHigh,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!task.notifyImmediately) {
                    SmallIconPill(
                        icon = Icons.Outlined.NotificationsOff,
                        text = "Quiet Assign",
                        container = MaterialTheme.colorScheme.surfaceContainerHigh,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
