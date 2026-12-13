package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbAlt
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RelayFormatters
import com.example.data.model.SharedTask
import com.example.data.model.TaskStatus
import com.example.ui.components.ImportanceBadge
import com.example.ui.components.RelayChip
import com.example.ui.components.SmallIconPill
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.MonoFontFamily

private enum class HistoryFilter(val label: String) {
    ALL("All"),
    TO_ME("Assigned to Me"),
    BY_ME("Assigned by Me"),
    COMPLETED("Completed"),
    REFUSED("Refused"),
    RESCHEDULED("Rescheduled")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    allTasks: List<SharedTask>,
    currentUserId: String,
    onTaskClick: (SharedTask) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val appearance = LocalAppAppearance.current
    val cardShape = RoundedCornerShape(appearance.cardCornerRadius)
    var selectedFilter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }

    val sortedHistory = remember(allTasks) {
        allTasks.sortedByDescending {
            it.createdAt?.toDate()?.time ?: it.updatedAt?.toDate()?.time ?: 0L
        }
    }

    val filtered = remember(sortedHistory, selectedFilter, currentUserId) {
        sortedHistory.filter { task ->
            when (selectedFilter) {
                HistoryFilter.ALL -> true
                HistoryFilter.TO_ME -> task.assigneeId == currentUserId
                HistoryFilter.BY_ME -> task.assignerId == currentUserId
                HistoryFilter.COMPLETED -> task.statusEnum() == TaskStatus.COMPLETED
                HistoryFilter.REFUSED -> task.statusEnum() == TaskStatus.REFUSED
                HistoryFilter.RESCHEDULED -> task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED
            }
        }
    }

    val totalCount = sortedHistory.size
    val completedCount = sortedHistory.count { it.statusEnum() == TaskStatus.COMPLETED }
    val refusedCount = sortedHistory.count { it.statusEnum() == TaskStatus.REFUSED }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("history_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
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
                // Summary Strip
                item(key = "history_summary") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HistoryStatCard(
                            label = "Total",
                            value = totalCount.toString(),
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatCard(
                            label = "Completed",
                            value = completedCount.toString(),
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            content = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatCard(
                            label = "Refused",
                            value = refusedCount.toString(),
                            container = MaterialTheme.colorScheme.errorContainer,
                            content = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Filter Chips
                item(key = "history_filters") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(HistoryFilter.entries) { filter ->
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
                    item(key = "history_empty") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = cardShape,
                            border = if (appearance.isMiui) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(42.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "No task history here yet",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Every task you assign or receive is logged here with assignment timestamp, who assigned it, and whether it was completed or refused.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { task ->
                        HistoryEntryCard(
                            task = task,
                            currentUserId = currentUserId,
                            onClick = { onTaskClick(task) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryStatCard(
    label: String,
    value: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    Surface(
        color = container,
        shape = RoundedCornerShape(if (appearance.isMiui) 16.dp else 22.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = content
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = content.copy(alpha = 0.85f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryEntryCard(
    task: SharedTask,
    currentUserId: String,
    onClick: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    val shape = RoundedCornerShape(appearance.cardCornerRadius)
    val status = task.statusEnum()
    val assignedByLabel = if (task.assignerId == currentUserId) "${task.assignerName} (You)" else task.assignerName
    val assignedToLabel = if (task.assigneeId == currentUserId) "${task.assigneeName} (You)" else task.assigneeName

    val (statusIcon, statusLabel, statusBg, statusFg) = when (status) {
        TaskStatus.COMPLETED -> Quad(
            Icons.Rounded.CheckCircle,
            "Completed",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        TaskStatus.REFUSED -> Quad(
            Icons.Rounded.DoNotDisturbAlt,
            "Refused",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        TaskStatus.RESCHEDULE_PROPOSED -> Quad(
            Icons.Rounded.EventRepeat,
            "Reschedule Requested",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        TaskStatus.PENDING -> Quad(
            Icons.Rounded.Schedule,
            "Active • Not Refused",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        border = if (appearance.isMiui) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        tonalElevation = if (appearance.isMiui) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("history_item_${task.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallIconPill(
                    icon = statusIcon,
                    text = statusLabel,
                    container = statusBg,
                    content = statusFg
                )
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

            // Who assigned to whom
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(if (appearance.isMiui) 12.dp else 16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = assignedByLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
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
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = "Assigned on ${RelayFormatters.formatDateTime(task.createdAt)} • Due ${RelayFormatters.formatDateTime(task.dueAt)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (status == TaskStatus.COMPLETED && task.completedAt != null) {
                        Text(
                            text = RelayFormatters.formatCompletionTiming(task.completedAt, task.dueAt),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.secondary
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
                if (!task.notifyImmediately) {
                    SmallIconPill(
                        icon = Icons.Rounded.NotificationsOff,
                        text = "Quiet Assign",
                        container = MaterialTheme.colorScheme.surfaceContainerHigh,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
