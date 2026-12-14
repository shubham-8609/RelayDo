package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.RelayFormatters
import com.example.data.model.UserProfile
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.RelayTypeTokens
import com.example.ui.theme.UiDesignSystem
import kotlinx.coroutines.delay

/**
 * Impressive Animated Solid-Card Profile Modal.
 * Features spring reveal entrance, staggered section choreography, pulsing Live Sync badge,
 * quick stat summary, inline one-tap Theme Engine switcher, and solid grouped action rows.
 */
@Composable
fun AnimatedProfileDialog(
    displayName: String,
    email: String?,
    photoUrl: String?,
    teamsCount: Int,
    completedCount: Int,
    totalLoggedCount: Int,
    userProfile: UserProfile? = null,
    hasNotificationPermission: Boolean,
    appearance: AppAppearanceState,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenWalkthroughGuide: () -> Unit,
    onSelectDesignSystem: (UiDesignSystem) -> Unit,
    onRequestNotifications: () -> Unit,
    onSignOut: () -> Unit
) {
    var revealed by remember { mutableStateOf(false) }
    var rowsRevealed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        revealed = true
        delay(90)
        rowsRevealed = true
    }

    val pulseTransition = rememberInfiniteTransition(label = "liveSyncPulse")
    val pulseScaleState = pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseDotScale"
    )

    val completionRate = if (totalLoggedCount == 0) 0 else ((completedCount * 100) / totalLoggedCount)
    val outerRadius = if (appearance.isMiui) 24.dp else 30.dp

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visible = revealed,
            enter = scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(tween(220))
        ) {
            // Solid opaque card container — crisp, authoritative, responsive on landscape/tablets
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(outerRadius),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .testTag("animated_profile_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header: Live Status Pill + Close Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .graphicsLayer {
                                            val s = if (hasNotificationPermission && appearance.liveBackgroundSyncEnabled) {
                                                pulseScaleState.value
                                            } else 1f
                                            scaleX = s
                                            scaleY = s
                                        }
                                        .clip(CircleShape)
                                        .background(
                                            if (hasNotificationPermission && appearance.liveBackgroundSyncEnabled) Color(0xFF22C55E)
                                            else MaterialTheme.colorScheme.tertiary
                                        )
                                )
                                Text(
                                    text = if (hasNotificationPermission && appearance.liveBackgroundSyncEnabled) "LIVE SYNC ON" else "ALERTS PAUSED",
                                    style = RelayTypeTokens.SectionEyebrow,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Close profile",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Identity Hero Row with Accent Ring Avatar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .border(
                                    width = 2.5.dp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.tertiary
                                        )
                                    ),
                                    shape = CircleShape
                                )
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = photoUrl,
                                    contentDescription = "Profile photo",
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = RelayFormatters.initials(displayName),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (!email.isNullOrBlank()) {
                                Text(
                                    text = email,
                                    style = RelayTypeTokens.TabularCaption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Live 2-Row Solid Personal Analytics Grid
                    val totalDone = maxOf(completedCount.toLong(), userProfile?.totalTasksCompleted ?: 0L)
                    val onTimeLabel = userProfile?.onTimeRatePercent()?.let { "$it%" }
                        ?: if (totalLoggedCount == 0) "—" else "$completionRate%"
                    val streakDays = userProfile?.currentStreak ?: 0L
                    val bestStreakDays = userProfile?.bestStreak ?: 0L
                    val avgReplyLabel = userProfile?.averageResponseMinutes()
                        ?.let { RelayFormatters.formatDurationMinutes(it) }
                        ?: "—"

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ProfileStatCell(label = "TEAMS", value = teamsCount.toString())
                                ProfileStatCell(label = "DONE", value = totalDone.toString())
                                ProfileStatCell(label = "ON-TIME", value = onTimeLabel)
                            }
                            RelayCardDivider(modifier = Modifier.padding(horizontal = 12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ProfileStatCell(label = "STREAK", value = "${streakDays}d")
                                ProfileStatCell(label = "BEST", value = "${bestStreakDays}d")
                                ProfileStatCell(label = "AVG REPLY", value = avgReplyLabel)
                            }
                        }
                    }

                    // Staggered Animated Controls & Grouped Rows
                    AnimatedVisibility(
                        visible = rowsRevealed,
                        enter = slideInVertically(
                            initialOffsetY = { it / 4 },
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                        ) + fadeIn(tween(220))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // One-Tap Theme Engine Switcher
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                RelaySectionEyebrow("Theme Engine")
                                RelaySegmentedBar(
                                    options = UiDesignSystem.entries,
                                    selected = appearance.uiDesignSystem,
                                    labelOf = { it.shortLabel },
                                    onSelect = onSelectDesignSystem,
                                    modifier = Modifier.testTag("profile_theme_engine_switcher")
                                )
                            }

                            // Solid Grouped Navigation Rows
                            RelaySolidCard(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                cornerRadius = 18.dp
                            ) {
                                RelayGroupedRow(
                                    icon = Icons.Outlined.Palette,
                                    title = "Theme & Settings",
                                    subtitle = "${appearance.themeMode.label} • ${appearance.colorPreset.label}",
                                    iconTint = MaterialTheme.colorScheme.primary,
                                    onClick = {
                                        onDismiss()
                                        onOpenSettings()
                                    },
                                    modifier = Modifier.testTag("profile_settings_menu_item")
                                )
                                RelayCardDivider()
                                RelayGroupedRow(
                                    icon = Icons.Outlined.History,
                                    title = "Task History",
                                    subtitle = "$totalLoggedCount tasks logged",
                                    iconTint = MaterialTheme.colorScheme.secondary,
                                    onClick = {
                                        onDismiss()
                                        onOpenHistory()
                                    },
                                    modifier = Modifier.testTag("profile_history_menu_item")
                                )
                                RelayCardDivider()
                                RelayGroupedRow(
                                    icon = Icons.Outlined.Explore,
                                    title = "App Walkthrough Guide",
                                    subtitle = "Replay the interactive feature tour",
                                    iconTint = MaterialTheme.colorScheme.tertiary,
                                    onClick = {
                                        onDismiss()
                                        onOpenWalkthroughGuide()
                                    },
                                    modifier = Modifier.testTag("profile_guide_menu_item")
                                )
                                if (!hasNotificationPermission) {
                                    RelayCardDivider()
                                    RelayGroupedRow(
                                        icon = Icons.Outlined.NotificationsActive,
                                        title = "Enable Lockscreen Alerts",
                                        subtitle = "Tap to allow instant task notifications",
                                        subtitleColor = MaterialTheme.colorScheme.error,
                                        iconTint = MaterialTheme.colorScheme.error,
                                        onClick = {
                                            onDismiss()
                                            onRequestNotifications()
                                        }
                                    )
                                }
                            }

                            // Sign Out Action
                            RelayTonalButton(
                                onClick = {
                                    onDismiss()
                                    onSignOut()
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("sign_out_menu_item")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Sign out",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileStatCell(label: String, value: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = RelayTypeTokens.TabularMetric,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = RelayTypeTokens.SectionEyebrow,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
