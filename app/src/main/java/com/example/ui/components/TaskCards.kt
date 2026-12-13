package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoNotDisturbAlt
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RelayFormatters
import com.example.data.model.SharedTask
import com.example.data.model.TaskCadence
import com.example.data.model.TaskCategory
import com.example.data.model.TaskImportance
import com.example.data.model.TaskStatus
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.MonoFontFamily

fun categoryIcon(category: TaskCategory): ImageVector = when (category) {
    TaskCategory.PRODUCTIVITY -> Icons.Rounded.Workspaces
    TaskCategory.CHORES -> Icons.Rounded.Home
    TaskCategory.ERRANDS -> Icons.Rounded.ShoppingBag
    TaskCategory.FITNESS -> Icons.Rounded.FitnessCenter
    TaskCategory.STUDY -> Icons.Rounded.School
    TaskCategory.PERSONAL -> Icons.Rounded.Person
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDeleteContainer(
    enabled: Boolean = true,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (!enabled) {
        Box(modifier = modifier) { content() }
        return
    }
    val appearance = LocalAppAppearance.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        modifier = modifier,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(appearance.cardCornerRadius))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Delete",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete item",
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        },
        content = { content() }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpressiveTaskCard(
    task: SharedTask,
    isAssigneeView: Boolean,
    nowMillis: Long,
    onCardClick: () -> Unit,
    onComplete: (() -> Unit)? = null,
    onRespond: (() -> Unit)? = null,
    onApproveReschedule: (() -> Unit)? = null,
    onDeclineReschedule: (() -> Unit)? = null,
    onNudgeNow: (() -> Unit)? = null,
    onQueueNextCycle: (() -> Unit)? = null,
    onReassign: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val appearance = LocalAppAppearance.current
    val cardShape = RoundedCornerShape(appearance.cardCornerRadius)
    val status = task.statusEnum()
    val importance = task.importanceEnum()
    val category = task.categoryEnum()
    val cadence = task.cadenceEnum()
    val overdue = task.isOverdue(nowMillis)
    val completed = status == TaskStatus.COMPLETED

    val containerColor by animateColorAsState(
        targetValue = when {
            appearance.isMiui && completed -> MaterialTheme.colorScheme.surfaceContainerLow
            appearance.isMiui && overdue -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
            appearance.isMiui -> MaterialTheme.colorScheme.surfaceContainerLow
            completed -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
            status == TaskStatus.REFUSED -> MaterialTheme.colorScheme.surfaceContainerHigh
            overdue -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            status == TaskStatus.RESCHEDULE_PROPOSED -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "taskCardColor"
    )

    val checkScale by animateFloatAsState(
        targetValue = if (completed) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "checkScale"
    )

    val cardModifier = Modifier
        .fillMaxWidth()
        .clip(cardShape)
        .clickable(onClick = onCardClick)
        .testTag("task_card_${task.id}")

    val cardInner: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(18.dp)) {
            // Top Row: Importance + Category + Cadence + Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ImportanceBadge(importance = importance)
                    SmallIconPill(
                        icon = categoryIcon(category),
                        text = category.label,
                        container = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (cadence != TaskCadence.ONCE) {
                        SmallIconPill(
                            icon = Icons.Rounded.Repeat,
                            text = cadence.label,
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                // Group pill + optional delete icon on right
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        shape = appearance.chipShape
                    ) {
                        Text(
                            text = task.groupName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("quick_delete_task_${task.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete task",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Main Title + Quick Check Circle (Authentic MIUI circle vs Expressive check)
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isAssigneeView && (status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED || completed)) {
                    RelayCheckCircle(
                        checked = completed,
                        onClick = if (!completed && onComplete != null) onComplete else null,
                        contentDescription = if (completed) "Task completed" else "Mark task completed",
                        modifier = Modifier
                            .scale(checkScale)
                            .testTag("complete_task_button_${task.id}")
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (task.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isAssigneeView) {
                            "Assigned by ${task.assignerName}"
                        } else {
                            "Assigned to ${task.assigneeName}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Due Date / Time + Persistent Nudge / Refusal Badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val dueContainer = when {
                    completed -> MaterialTheme.colorScheme.secondaryContainer
                    overdue -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.surface
                }
                val dueContent = when {
                    completed -> MaterialTheme.colorScheme.onSecondaryContainer
                    overdue -> MaterialTheme.colorScheme.onError
                    else -> MaterialTheme.colorScheme.onSurface
                }

                Surface(color = dueContainer, shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (overdue) Icons.Rounded.Alarm else Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = dueContent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (completed) {
                                "Due ${RelayFormatters.formatDateTime(task.dueAt)}"
                            } else {
                                "${RelayFormatters.formatDateTime(task.dueAt)} • ${RelayFormatters.formatDueRelative(task.dueMillis(), nowMillis)}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = dueContent
                        )
                    }
                }

                if (task.persistentOverdueEnabled && !completed && status != TaskStatus.REFUSED) {
                    SmallIconPill(
                        icon = Icons.Rounded.NotificationsActive,
                        text = "Nudges every ${task.intervalMinutesInt()}m",
                        container = if (overdue) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.tertiaryContainer,
                        content = if (overdue) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }

                if (!task.allowRefusal && !completed) {
                    SmallIconPill(
                        icon = Icons.Rounded.Lock,
                        text = "Mandatory",
                        container = MaterialTheme.colorScheme.surfaceContainerHighest,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!task.notifyImmediately) {
                    SmallIconPill(
                        icon = Icons.Rounded.NotificationsOff,
                        text = "Quiet",
                        container = MaterialTheme.colorScheme.surfaceContainerHighest,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Completion Timestamp Banner (Visible to Assigner & Assignee!)
            if (completed) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${task.assigneeName} • ${RelayFormatters.formatCompletionTiming(task.completedAt, task.dueAt)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSecondary
                        )
                    }
                }
            }

            // Refused Banner
            if (status == TaskStatus.REFUSED) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoNotDisturbAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = buildString {
                                append("Refused by ${task.assigneeName}")
                                if (!task.refusalReason.isNullOrBlank()) {
                                    append(": \"${task.refusalReason}\"")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Reschedule Proposed Banner (+ Assigner Approve / Keep actions)
            if (status == TaskStatus.RESCHEDULE_PROPOSED && task.proposedDueAt != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EventRepeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Suggested new time: ${RelayFormatters.formatDateTime(task.proposedDueAt)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (!task.proposedReason.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "\"${task.proposedReason}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (!isAssigneeView && onApproveReschedule != null && onDeclineReschedule != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onApproveReschedule,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("approve_reschedule_${task.id}")
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Approve")
                                }
                                OutlinedButton(
                                    onClick = onDeclineReschedule,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("decline_reschedule_${task.id}")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Keep Original")
                                }
                            }
                        }
                    }
                }
            }

            // Contextual Action Bar
            if (isAssigneeView && (status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED)) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onComplete != null) {
                        RelayPrimaryButton(
                            onClick = onComplete,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("action_complete_${task.id}")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Complete")
                        }
                    }
                    if (task.allowRefusal && onRespond != null) {
                        RelayTonalButton(
                            onClick = onRespond,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("action_respond_${task.id}")
                        ) {
                            Icon(Icons.Rounded.EventRepeat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Refuse / Time")
                        }
                    }
                }
            } else if (!isAssigneeView) {
                val showNudge = (status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED) && onNudgeNow != null
                val showReassign = status == TaskStatus.REFUSED && onReassign != null
                val showNextCycle = completed && cadence != TaskCadence.ONCE && onQueueNextCycle != null

                if (showNudge || showReassign || showNextCycle) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showNudge) {
                            RelayTonalButton(
                                onClick = onNudgeNow!!,
                                colors = if (overdue) {
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                } else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("nudge_now_${task.id}")
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (overdue) "Nudge Overdue Now" else "Send Nudge")
                            }
                        }
                        if (showReassign) {
                            RelayPrimaryButton(
                                onClick = onReassign!!,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reassign_${task.id}")
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reassign Task")
                            }
                        }
                        if (showNextCycle) {
                            RelayTonalButton(
                                onClick = onQueueNextCycle!!,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("next_cycle_${task.id}")
                            ) {
                                Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Queue Next ${cadence.label}")
                            }
                        }
                    }
                }
            }
        }
    }

    if (appearance.liquidGlassEnabled && !appearance.isMiui && !overdue && !completed) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(shape = cardShape, elevation = 10.dp, tintAlpha = 0.42f)
                .clickable(onClick = onCardClick)
                .testTag("task_card_${task.id}")
        ) {
            cardInner()
        }
    } else {
        Surface(
            color = containerColor,
            shape = cardShape,
            border = if (appearance.isMiui) {
                BorderStroke(0.75.dp, if (overdue) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant)
            } else null,
            tonalElevation = if (appearance.isMiui || completed) 0.dp else 2.dp,
            modifier = cardModifier
        ) {
            cardInner()
        }
    }
}

@Composable
fun ImportanceBadge(importance: TaskImportance) {
    val (bg, fg) = when (importance) {
        TaskImportance.URGENT -> MaterialTheme.colorScheme.error to MaterialTheme.colorScheme.onError
        TaskImportance.HIGH -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        TaskImportance.MEDIUM -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        TaskImportance.LOW -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    SmallIconPill(
        icon = Icons.Rounded.Bolt,
        text = importance.label,
        container = bg,
        content = fg
    )
}

@Composable
fun SmallIconPill(
    icon: ImageVector,
    text: String,
    container: Color,
    content: Color
) {
    val appearance = LocalAppAppearance.current
    Surface(
        color = container,
        shape = appearance.chipShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = content,
                maxLines = 1
            )
        }
    }
}
