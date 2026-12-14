package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.ui.theme.RelayTypeTokens

fun categoryIcon(category: TaskCategory): ImageVector = when (category) {
    TaskCategory.PRODUCTIVITY -> Icons.Outlined.Workspaces
    TaskCategory.CHORES -> Icons.Outlined.Home
    TaskCategory.ERRANDS -> Icons.Outlined.ShoppingBag
    TaskCategory.FITNESS -> Icons.Outlined.FitnessCenter
    TaskCategory.STUDY -> Icons.Outlined.School
    TaskCategory.PERSONAL -> Icons.Outlined.PersonOutline
}

fun importanceIcon(importance: TaskImportance): ImageVector = when (importance) {
    TaskImportance.URGENT -> Icons.Rounded.PriorityHigh
    TaskImportance.HIGH -> Icons.Outlined.Bolt
    TaskImportance.MEDIUM -> Icons.Rounded.Flag
    TaskImportance.LOW -> Icons.Outlined.Schedule
}

@Composable
fun importanceAccentColor(importance: TaskImportance): Color = when (importance) {
    TaskImportance.URGENT -> Color(0xFFE53935)
    TaskImportance.HIGH -> Color(0xFFFB8C00)
    TaskImportance.MEDIUM -> MaterialTheme.colorScheme.primary
    TaskImportance.LOW -> Color(0xFF16A085)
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
                        imageVector = Icons.Outlined.DeleteOutline,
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
    isLeftTeam: Boolean = false,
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
    val status = task.statusEnum()
    val importance = task.importanceEnum()
    val category = task.categoryEnum()
    val cadence = task.cadenceEnum()
    val overdue = !isLeftTeam && task.isOverdue(nowMillis)
    val completed = status == TaskStatus.COMPLETED

    val borderColor = when {
        isLeftTeam -> MaterialTheme.colorScheme.outlineVariant
        overdue -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        status == TaskStatus.RESCHEDULE_PROPOSED -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
        completed -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val checkScaleState = animateFloatAsState(
        targetValue = if (completed) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "checkScale"
    )

    val stripColor = when {
        isLeftTeam -> MaterialTheme.colorScheme.outlineVariant
        overdue -> MaterialTheme.colorScheme.error
        completed -> MaterialTheme.colorScheme.secondary
        else -> importanceAccentColor(importance)
    }
    val cardPadding = if (appearance.compactTaskCards) 12.dp else 15.dp
    val sectionGap = if (appearance.compactTaskCards) 7.dp else 10.dp

    // Always solid opaque card background following unified design system!
    RelaySolidCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        borderColor = borderColor,
        onClick = onCardClick,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 420f))
            .testTag("task_card_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            if (appearance.showImportanceAccentBar) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .padding(vertical = 10.dp)
                        .clip(CircleShape)
                        .background(stripColor)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = if (appearance.showImportanceAccentBar) cardPadding - 2.dp else cardPadding,
                        end = cardPadding,
                        top = cardPadding,
                        bottom = cardPadding
                    )
            ) {
            // Top Row: Importance + Category + Cadence + Team & Delete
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
                    if (isLeftTeam) {
                        SmallIconPill(
                            icon = Icons.AutoMirrored.Rounded.ExitToApp,
                            text = "Left Team",
                            container = MaterialTheme.colorScheme.errorContainer,
                            content = MaterialTheme.colorScheme.onErrorContainer
                        )
                    } else {
                        ImportanceBadge(importance = importance)
                    }
                    SmallIconPill(
                        icon = categoryIcon(category),
                        text = category.label,
                        container = MaterialTheme.colorScheme.surfaceContainerHigh,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (cadence != TaskCadence.ONCE && !isLeftTeam) {
                        SmallIconPill(
                            icon = Icons.Outlined.Repeat,
                            text = cadence.label,
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = appearance.chipShape,
                        modifier = Modifier.widthIn(max = 148.dp)
                    ) {
                        Text(
                            text = task.groupName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("quick_delete_task_${task.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete task",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(sectionGap))

            // Title + Check Circle
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!isLeftTeam && isAssigneeView && (status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED || completed)) {
                    RelayCheckCircle(
                        checked = completed,
                        onClick = if (!completed && onComplete != null) onComplete else null,
                        contentDescription = if (completed) "Task completed" else "Mark task completed",
                        modifier = Modifier
                            .graphicsLayer {
                                val s = checkScaleState.value
                                scaleX = s
                                scaleY = s
                            }
                            .testTag("complete_task_button_${task.id}")
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            textDecoration = if (completed || isLeftTeam) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (isLeftTeam) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (task.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = if (isAssigneeView) {
                            "From ${task.assignerName}"
                        } else {
                            "To ${task.assigneeName}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(sectionGap))

            // Metadata Pills: Single concise relative due time (exact date/time lives in Task Details)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val dueContainer = when {
                    completed -> MaterialTheme.colorScheme.secondaryContainer
                    overdue -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val dueContent = when {
                    completed -> MaterialTheme.colorScheme.onSecondaryContainer
                    overdue -> MaterialTheme.colorScheme.onError
                    else -> MaterialTheme.colorScheme.onSurface
                }

                Surface(color = dueContainer, shape = RoundedCornerShape(10.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (overdue) Icons.Outlined.Alarm else if (completed) Icons.Outlined.CheckCircle else Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = dueContent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (completed) {
                                "Completed"
                            } else {
                                RelayFormatters.formatDueRelative(task.dueMillis(), nowMillis)
                            },
                            style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.SemiBold),
                            color = dueContent
                        )
                    }
                }

                if (task.persistentOverdueEnabled && !completed && status != TaskStatus.REFUSED) {
                    SmallIconPill(
                        icon = Icons.Outlined.NotificationsActive,
                        text = "Every ${task.intervalMinutesInt()}m",
                        container = if (overdue) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        content = if (overdue) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.tertiary
                    )
                }

                if (!task.allowRefusal && !completed) {
                    SmallIconPill(
                        icon = Icons.Outlined.Lock,
                        text = "Mandatory",
                        container = MaterialTheme.colorScheme.surfaceContainerHigh,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!task.notifyImmediately) {
                    SmallIconPill(
                        icon = Icons.Outlined.NotificationsOff,
                        text = "Quiet",
                        container = MaterialTheme.colorScheme.surfaceContainerHigh,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Completion Timestamp Banner
            if (completed) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "${task.assigneeName} • ${RelayFormatters.formatCompletionTiming(task.completedAt, task.dueAt)}",
                            style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Refused Banner
            if (status == TaskStatus.REFUSED) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DoNotDisturbOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(17.dp)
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

            // Reschedule Proposal Banner
            if (status == TaskStatus.RESCHEDULE_PROPOSED && task.proposedDueAt != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventRepeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Suggested: ${RelayFormatters.formatDateTime(task.proposedDueAt)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (!task.proposedReason.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "\"${task.proposedReason}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (!isAssigneeView && onApproveReschedule != null && onDeclineReschedule != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RelayPrimaryButton(
                                    onClick = onApproveReschedule,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .testTag("approve_reschedule_${task.id}")
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Approve", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                                RelayOutlinedButton(
                                    onClick = onDeclineReschedule,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .testTag("decline_reschedule_${task.id}")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Keep", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Left-Team Disabled Notice + Explicit Delete Action
            if (isLeftTeam) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "You left ${task.groupName} — actions and reminders are disabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (onDelete != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    RelayOutlinedButton(
                        onClick = onDelete,
                        contentColor = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .testTag("delete_left_team_task_${task.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Task", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else if (isAssigneeView && (status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED)) {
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
                                .heightIn(min = 44.dp)
                                .testTag("action_complete_${task.id}")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Complete", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (task.allowRefusal && onRespond != null) {
                        RelayTonalButton(
                            onClick = onRespond,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("action_respond_${task.id}")
                        ) {
                            Icon(Icons.Outlined.EventRepeat, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Refuse / Time", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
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
                                    .heightIn(min = 44.dp)
                                    .testTag("nudge_now_${task.id}")
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (overdue) "Nudge Overdue" else "Send Nudge",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (showReassign) {
                            RelayPrimaryButton(
                                onClick = onReassign!!,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("reassign_${task.id}")
                            ) {
                                Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reassign", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (showNextCycle) {
                            RelayTonalButton(
                                onClick = onQueueNextCycle!!,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("next_cycle_${task.id}")
                            ) {
                                Icon(Icons.Outlined.Repeat, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Queue Next", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
fun ImportanceBadge(importance: TaskImportance) {
    val accent = importanceAccentColor(importance)
    val bg = if (importance == TaskImportance.URGENT) accent else accent.copy(alpha = 0.14f)
    val fg = if (importance == TaskImportance.URGENT) Color.White else accent
    SmallIconPill(
        icon = importanceIcon(importance),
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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = content,
                maxLines = 1
            )
        }
    }
}
