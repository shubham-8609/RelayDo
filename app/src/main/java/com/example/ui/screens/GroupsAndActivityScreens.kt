package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoNotDisturbAlt
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityEvent
import com.example.data.model.ActivityEventType
import com.example.data.model.GroupType
import com.example.data.model.RelayFormatters
import com.example.data.model.TaskGroup
import com.example.data.model.UiState
import com.example.ui.components.ImportanceBadge
import com.example.ui.components.RelayOutlinedButton
import com.example.ui.components.RelayPrimaryButton
import com.example.ui.components.RelayTonalButton
import com.example.ui.components.SwipeToDeleteContainer
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupsScreen(
    groupsState: UiState<List<TaskGroup>>,
    currentUserId: String,
    onCreateGroupClick: () -> Unit,
    onJoinLinkClick: () -> Unit,
    onAssignInGroup: (TaskGroup) -> Unit,
    onLeaveGroup: (TaskGroup) -> Unit,
    onRevokeInviteLink: (TaskGroup) -> Unit,
    onRegenerateInviteLink: (TaskGroup) -> Unit,
    onCopyFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    val cardShape = RoundedCornerShape(appearance.cardCornerRadius)

    when (groupsState) {
        is UiState.Loading -> LoadingStateBox("Loading your Duos & Squads...")
        is UiState.Error -> ErrorStateBox(groupsState.message)
        is UiState.Success -> {
            val groups = groupsState.data
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "groups_action_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RelayPrimaryButton(
                            onClick = onCreateGroupClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("create_group_button")
                        ) {
                            Icon(Icons.Rounded.GroupAdd, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("New Duo / Squad")
                        }
                        RelayTonalButton(
                            onClick = onJoinLinkClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("join_group_button")
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Join with Link")
                        }
                    }
                }

                if (groups.isEmpty()) {
                    item(key = "groups_empty") {
                        ExpressiveEmptyCard(
                            title = "Build your Duo or Squad",
                            subtitle = "Create a 2-person Duo or a Squad of up to 20 teammates. Share the generated link so friends can join immediately.",
                            buttonLabel = "Create Your First Group",
                            onButtonClick = onCreateGroupClick
                        )
                    }
                } else {
                    items(groups, key = { it.id }) { group ->
                        val isDuo = group.groupType() == GroupType.DUO
                        val isOwner = group.ownerId == currentUserId
                        val accentBg = when ((group.accentIndex % 3L).toInt()) {
                            0 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            1 -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = cardShape,
                            border = if (appearance.isMiui) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                            tonalElevation = if (appearance.isMiui) 0.dp else 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("group_card_${group.id}")
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(if (appearance.isMiui) 14.dp else 18.dp))
                                                .background(accentBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isDuo) Icons.Rounded.People else Icons.Rounded.Groups,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = group.name,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${group.groupType().label} • ${group.memberUids.size}/${group.maxMembersInt()} members",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    if (!isOwner) {
                                        IconButton(onClick = { onLeaveGroup(group) }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                                contentDescription = "Leave group",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Members chips
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    group.memberUids.forEach { memberUid ->
                                        val memberName = group.memberDisplayName(memberUid)
                                        val isYou = memberUid == currentUserId
                                        Surface(
                                            color = if (isYou) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surface,
                                            shape = appearance.chipShape
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = RelayFormatters.initials(memberName),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                }
                                                Text(
                                                    text = if (isYou) "$memberName (You)" else memberName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // Invite Link Box (Active vs Revoked state)
                                Surface(
                                    color = if (group.inviteRevoked) {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    shape = RoundedCornerShape(if (appearance.isMiui) 14.dp else 18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (group.inviteRevoked) "INVITE LINK REVOKED" else "INVITE LINK & CODE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (group.inviteRevoked) MaterialTheme.colorScheme.error
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = if (group.inviteRevoked) {
                                                    "Disabled — no one can join with old link"
                                                } else {
                                                    group.inviteLink()
                                                },
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = if (group.inviteRevoked) MaterialTheme.typography.bodyMedium.fontFamily else MonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = if (group.inviteRevoked) MaterialTheme.colorScheme.onErrorContainer
                                                else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (!group.inviteRevoked) {
                                            IconButton(
                                                onClick = {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    clipboard.setPrimaryClip(
                                                        ClipData.newPlainText("RelayDo Invite Link", group.inviteLink())
                                                    )
                                                    onCopyFeedback("Copied ${group.inviteLink()}")
                                                },
                                                modifier = Modifier.testTag("copy_invite_${group.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentCopy,
                                                    contentDescription = "Copy invite link",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }

                                // Owner Invite Link Controls: Revoke or Generate Fresh Link
                                if (isOwner) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (!group.inviteRevoked) {
                                            RelayOutlinedButton(
                                                onClick = { onRevokeInviteLink(group) },
                                                contentColor = MaterialTheme.colorScheme.error,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("revoke_invite_${group.id}")
                                            ) {
                                                Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Revoke Link")
                                            }
                                        }
                                        RelayTonalButton(
                                            onClick = { onRegenerateInviteLink(group) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("regenerate_invite_${group.id}")
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (group.inviteRevoked) "Create New Link" else "Rotate Link")
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RelayOutlinedButton(
                                        onClick = { shareGroupInvite(context, group) },
                                        enabled = !group.inviteRevoked,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("share_invite_${group.id}")
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Share Link")
                                    }
                                    RelayPrimaryButton(
                                        onClick = { onAssignInGroup(group) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("assign_in_group_${group.id}")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Assign Task")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun shareGroupInvite(context: Context, group: TaskGroup) {
    val shareBody = "Join my RelayDo ${group.groupType().label} \"${group.name}\"!\n" +
        "Tap link: ${group.inviteLink()}\n" +
        "Or enter code: ${group.inviteCode}"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_SUBJECT, "Join ${group.name} on RelayDo")
        putExtra(Intent.EXTRA_TEXT, shareBody)
        type = "text/plain"
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share RelayDo Invite Link"))
}

@Composable
fun ActivityScreen(
    activityState: UiState<List<ActivityEvent>>,
    onMarkAllRead: (List<ActivityEvent>) -> Unit,
    onDeleteEvent: (ActivityEvent) -> Unit,
    onClearAll: (List<ActivityEvent>) -> Unit,
    onEventClick: (ActivityEvent) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val cardShape = RoundedCornerShape(appearance.cardCornerRadius)

    when (activityState) {
        is UiState.Loading -> LoadingStateBox("Loading live alerts...")
        is UiState.Error -> ErrorStateBox(activityState.message)
        is UiState.Success -> {
            val events = activityState.data
            val unreadCount = events.count { !it.read }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "activity_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (unreadCount > 0) "$unreadCount unread updates" else "All caught up",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (events.isNotEmpty()) {
                                Text(
                                    text = "Swipe left or tap trash to delete alerts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (unreadCount > 0) {
                                TextButton(
                                    onClick = { onMarkAllRead(events) },
                                    modifier = Modifier.testTag("mark_all_read_button")
                                ) {
                                    Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Read all")
                                }
                            }
                            if (events.isNotEmpty()) {
                                TextButton(
                                    onClick = { onClearAll(events) },
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier.testTag("clear_all_activity_button")
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Clear")
                                }
                            }
                        }
                    }
                }

                if (events.isEmpty()) {
                    item(key = "activity_empty") {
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
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No alerts yet",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Task assignments, completion timestamps, refusals, reschedule proposals, and overdue nudges stream here in real time.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(events, key = { it.id }) { event ->
                        val type = event.typeEnum()
                        val icon = when (type) {
                            ActivityEventType.TASK_ASSIGNED -> Icons.Rounded.AssignmentTurnedIn
                            ActivityEventType.TASK_COMPLETED -> Icons.Rounded.CheckCircle
                            ActivityEventType.TASK_REFUSED -> Icons.Rounded.DoNotDisturbAlt
                            ActivityEventType.RESCHEDULE_PROPOSED,
                            ActivityEventType.RESCHEDULE_APPROVED,
                            ActivityEventType.RESCHEDULE_DECLINED -> Icons.Rounded.EventRepeat
                            ActivityEventType.MANUAL_NUDGE -> Icons.Rounded.NotificationsActive
                        }
                        val iconBg = when (type) {
                            ActivityEventType.TASK_COMPLETED -> MaterialTheme.colorScheme.secondaryContainer
                            ActivityEventType.TASK_REFUSED,
                            ActivityEventType.MANUAL_NUDGE -> MaterialTheme.colorScheme.errorContainer
                            ActivityEventType.RESCHEDULE_PROPOSED -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.primaryContainer
                        }

                        SwipeToDeleteContainer(
                            enabled = true,
                            onDelete = { onDeleteEvent(event) }
                        ) {
                            Surface(
                                color = if (!event.read) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (appearance.isMiui) 0.18f else 0.28f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                shape = cardShape,
                                border = if (appearance.isMiui) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .clickable { onEventClick(event) }
                                    .testTag("activity_item_${event.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(if (appearance.isMiui) 12.dp else 16.dp))
                                            .background(iconBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = type.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (!event.read) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = RelayFormatters.formatDateTime(event.createdAt),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = event.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ImportanceBadge(event.importanceEnum())
                                            Text(
                                                text = event.groupName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteEvent(event) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("delete_activity_${event.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete notification",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
