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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.ActivityEvent
import com.example.domain.model.ActivityEventType
import com.example.domain.model.GroupType
import com.example.domain.model.RelayFormatters
import com.example.domain.model.TaskGroup
import com.example.domain.model.UiState
import com.example.ui.components.AdaptiveHeaderAction
import com.example.ui.components.ImportanceBadge
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.RelayCardDivider
import com.example.ui.components.RelayCheckbox
import com.example.ui.components.RelayChip
import com.example.ui.components.RelayConfirmDialog
import com.example.ui.components.RelayEmptyStateScene
import com.example.ui.components.RelayGroupedRow
import com.example.ui.components.RelayIconBadge
import com.example.ui.components.RelayIconButton
import com.example.ui.components.RelayIllustrationType
import com.example.ui.components.RelayOutlinedButton
import com.example.ui.components.RelayPrimaryButton
import com.example.ui.components.RelaySectionEyebrow
import com.example.ui.components.RelaySkeletonListFeed
import com.example.ui.components.RelaySolidCard
import com.example.ui.components.RelayTonalButton
import com.example.ui.components.SwipeToDeleteContainer
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.ProvideRelayScaledDensity
import com.example.ui.theme.RelayTypeTokens
import com.example.ui.theme.relaySuccessColor
import com.example.ui.theme.relayWarningColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupsScreen(
    groupsState: UiState<List<TaskGroup>>,
    currentUserId: String,
    nestedScrollModifier: Modifier = Modifier,
    topContentPadding: Dp = 0.dp,
    onRetry: (() -> Unit)? = null,
    onCreateGroupClick: () -> Unit,
    onJoinLinkClick: () -> Unit,
    onAssignInGroup: (TaskGroup) -> Unit,
    onLeaveGroup: (TaskGroup, Boolean) -> Unit,
    onRemoveMember: (TaskGroup, String) -> Unit = { _, _ -> },
    onDeleteGroup: (TaskGroup, Boolean) -> Unit,
    onRevokeInviteLink: (TaskGroup) -> Unit,
    onRegenerateInviteLink: (TaskGroup) -> Unit,
    onShowQrCode: (TaskGroup) -> Unit = {},
    onCopyFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var groupPendingDelete by remember { mutableStateOf<TaskGroup?>(null) }
    var groupPendingLeave by remember { mutableStateOf<TaskGroup?>(null) }
    var groupPendingRevoke by remember { mutableStateOf<TaskGroup?>(null) }
    var actionSheetGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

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
            0 -> Box(modifier = Modifier.padding(top = topContentPadding)) {
                RelaySkeletonListFeed(count = 4)
            }
            1 -> Box(modifier = Modifier.padding(top = topContentPadding)) {
                ErrorStateBox(
                    message = (groupsState as? UiState.Error)?.message ?: "Failed to load teams",
                    onRetry = onRetry
                )
            }
            else -> {
            val allGroups = (groupsState as? UiState.Success)?.data.orEmpty()
            val filteredGroups = remember(allGroups, searchQuery) {
                val needle = searchQuery.trim().lowercase()
                if (needle.isEmpty()) allGroups
                else allGroups.filter { group ->
                    group.name.lowercase().contains(needle) ||
                        group.inviteCode.lowercase().contains(needle) ||
                        group.memberNames.values.any { it.lowercase().contains(needle) }
                }
            }
            val adaptive = LocalAdaptiveLayout.current
            val rows = remember(filteredGroups, adaptive.gridColumns) {
                if (adaptive.gridColumns > 1) {
                    filteredGroups.chunked(adaptive.gridColumns)
                } else {
                    filteredGroups.map { listOf(it) }
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(nestedScrollModifier),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = topContentPadding + 6.dp,
                    bottom = 116.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Redesigned Solid Grouped Quick Actions Card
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
                                title = "Join via Code or QR",
                                subtitle = "Enter a 6-character team code or scan a teammate's QR badge",
                                iconTint = MaterialTheme.colorScheme.secondary,
                                onClick = onJoinLinkClick,
                                modifier = Modifier.testTag("join_group_button")
                            )
                        }
                    }
                }

                if (allGroups.isNotEmpty()) {
                    item(key = "teams_search", contentType = "search_bar") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search teams, members, invite code…") },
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
                                .testTag("teams_search_input")
                        )
                    }
                }

                if (filteredGroups.isEmpty()) {
                    item(key = "groups_empty", contentType = "empty_scene") {
                        val isFiltered = searchQuery.isNotBlank() && allGroups.isNotEmpty()
                        RelayEmptyStateScene(
                            type = RelayIllustrationType.TEAMS_EMPTY,
                            title = if (isFiltered) "No Matching Teams" else "No Teams Yet",
                            subtitle = if (isFiltered) {
                                "Try another team name, teammate name, or invite code."
                            } else {
                                "Create a Duo or Squad and share your team code or QR to start assigning tasks."
                            },
                            actionLabel = if (isFiltered) "Clear Search" else "Create Duo or Squad",
                            actionIcon = if (isFiltered) Icons.Rounded.RestartAlt else Icons.Rounded.Add,
                            onActionClick = if (isFiltered) {
                                { searchQuery = "" }
                            } else onCreateGroupClick
                        )
                    }
                } else {
                    item(key = "teams_eyebrow", contentType = "eyebrow") {
                        RelaySectionEyebrow("Your Teams (${filteredGroups.size})")
                    }
                    items(
                        items = rows,
                        key = { row -> row.joinToString("_") { it.id } },
                        contentType = { "group_card_row" }
                    ) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            row.forEach { group ->
                                TeamCardItem(
                                    group = group,
                                    currentUserId = currentUserId,
                                    context = context,
                                    onOpenMore = { actionSheetGroupId = group.id },
                                    onCopyFeedback = onCopyFeedback,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (adaptive.gridColumns > 1) {
                                repeat(adaptive.gridColumns - row.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }

    groupPendingRevoke?.let { target ->
        RelayConfirmDialog(
            icon = Icons.Outlined.LinkOff,
            title = "Revoke invite code?",
            body = "Anyone with code ${target.inviteCode} won't be able to join \"${target.name}\" until you generate a new invite code.",
            confirmLabel = "Revoke Code",
            dismissLabel = "Keep Active",
            isDestructive = true,
            onConfirm = {
                groupPendingRevoke = null
                onRevokeInviteLink(target)
            },
            onDismiss = {
                groupPendingRevoke = null
            }
        )
    }

    groupPendingDelete?.let { target ->
        var deleteMyTasks by remember(target.id) { mutableStateOf(false) }
        RelayConfirmDialog(
            icon = Icons.Outlined.DeleteOutline,
            title = "Delete \"${target.name}\"?",
            body = "This removes the team card and disables its invite code. Existing task history stays viewable unless you choose to remove your tasks.",
            confirmLabel = "Delete Team",
            dismissLabel = "Cancel",
            isDestructive = true,
            onConfirm = {
                groupPendingDelete = null
                onDeleteGroup(target, deleteMyTasks)
            },
            onDismiss = {
                groupPendingDelete = null
            },
            extraContent = {
                TeamTaskCleanupCheckboxRow(
                    checked = deleteMyTasks,
                    onCheckedChange = { deleteMyTasks = it }
                )
            }
        )
    }

    groupPendingLeave?.let { target ->
        var deleteMyTasks by remember(target.id) { mutableStateOf(false) }
        RelayConfirmDialog(
            icon = Icons.AutoMirrored.Rounded.ExitToApp,
            title = "Exit \"${target.name}\"?",
            body = "You will leave this ${target.groupType().label} and stop receiving its tasks and alerts. You will need a valid invite code or QR badge to rejoin.",
            confirmLabel = "Leave Team",
            dismissLabel = "Stay",
            isDestructive = true,
            onConfirm = {
                groupPendingLeave = null
                onLeaveGroup(target, deleteMyTasks)
            },
            onDismiss = {
                groupPendingLeave = null
            },
            extraContent = {
                TeamTaskCleanupCheckboxRow(
                    checked = deleteMyTasks,
                    onCheckedChange = { deleteMyTasks = it }
                )
            }
        )
    }

    val activeActionGroup = (groupsState as? UiState.Success)?.data
        ?.firstOrNull { it.id == actionSheetGroupId }
    if (activeActionGroup != null) {
        TeamActionsBottomSheet(
            group = activeActionGroup,
            currentUserId = currentUserId,
            context = context,
            onDismiss = { actionSheetGroupId = null },
            onShowQrCode = {
                actionSheetGroupId = null
                onShowQrCode(activeActionGroup)
            },
            onAssignInGroup = {
                actionSheetGroupId = null
                onAssignInGroup(activeActionGroup)
            },
            onRequestRevoke = {
                actionSheetGroupId = null
                groupPendingRevoke = activeActionGroup
            },
            onRegenerateInviteLink = {
                onRegenerateInviteLink(activeActionGroup)
            },
            onRequestDelete = {
                actionSheetGroupId = null
                groupPendingDelete = activeActionGroup
            },
            onRequestLeave = {
                actionSheetGroupId = null
                groupPendingLeave = activeActionGroup
            },
            onRemoveMember = { memberUid ->
                onRemoveMember(activeActionGroup, memberUid)
            },
            onCopyFeedback = onCopyFeedback
        )
    }
}

@Composable
private fun TeamTaskCleanupCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RelayCheckbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Text(
            text = "Also delete my tasks in this team",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamCardItem(
    group: TaskGroup,
    currentUserId: String,
    context: Context,
    onOpenMore: () -> Unit,
    onCopyFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDuo = group.groupType() == GroupType.DUO
    val hasTeammates = group.memberUids.count { it != currentUserId } >= 1
    val accentTint = if (isDuo) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val memberNamesSummary = remember(group.memberUids, group.memberNames, currentUserId) {
        val sorted = group.memberUids.map { uid ->
            if (uid == currentUserId) "You" else group.memberDisplayName(uid)
        }
        when {
            sorted.isEmpty() -> "No members"
            sorted.size <= 3 -> sorted.joinToString(", ")
            else -> "${sorted.take(2).joinToString(", ")} +${sorted.size - 2}"
        }
    }

    val borderColor = if (group.inviteRevoked) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    RelaySolidCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        borderColor = borderColor,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenMore)
            .testTag("group_card_${group.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Header: Icon + Title + Subtitle + Copy Code + 3-Dot Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    RelayIconBadge(
                        icon = if (isDuo) Icons.Outlined.PeopleOutline else Icons.Outlined.Groups,
                        tint = accentTint,
                        containerColor = accentTint.copy(alpha = 0.14f),
                        size = 40.dp,
                        iconSize = 20.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "${group.groupType().label} • ${group.memberUids.size}/${group.maxMembersInt()}",
                                style = RelayTypeTokens.TabularCaption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            if (group.inviteRevoked) {
                                Text(
                                    text = "• Revoked",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1
                                )
                            } else if (!hasTeammates) {
                                Text(
                                    text = "• Invite pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    maxLines = 1
                                )
                            } else if (group.totalTasksAssigned > 0L) {
                                Text(
                                    text = "• ${group.totalTasksCompleted}/${group.totalTasksAssigned} done",
                                    style = RelayTypeTokens.TabularCaption,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!group.inviteRevoked) {
                        RelayIconButton(
                            onClick = { copyGroupInviteCode(context, group, onCopyFeedback) },
                            modifier = Modifier.testTag("copy_invite_${group.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy invite code",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    RelayIconButton(
                        onClick = onOpenMore,
                        modifier = Modifier.testTag("team_more_${group.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More team options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Compact Meta Bar: Mini Member Avatars + Names + Invite Code Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                        group.memberUids.take(3).forEachIndexed { idx, uid ->
                            val isYou = uid == currentUserId
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isYou -> accentTint
                                            idx % 2 == 0 -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.secondary
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = RelayFormatters.initials(group.memberDisplayName(uid)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                    Text(
                        text = memberNamesSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val lastActText = when {
                    group.inviteRevoked -> "Revoked"
                    group.lastActivityAt != null -> "Last activity: ${RelayFormatters.formatRelativePast(group.lastActivityAt)}"
                    !hasTeammates -> "Awaiting teammate"
                    else -> "No activity yet"
                }
                Surface(
                    color = if (group.inviteRevoked) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CircleShape
                ) {
                    Text(
                        text = lastActText,
                        style = RelayTypeTokens.TabularCaption.copy(
                            fontWeight = if (group.inviteRevoked) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (group.inviteRevoked) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun TeamActionsBottomSheet(
    group: TaskGroup,
    currentUserId: String,
    context: Context,
    onDismiss: () -> Unit,
    onShowQrCode: () -> Unit,
    onAssignInGroup: () -> Unit,
    onRequestRevoke: () -> Unit,
    onRegenerateInviteLink: () -> Unit,
    onRequestDelete: () -> Unit,
    onRequestLeave: () -> Unit,
    onRemoveMember: (String) -> Unit,
    onCopyFeedback: (String) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var memberPendingRemoval by remember { mutableStateOf<Pair<String, String>?>(null) }
    val isDuo = group.groupType() == GroupType.DUO
    val isOwner = group.ownerId == currentUserId
    val hasTeammates = group.memberUids.count { it != currentUserId } >= 1
    val canAssignHere = !group.inviteRevoked && hasTeammates
    val accentTint = if (isDuo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = appearance.sheetCornerRadius, topEnd = appearance.sheetCornerRadius)
    ) {
        ProvideRelayScaledDensity(contentColor = MaterialTheme.colorScheme.onSurface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RelayIconBadge(
                        icon = if (isDuo) Icons.Outlined.PeopleOutline else Icons.Outlined.Groups,
                        tint = accentTint,
                        containerColor = accentTint.copy(alpha = 0.14f),
                        size = 46.dp,
                        iconSize = 24.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${group.groupType().label} • ${group.memberUids.size}/${group.maxMembersInt()} members" +
                                if (group.inviteRevoked) " • Invite revoked" else " • Code ${group.inviteCode}",
                            style = RelayTypeTokens.TabularCaption,
                            color = if (group.inviteRevoked) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Horizontal Scrollable Action Strip (QR, Share, Assign, Copy, Rotate, Revoke, Exit/Delete)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RelaySectionEyebrow("Team Actions")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canAssignHere) {
                            TeamSheetHorizontalAction(
                                icon = Icons.Rounded.Add,
                                label = "Assign Task",
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                onClick = onAssignInGroup,
                                modifier = Modifier.testTag("assign_in_group_${group.id}")
                            )
                        }
                        if (!group.inviteRevoked) {
                            TeamSheetHorizontalAction(
                                icon = Icons.Outlined.Share,
                                label = "Share",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = onShowQrCode,
                                modifier = Modifier.testTag("show_qr_${group.id}")
                            )
                        }
                        if (isOwner) {
                            TeamSheetHorizontalAction(
                                icon = Icons.Outlined.Refresh,
                                label = if (group.inviteRevoked) "New Link" else "Rotate",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = onRegenerateInviteLink,
                                modifier = Modifier.testTag("regenerate_invite_${group.id}")
                            )
                            if (!group.inviteRevoked) {
                                TeamSheetHorizontalAction(
                                    icon = Icons.Outlined.LinkOff,
                                    label = "Revoke",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    onClick = onRequestRevoke,
                                    modifier = Modifier.testTag("revoke_invite_${group.id}")
                                )
                            }
                            TeamSheetHorizontalAction(
                                icon = Icons.Outlined.DeleteOutline,
                                label = "Delete",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                onClick = onRequestDelete,
                                modifier = Modifier.testTag("delete_group_${group.id}")
                            )
                        } else {
                            TeamSheetHorizontalAction(
                                icon = Icons.AutoMirrored.Rounded.ExitToApp,
                                label = "Exit Team",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                onClick = onRequestLeave,
                                modifier = Modifier.testTag("leave_group_${group.id}")
                            )
                        }
                    }
                }

                // Task Stats & Last Activity Details
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RelaySectionEyebrow("Activity & Assignment Stats")
                    RelaySolidCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        cornerRadius = 16.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TeamStatMiniBox(
                                    label = "ASSIGNED",
                                    value = group.totalTasksAssigned.toString(),
                                    accent = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                TeamStatMiniBox(
                                    label = "DONE",
                                    value = group.totalTasksCompleted.toString(),
                                    accent = relaySuccessColor(),
                                    modifier = Modifier.weight(1f)
                                )
                                TeamStatMiniBox(
                                    label = "REFUSED",
                                    value = group.totalTasksRefused.toString(),
                                    accent = if (group.totalTasksRefused > 0L) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (!group.lastActivitySummary.isNullOrBlank()) {
                                val rel = RelayFormatters.formatRelativePast(group.lastActivityAt)
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "LATEST ACTIVITY",
                                            style = RelayTypeTokens.SectionEyebrow,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (rel.isNotBlank()) "${group.lastActivitySummary} • $rel"
                                            else group.lastActivitySummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = if (!hasTeammates && !group.inviteRevoked) {
                                        "Share the team code or QR badge above — assigning unlocks once a teammate joins."
                                    } else {
                                        "No tasks assigned in this team yet."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!group.inviteRevoked) {
                                Text(
                                    text = "Invite Code: ${group.inviteCode}",
                                    style = RelayTypeTokens.TabularCaption,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Full Member Roster
                val hasRemovableMembers = isOwner && group.memberUids.any { it != currentUserId && it != group.ownerId }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RelaySectionEyebrow("Members (${group.memberUids.size}/${group.maxMembersInt()})")
                        if (hasRemovableMembers) {
                            Text(
                                text = "Long-press to remove",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    RelaySolidCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        cornerRadius = 16.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            group.memberUids.forEachIndexed { idx, memberUid ->
                                val memberName = group.memberDisplayName(memberUid)
                                val isYou = memberUid == currentUserId
                                val isCreator = memberUid == group.ownerId
                                val canRemove = isOwner && !isCreator && !isYou
                                val joinedDateStr = RelayFormatters.formatShortDate(group.memberJoinedTimestamp(memberUid))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (canRemove) {
                                                Modifier.combinedClickable(
                                                    onClick = {},
                                                    onLongClickLabel = "Remove $memberName from team",
                                                    onLongClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        memberPendingRemoval = memberUid to memberName
                                                    }
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("team_member_row_$memberUid"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(if (isYou) accentTint else MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = RelayFormatters.initials(memberName),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = buildString {
                                                append(memberName)
                                                if (isYou) append(" (You)")
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (joinedDateStr.isNotBlank()) {
                                            Text(
                                                text = "Joined $joinedDateStr",
                                                style = RelayTypeTokens.TabularCaption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (isCreator) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = "Owner",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    } else if (canRemove) {
                                        IconButton(
                                            onClick = { memberPendingRemoval = memberUid to memberName },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("remove_member_btn_$memberUid")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PersonRemove,
                                                contentDescription = "Remove $memberName",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                if (idx < group.memberUids.lastIndex) {
                                    RelayCardDivider(modifier = Modifier.padding(horizontal = 14.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    val removalTarget = memberPendingRemoval
    if (removalTarget != null) {
        val (targetUid, targetName) = removalTarget
        RelayConfirmDialog(
            icon = Icons.Outlined.PersonRemove,
            title = "Remove $targetName?",
            body = "$targetName will lose access to \"${group.name}\" and stop receiving its updates. They would need a valid invite code or QR badge to rejoin.",
            confirmLabel = "Remove",
            dismissLabel = "Cancel",
            isDestructive = true,
            onConfirm = {
                memberPendingRemoval = null
                onRemoveMember(targetUid)
            },
            onDismiss = {
                memberPendingRemoval = null
            }
        )
    }
}

@Composable
private fun TeamSheetHorizontalAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun TeamStatMiniBox(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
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

private fun copyGroupInviteCode(
    context: Context,
    group: TaskGroup,
    onCopyFeedback: (String) -> Unit
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(
        ClipData.newPlainText("RelayDo Invite Code", group.inviteCode)
    )
    onCopyFeedback("Copied code ${group.inviteCode}")
}

internal fun shareGroupInvite(context: Context, group: TaskGroup) {
    val shareBody = "Join my RelayDo ${group.groupType().label} \"${group.name}\"!\n\n" +
        "Tap to join: relaydo://join/${group.inviteCode}\n" +
        "Or open RelayDo → Teams → Join via Code or QR and enter: ${group.inviteCode}"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_SUBJECT, "Join ${group.name} on RelayDo")
        putExtra(Intent.EXTRA_TEXT, shareBody)
        type = "text/plain"
    }
    runCatching {
        context.startActivity(Intent.createChooser(sendIntent, "Share RelayDo Invite Code"))
    }
}

@Composable
fun ActivityScreen(
    activityState: UiState<List<ActivityEvent>>,
    nestedScrollModifier: Modifier = Modifier,
    topContentPadding: Dp = 0.dp,
    onRetry: (() -> Unit)? = null,
    onMarkAllRead: (List<ActivityEvent>) -> Unit,
    onDeleteEvent: (ActivityEvent) -> Unit,
    onClearAll: (List<ActivityEvent>) -> Unit,
    onEventClick: (ActivityEvent) -> Unit
) {
    val successColor = relaySuccessColor()
    val warningColor = relayWarningColor()
    var showUnreadOnly by rememberSaveable { mutableStateOf(false) }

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
            0 -> Box(modifier = Modifier.padding(top = topContentPadding)) {
                RelaySkeletonListFeed(count = 5)
            }
            1 -> Box(modifier = Modifier.padding(top = topContentPadding)) {
                ErrorStateBox(
                    message = (activityState as? UiState.Error)?.message ?: "Failed to load alerts",
                    onRetry = onRetry
                )
            }
            else -> {
            val events = (activityState as? UiState.Success)?.data.orEmpty()
            val unreadCount = events.count { !it.read }
            val adaptive = LocalAdaptiveLayout.current

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(nestedScrollModifier),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = topContentPadding + 6.dp,
                    bottom = 114.dp
                ),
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

                if (events.isNotEmpty()) {
                    item(key = "activity_filter_chips", contentType = "activity_filters") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RelayChip(
                                selected = !showUnreadOnly,
                                onClick = { showUnreadOnly = false },
                                label = "All (${events.size})"
                            )
                            RelayChip(
                                selected = showUnreadOnly,
                                onClick = { showUnreadOnly = true },
                                label = "Unread ($unreadCount)"
                            )
                        }
                    }
                }

                val visibleEvents = if (showUnreadOnly) events.filter { !it.read } else events
                if (visibleEvents.isEmpty()) {
                    item(key = "activity_empty", contentType = "empty_scene") {
                        RelayEmptyStateScene(
                            type = RelayIllustrationType.ACTIVITY_EMPTY,
                            title = if (showUnreadOnly && events.isNotEmpty()) "No Unread Alerts" else "No Alerts Yet",
                            subtitle = if (showUnreadOnly && events.isNotEmpty()) {
                                "You're caught up on every notification. Switch to All to review recent activity."
                            } else {
                                "Task assignments, completion timestamps, refusals, and overdue nudges stream here in real time."
                            }
                        )
                    }
                } else {
                    items(visibleEvents, key = { it.id }, contentType = { "activity_card" }) { event ->
                        val type = event.typeEnum()
                        val icon = when (type) {
                            ActivityEventType.TASK_ASSIGNED,
                            ActivityEventType.TASK_REASSIGNED -> Icons.Outlined.AssignmentTurnedIn
                            ActivityEventType.TASK_EDITED -> Icons.Outlined.Edit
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
                            ActivityEventType.RESCHEDULE_APPROVED,
                            ActivityEventType.GROUP_JOINED -> successColor
                            ActivityEventType.TASK_REFUSED,
                            ActivityEventType.MANUAL_NUDGE,
                            ActivityEventType.TASK_DELETED -> MaterialTheme.colorScheme.error
                            ActivityEventType.RESCHEDULE_PROPOSED,
                            ActivityEventType.MEMBER_LEFT -> warningColor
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
                                            .size(48.dp)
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
