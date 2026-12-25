package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.domain.model.RelayFormatters
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskCadence
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskImportance
import com.example.domain.model.TaskStatus
import com.example.domain.policy.TaskAccessPolicy
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.RelayTypeTokens
import com.example.ui.theme.relaySuccessColor
import com.example.ui.theme.relayWarningColor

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
    TaskImportance.URGENT -> MaterialTheme.colorScheme.error
    TaskImportance.HIGH -> relayWarningColor()
    TaskImportance.MEDIUM -> MaterialTheme.colorScheme.primary
    TaskImportance.LOW -> relaySuccessColor()
}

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
    val scope = rememberCoroutineScope()
    val latestOnDelete by rememberUpdatedState(onDelete)
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val offsetX = remember { Animatable(0f) }
    var cardWidthPx by remember { mutableFloatStateOf(1f) }
    val bgAlpha = (abs(offsetX.value) / (cardWidthPx * 0.25f).coerceAtLeast(1f)).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { cardWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startX = down.position.x
                    val startY = down.position.y
                    var captured = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break

                        if (!change.pressed) {
                            if (captured) {
                                val current = offsetX.value
                                scope.launch {
                                    if (abs(current) >= cardWidthPx * 0.36f) {
                                        // Snap card back smoothly so it is never stuck invisible if deletion cancels/fails
                                        offsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
                                        )
                                        latestOnDelete()
                                    } else {
                                        offsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f)
                                        )
                                    }
                                }
                            }
                            break
                        }

                        val dx = change.position.x - startX
                        val dy = change.position.y - startY

                        if (!captured) {
                            if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                                // Yield vertical scroll to LazyColumn cleanly
                                break
                            }
                            if (dx > touchSlop && abs(dx) > abs(dy)) {
                                // Yield StartToEnd drag to HorizontalPager cleanly
                                break
                            }
                            if (dx < -touchSlop && abs(dx) > abs(dy)) {
                                captured = true
                            }
                        }

                        if (captured) {
                            change.consume()
                            val clamped = dx.coerceIn(-cardWidthPx, 0f)
                            scope.launch { offsetX.snapTo(clamped) }
                        }
                    }
                }
            }
    ) {
        if (offsetX.value < -1f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(appearance.cardCornerRadius))
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = bgAlpha))
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.graphicsLayer { alpha = bgAlpha }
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
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
        ) {
            content()
        }
    }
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
    onEdit: (() -> Unit)? = null,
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
    val cardPadding = if (appearance.compactTaskCards) 11.dp else 13.dp
    val sectionGap = if (appearance.compactTaskCards) 5.dp else 7.dp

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
                                .size(48.dp)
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

            // Title + Check Circle + Opposite Due/Status Time Badge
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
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
                        Spacer(modifier = Modifier.height(1.dp))
                        ExpandableDescriptionText(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            collapsedMaxLines = 2
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (isAssigneeView) {
                            "From ${RelayFormatters.compactPersonName(task.assignerName)}"
                        } else {
                            "To ${RelayFormatters.compactPersonName(task.assigneeName)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(color = dueContainer, shape = RoundedCornerShape(10.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (overdue) Icons.Outlined.Alarm else if (completed) Icons.Outlined.CheckCircle else Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = dueContent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = task.singleTimeBadge(nowMillis),
                            style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.SemiBold),
                            color = dueContent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Optional Delivery Rule Chips only shown when custom rules are enabled
            val hasRuleChips = !completed && (
                (task.persistentOverdueEnabled && status != TaskStatus.REFUSED) ||
                    !task.allowRefusal ||
                    !task.notifyImmediately
                )
            if (hasRuleChips) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (task.persistentOverdueEnabled && status != TaskStatus.REFUSED) {
                        SmallIconPill(
                            icon = Icons.Outlined.NotificationsActive,
                            text = "Every ${task.intervalMinutesInt()}m",
                            container = if (overdue) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = if (overdue) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.tertiary
                        )
                    }

                    if (!task.allowRefusal) {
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
            }

            // Compact Single-Line Completion Banner (exact date & time live in Task Details)
            if (completed) {
                Spacer(modifier = Modifier.height(7.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${RelayFormatters.compactPersonName(task.assigneeName)} • ${RelayFormatters.formatCompactCompletionTiming(task.completedAt, task.dueAt)}",
                            style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                Spacer(modifier = Modifier.height(9.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onComplete != null) {
                        RelayPrimaryButton(
                            onClick = onComplete,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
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
                                .heightIn(min = 42.dp)
                                .testTag("action_respond_${task.id}")
                        ) {
                            Icon(Icons.Outlined.EventRepeat, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Refuse / Time", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else if (!isAssigneeView) {
                val nudgeAction = onNudgeNow
                val reassignAction = onReassign
                val nextCycleAction = onQueueNextCycle
                val editAction = onEdit

                val showNudge = !task.deleted && !isLeftTeam &&
                    (status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED) &&
                    nudgeAction != null
                val showReassign = !task.deleted && !isLeftTeam && status == TaskStatus.REFUSED && reassignAction != null
                val showNextCycle = !task.deleted && !isLeftTeam && completed && cadence != TaskCadence.ONCE && nextCycleAction != null
                val showEdit = !task.deleted && !isLeftTeam &&
                    (status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED) &&
                    editAction != null

                if (showNudge || showReassign || showNextCycle || showEdit) {
                    Spacer(modifier = Modifier.height(9.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showNudge) {
                            val nudgeCooldownSecs = rememberNudgeCooldownSeconds(task)
                            val canTapNudge = nudgeCooldownSecs == 0
                            RelayTonalButton(
                                onClick = nudgeAction,
                                enabled = canTapNudge,
                                colors = if (overdue && canTapNudge) {
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                } else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .testTag("nudge_now_${task.id}")
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    when {
                                        !canTapNudge -> "Nudge (${nudgeCooldownSecs}s)"
                                        overdue -> "Nudge Overdue"
                                        else -> "Send Nudge"
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (showEdit) {
                            RelayOutlinedButton(
                                onClick = editAction,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .testTag("edit_task_${task.id}")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Edit", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (showReassign) {
                            RelayPrimaryButton(
                                onClick = reassignAction,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .testTag("reassign_${task.id}")
                            ) {
                                Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Reassign", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (showNextCycle) {
                            RelayTonalButton(
                                onClick = nextCycleAction,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .testTag("next_cycle_${task.id}")
                            ) {
                                Icon(Icons.Outlined.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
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
fun ImportanceBadge(
    importance: TaskImportance,
    onClick: (() -> Unit)? = null
) {
    val accent = importanceAccentColor(importance)
    val bg = if (importance == TaskImportance.URGENT) accent else accent.copy(alpha = 0.14f)
    val fg = if (importance == TaskImportance.URGENT) Color.White else accent
    SmallIconPill(
        icon = importanceIcon(importance),
        text = importance.label,
        container = bg,
        content = fg,
        onClick = onClick
    )
}

@Composable
fun SmallIconPill(
    icon: ImageVector,
    text: String,
    container: Color,
    content: Color,
    onClick: (() -> Unit)? = null
) {
    val appearance = LocalAppAppearance.current
    Surface(
        color = container,
        shape = appearance.chipShape,
        modifier = Modifier
            .clip(appearance.chipShape)
            .let { mod -> if (onClick != null) mod.clickable(onClick = onClick) else mod }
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

/**
 * Counts down remaining 1-minute cooldown seconds after the assigner's last manual nudge.
 * Runs a lightweight 1s coroutine strictly while cooling down and stays idle otherwise.
 */
@Composable
internal fun rememberNudgeCooldownSeconds(task: SharedTask): Int {
    val lastNudgeMillis = task.lastNudgeAt?.toDate()?.time ?: 0L
    var remainingSecs by remember(task.id, lastNudgeMillis) {
        val remMs = TaskAccessPolicy.remainingNudgeCooldownMs(task, System.currentTimeMillis())
        mutableIntStateOf(((remMs + 999L) / 1000L).toInt())
    }
    LaunchedEffect(task.id, lastNudgeMillis) {
        if (lastNudgeMillis <= 0L) {
            remainingSecs = 0
            return@LaunchedEffect
        }
        while (true) {
            val remMs = TaskAccessPolicy.remainingNudgeCooldownMs(task, System.currentTimeMillis())
            val secs = ((remMs + 999L) / 1000L).toInt()
            remainingSecs = secs
            if (secs <= 0) break
            delay(1_000L)
        }
    }
    return remainingSecs
}
