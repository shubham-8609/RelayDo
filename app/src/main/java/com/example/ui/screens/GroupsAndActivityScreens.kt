package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityEvent
import com.example.data.model.ActivityEventType
import com.example.data.model.GroupType
import com.example.data.model.RelayFormatters
import com.example.data.model.TaskGroup
import com.example.data.model.UiState
import com.example.ui.components.AdaptiveHeaderAction
import com.example.ui.components.ImportanceBadge
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.RelayCardDivider
import com.example.ui.components.RelayConfirmDialog
import com.example.ui.components.RelayEmptyStateScene
import com.example.ui.components.RelayGroupedRow
import com.example.ui.components.RelayIconBadge
import com.example.ui.components.RelayIllustrationType
import com.example.ui.components.RelayOutlinedButton
import com.example.ui.components.RelayPrimaryButton
import com.example.ui.components.RelaySectionEyebrow
import com.example.ui.components.RelaySkeletonListFeed
import com.example.ui.components.RelaySolidCard
import com.example.ui.components.RelayTonalButton
import com.example.ui.components.SwipeToDeleteContainer
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.RelayTypeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupsScreen(
    groupsState: UiState<List<TaskGroup>>,
    currentUserId: String,
    onCreateGroupClick: () -> Unit,
    onJoinLinkClick: () -> Unit,
    onAssignInGroup: (TaskGroup) -> Unit,
    onLeaveGroup: (TaskGroup) -> Unit,
    onDeleteGroup: (TaskGroup) -> Unit,
    onRevokeInviteLink: (TaskGroup) -> Unit,
    onRegenerateInviteLink: (TaskGroup) -> Unit,
    onCopyFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    var groupPendingDelete by remember { mutableStateOf<TaskGroup?>(null) }
    var groupPendingLeave by remember { mutableStateOf<TaskGroup?>(null) }

    AnimatedContent(
        targetState = when (groupsState) {
            is UiState.Loading -> 0
            is UiState.Error -> 1
            is UiState.Success -> 2
        },
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
        label = "groupsLoadFade"
    ) { phase ->
        when (phase) {
            0 -> RelaySkeletonListFeed(count = 4)
            1 -> ErrorStateBox((groupsState as? UiState.Error)?.message ?: "Failed to load teams")
            else -> {
            val groups = (groupsState as? UiState.Success)?.data.orEmpty()
            val adaptive = LocalAdaptiveLayout.current
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = adaptive.horizontalPadding, end = adaptive.horizontalPadding, top = 6.dp, bottom = 116.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Redesigned Solid Grouped Quick Actions Card (matching reference screenshot language)
                item(key = "teams_actions_card", contentType = "actions_card") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RelaySectionEyebrow("Quick Actions")
                        RelaySolidCard {
                            RelayGroupedRow(
                                icon = Icons.Outlined.GroupAdd,
                                title = "Create Duo or Squad",
                                subtitle = "Start a 2-person Duo or up to 20-member Squad",
                                iconTint = MaterialTheme.colorScheme.primary,
                                onClick = onCreateGroupClick,
                                modifier = Modifier.testTag("create_group_button")
                            )
                            RelayCardDivider()
                            RelayGroupedRow(
                                icon = Icons.Outlined.Link,
                                title = "Join via Invite Link",
                                subtitle = "Tap a shared https://relaydo.app/join link or enter a 6-char code",
                                iconTint = MaterialTheme.colorScheme.secondary,
                                onClick = onJoinLinkClick,
                                modifier = Modifier.testTag("join_group_button")
                            )
                        }
                    }
                }

                if (groups.isEmpty()) {
                    item(key = "groups_empty", contentType = "empty_scene") {
                        RelayEmptyStateScene(
                            type = RelayIllustrationType.TEAMS_EMPTY,
                            title = "No Teams Yet",
                            subtitle = "Create a Duo or Squad and share your invite link to start assigning tasks.",
                            actionLabel = "Create Duo or Squad",
                            onActionClick = onCreateGroupClick
                        )
                    }
                } else {
                    item(key = "teams_eyebrow", contentType = "eyebrow") {
                        RelaySectionEyebrow("Your Teams (${groups.size})")
                    }
                    items(groups, key = { it.id }, contentType = { "group_card" }) { group ->
                        val isDuo = group.groupType() == GroupType.DUO
                        val isOwner = group.ownerId == currentUserId
                        val hasTeammates = group.memberUids.count { it != currentUserId } >= 1
                        val canAssignHere = !group.inviteRevoked && hasTeammates

                        val accentTint = if (isDuo) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        }

                        RelaySolidCard(
                            borderColor = if (group.inviteRevoked) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .testTag("group_card_${group.id}")
                        ) {
                            // Card Header Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    RelayIconBadge(
                                        icon = if (isDuo) Icons.Outlined.PeopleOutline else Icons.Outlined.Groups,
                                        tint = accentTint,
                                        containerColor = accentTint.copy(alpha = 0.14f),
                                        size = 44.dp,
                                        iconSize = 22.dp
                                    )
                                    Column {
                                        Text(
                                            text = group.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "${group.groupType().label} • ${group.memberUids.size}/${group.maxMembersInt()}",
                                                style = RelayTypeTokens.TabularCaption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                            if (group.inviteRevoked) {
                                                Text(
                                                    text = "• Link Revoked",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.error,
                                                    maxLines = 1
                                                )
                                            } else if (!hasTeammates) {
                                                Text(
                                                    text = "• Waiting for teammate",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }

                                if (isOwner) {
                                    IconButton(
                                        onClick = { groupPendingDelete = group },
                                        modifier = Modifier.testTag("delete_group_${group.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete team",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = { groupPendingLeave = group },
                                        modifier = Modifier.testTag("leave_group_${group.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                            contentDescription = "Leave team",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            RelayCardDivider()

                            // Members Section
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    group.memberUids.forEach { memberUid ->
                                        val memberName = group.memberDisplayName(memberUid)
                                        val isYou = memberUid == currentUserId
                                        val joinedDateStr = RelayFormatters.formatShortDate(group.memberJoinedTimestamp(memberUid))
                                        Surface(
                                            color = if (isYou) MaterialTheme.colorScheme.surfaceContainerHigh
                                            else MaterialTheme.colorScheme.surfaceContainer,
                                            shape = CircleShape
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 5.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isYou) accentTint else MaterialTheme.colorScheme.primary),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = RelayFormatters.initials(memberName),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                }
                                                Text(
                                                    text = buildString {
                                                        append(if (isYou) "$memberName (You)" else memberName)
                                                        if (joinedDateStr.isNotBlank()) {
                                                            append(" • ")
                                                            append(joinedDateStr)
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }

                                if (group.totalTasksAssigned > 0L || !group.lastActivitySummary.isNullOrBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            if (group.totalTasksAssigned > 0L) {
                                                Text(
                                                    text = "${group.totalTasksAssigned} assigned • ${group.totalTasksCompleted} done" +
                                                        if (group.totalTasksRefused > 0L) " • ${group.totalTasksRefused} refused" else "",
                                                    style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (!group.lastActivitySummary.isNullOrBlank()) {
                                                val rel = RelayFormatters.formatRelativePast(group.lastActivityAt)
                                                Text(
                                                    text = if (rel.isNotBlank()) "${group.lastActivitySummary} • $rel"
                                                    else group.lastActivitySummary,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                if (!hasTeammates && !group.inviteRevoked) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PersonAddAlt1,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Share the invite link below — tasks unlock once a teammate joins.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            RelayCardDivider()

                            // Invite Link Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    RelayIconBadge(
                                        icon = if (group.inviteRevoked) Icons.Outlined.LinkOff else Icons.Outlined.Link,
                                        tint = if (group.inviteRevoked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        size = 34.dp,
                                        iconSize = 17.dp,
                                        circle = true
                                    )
                                    Column {
                                        Text(
                                            text = if (group.inviteRevoked) "INVITE LINK REVOKED" else "INVITE LINK",
                                            style = RelayTypeTokens.SectionEyebrow,
                                            color = if (group.inviteRevoked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (group.inviteRevoked) {
                                                "Revoked — create a new link or delete this team"
                                            } else {
                                                group.inviteLink()
                                            },
                                            style = if (group.inviteRevoked) {
                                                MaterialTheme.typography.bodySmall
                                            } else {
                                                RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.Bold)
                                            },
                                            color = if (group.inviteRevoked) MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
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
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = "Copy invite link",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }

                            RelayCardDivider()

                            // Bottom Action Dock — STRICTLY hides Assign Task when link is revoked or team is solo!
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (group.inviteRevoked) {
                                    // Revoked state: NO Assign Task button; offer Create New Link & Delete Team!
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (isOwner) {
                                            RelayTonalButton(
                                                onClick = { onRegenerateInviteLink(group) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 44.dp)
                                                    .testTag("regenerate_invite_${group.id}")
                                            ) {
                                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("New Link", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                            }
                                            RelayOutlinedButton(
                                                onClick = { groupPendingDelete = group },
                                                contentColor = MaterialTheme.colorScheme.error,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 44.dp)
                                                    .testTag("delete_revoked_group_${group.id}")
                                            ) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Delete Team", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                } else {
                                    if (isOwner) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            RelayOutlinedButton(
                                                onClick = { onRevokeInviteLink(group) },
                                                contentColor = MaterialTheme.colorScheme.error,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 42.dp)
                                                    .testTag("revoke_invite_${group.id}")
                                            ) {
                                                Icon(Icons.Outlined.LinkOff, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("Revoke", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                            }
                                            RelayTonalButton(
                                                onClick = { onRegenerateInviteLink(group) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 42.dp)
                                                    .testTag("regenerate_invite_${group.id}")
                                            ) {
                                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("Rotate", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        RelayOutlinedButton(
                                            onClick = { shareGroupInvite(context, group) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 46.dp)
                                                .testTag("share_invite_${group.id}")
                                        ) {
                                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Share Link", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (canAssignHere) {
                                            RelayPrimaryButton(
                                                onClick = { onAssignInGroup(group) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 46.dp)
                                                    .testTag("assign_in_group_${group.id}")
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Assign Task", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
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
        }
    }

    groupPendingDelete?.let { target ->
        RelayConfirmDialog(
            icon = Icons.Outlined.DeleteOutline,
            title = "Delete \"${target.name}\"?",
            body = "This removes the team card and disables its invite code. Existing task history will remain viewable.",
            confirmLabel = "Delete Team",
            dismissLabel = "Cancel",
            isDestructive = true,
            onConfirm = {
                groupPendingDelete = null
                onDeleteGroup(target)
            },
            onDismiss = {
                groupPendingDelete = null
            }
        )
    }

    groupPendingLeave?.let { target ->
        RelayConfirmDialog(
            icon = Icons.AutoMirrored.Rounded.ExitToApp,
            title = "Exit \"${target.name}\"?",
            body = "You will leave this ${target.groupType().label} and stop receiving its tasks and alerts. You will need a valid invite link to rejoin.",
            confirmLabel = "Leave Team",
            dismissLabel = "Stay",
            isDestructive = true,
            onConfirm = {
                groupPendingLeave = null
                onLeaveGroup(target)
            },
            onDismiss = {
                groupPendingLeave = null
            }
        )
    }
}

private fun shareGroupInvite(context: Context, group: TaskGroup) {
    val shareBody = "Join my RelayDo ${group.groupType().label} \"${group.name}\":\n\n" +
        "${group.inviteLink()}\n\n" +
        "Invite code: ${group.inviteCode}"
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
    AnimatedContent(
        targetState = when (activityState) {
            is UiState.Loading -> 0
            is UiState.Error -> 1
            is UiState.Success -> 2
        },
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
        label = "activityLoadFade"
    ) { phase ->
        when (phase) {
            0 -> RelaySkeletonListFeed(count = 5)
            1 -> ErrorStateBox((activityState as? UiState.Error)?.message ?: "Failed to load alerts")
            else -> {
            val events = (activityState as? UiState.Success)?.data.orEmpty()
            val unreadCount = events.count { !it.read }
            val adaptive = LocalAdaptiveLayout.current

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = adaptive.horizontalPadding, end = adaptive.horizontalPadding, top = 6.dp, bottom = 114.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "activity_header", contentType = "activity_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (unreadCount > 0) "$unreadCount UNREAD UPDATES" else "ALL CAUGHT UP",
                                style = RelayTypeTokens.SectionEyebrow,
                                color = if (unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (events.isNotEmpty()) {
                                Text(
                                    text = "Swipe left or tap delete to remove alerts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (unreadCount > 0) {
                                AdaptiveHeaderAction(
                                    icon = Icons.Outlined.DoneAll,
                                    label = "Read all",
                                    tooltipText = "Mark all alerts as read",
                                    onClick = { onMarkAllRead(events) },
                                    modifier = Modifier.testTag("mark_all_read_button")
                                )
                            }
                            if (events.isNotEmpty()) {
                                AdaptiveHeaderAction(
                                    icon = Icons.Outlined.DeleteSweep,
                                    label = "Clear",
                                    tooltipText = "Clear all alerts",
                                    isDestructive = true,
                                    onClick = { onClearAll(events) },
                                    modifier = Modifier.testTag("clear_all_activity_button")
                                )
                            }
                        }
                    }
                }

                if (events.isEmpty()) {
                    item(key = "activity_empty", contentType = "empty_scene") {
                        RelayEmptyStateScene(
                            type = RelayIllustrationType.ACTIVITY_EMPTY,
                            title = "No Alerts Yet",
                            subtitle = "Task assignments, completion timestamps, refusals, and overdue nudges stream here in real time."
                        )
                    }
                } else {
                    items(events, key = { it.id }, contentType = { "activity_card" }) { event ->
                        val type = event.typeEnum()
                        val icon = when (type) {
                            ActivityEventType.TASK_ASSIGNED,
                            ActivityEventType.TASK_REASSIGNED -> Icons.Outlined.AssignmentTurnedIn
                            ActivityEventType.TASK_COMPLETED -> Icons.Outlined.CheckCircle
                            ActivityEventType.TASK_REFUSED -> Icons.Outlined.DoNotDisturbOn
                            ActivityEventType.RESCHEDULE_PROPOSED,
                            ActivityEventType.RESCHEDULE_APPROVED,
                            ActivityEventType.RESCHEDULE_DECLINED -> Icons.Outlined.EventRepeat
                            ActivityEventType.MANUAL_NUDGE -> Icons.Outlined.NotificationsActive
                            ActivityEventType.TASK_DELETED -> Icons.Outlined.DeleteOutline
                            ActivityEventType.GROUP_JOINED -> Icons.Outlined.GroupAdd
                            ActivityEventType.MEMBER_LEFT -> Icons.AutoMirrored.Rounded.ExitToApp
                        }
                        val iconTint = when (type) {
                            ActivityEventType.TASK_COMPLETED,
                            ActivityEventType.GROUP_JOINED -> MaterialTheme.colorScheme.secondary
                            ActivityEventType.TASK_REFUSED,
                            ActivityEventType.MANUAL_NUDGE,
                            ActivityEventType.TASK_DELETED -> MaterialTheme.colorScheme.error
                            ActivityEventType.RESCHEDULE_PROPOSED,
                            ActivityEventType.MEMBER_LEFT -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.primary
                        }

                        SwipeToDeleteContainer(
                            enabled = true,
                            onDelete = { onDeleteEvent(event) }
                        ) {
                            RelaySolidCard(
                                containerColor = if (!event.read) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                borderColor = if (!event.read) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                                onClick = { onEventClick(event) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("activity_item_${event.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, top = 13.dp, bottom = 13.dp, end = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    RelayIconBadge(
                                        icon = icon,
                                        tint = iconTint,
                                        containerColor = iconTint.copy(alpha = 0.14f),
                                        size = 40.dp,
                                        iconSize = 20.dp,
                                        circle = true
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = type.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = iconTint,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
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
                                                style = RelayTypeTokens.TabularCaption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false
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
                                            if (!type.isGroupScoped()) {
                                                ImportanceBadge(event.importanceEnum())
                                            }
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
                                            imageVector = Icons.Outlined.DeleteOutline,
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
}
