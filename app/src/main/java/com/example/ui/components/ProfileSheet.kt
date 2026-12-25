package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.model.RelayFormatters
import com.example.domain.model.UserProfile
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ProvideRelayScaledDensity
import com.example.ui.theme.RelayTypeTokens
import com.example.ui.theme.relaySuccessColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Compact Profile Modal with:
 * - Single-row compact identity hero (Avatar, Name/Email + inline Live Sync badge, Close button aligned top-right)
 * - Liquid Glass top card ONLY when enabled in Settings
 * - Crisp eased count-up numbers + animated on-time progress bar
 * - Lightweight GPU-only icon micro-animations (zero layout invalidations)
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
    isStatsLoading: Boolean = false,
    hasNotificationPermission: Boolean,
    appearance: AppAppearanceState,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onRequestNotifications: () -> Unit,
    onSignOut: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val useLiquidTopCard = appearance.liquidGlassEnabled

    val enterProgress = remember { Animatable(0f) }
    val iconEntrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 175, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(80)
            iconEntrance.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.56f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val totalDone = maxOf(completedCount.toLong(), userProfile?.totalTasksCompleted ?: 0L)
    val fallbackRate = if (totalLoggedCount == 0) 0 else ((completedCount * 100) / totalLoggedCount)
    val onTimePercent = userProfile?.onTimeRatePercent() ?: fallbackRate
    val hasRateData = userProfile?.onTimeRatePercent() != null || totalLoggedCount > 0
    val streakDays = userProfile?.currentStreak ?: 0L
    val bestStreakDays = userProfile?.bestStreak ?: 0L
    val avgReplyLabel = userProfile?.averageResponseMinutes()
        ?.let { RelayFormatters.formatDurationMinutes(it) }
        ?: "—"

    // Smooth visible number count-up & progress bar sweep ONCE on open (no jarring reset on live updates)
    val statsReveal = remember { Animatable(0f) }
    var hasPlayedReveal by remember { mutableStateOf(false) }
    LaunchedEffect(isStatsLoading) {
        if (!isStatsLoading && !hasPlayedReveal) {
            hasPlayedReveal = true
            statsReveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 780, easing = FastOutSlowInEasing)
            )
        }
    }

    val syncActive = hasNotificationPermission && appearance.liveBackgroundSyncEnabled
    val pulseDot = if (syncActive) {
        val microInf = rememberInfiniteTransition(label = "profilePulse")
        microInf.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.28f,
            animationSpec = infiniteRepeatable(tween(1100, easing = EaseInOutSine), RepeatMode.Reverse),
            label = "pulseDot"
        ).value
    } else 1f
    val flameBreath = if (streakDays > 0) {
        val streakInf = rememberInfiniteTransition(label = "profileFlame")
        streakInf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1400, easing = EaseInOutSine), RepeatMode.Reverse),
            label = "flameBreath"
        ).value
    } else 0f
    val clockTick = 0f

    val outerRadius = 28.dp
    val heroShape = RoundedCornerShape(20.dp)
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val heroSolidBg = MaterialTheme.colorScheme.surfaceContainer

    val topCardBackdrop = rememberRelayLiquidBackdrop(heroSolidBg)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ProvideRelayScaledDensity(contentColor = MaterialTheme.colorScheme.onSurface) {
            RelayPredictiveBackContainer(
                onBack = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(outerRadius),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 24.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = enterProgress.value
                            val s = 0.95f + (0.05f * p)
                            scaleX = s
                            scaleY = s
                            alpha = p
                        }
                        .testTag("animated_profile_dialog")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. Compact Single-Row Top Identity Card (Liquid Glass ONLY when enabled in settings)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(heroShape)
                        ) {
                            if (useLiquidTopCard) {
                                Canvas(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .captureLiquidBackdrop(topCardBackdrop)
                                ) {
                                    drawRect(heroSolidBg)
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                primaryColor.copy(alpha = if (isDark) 0.44f else 0.30f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.16f, size.height * 0.12f),
                                            radius = size.width * 0.65f
                                        ),
                                        radius = size.width * 0.65f,
                                        center = Offset(size.width * 0.16f, size.height * 0.12f)
                                    )
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                tertiaryColor.copy(alpha = if (isDark) 0.34f else 0.24f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.88f, size.height * 0.86f),
                                            radius = size.width * 0.56f
                                        ),
                                        radius = size.width * 0.56f,
                                        center = Offset(size.width * 0.88f, size.height * 0.86f)
                                    )
                                }
                            }

                            val topCardContent: @Composable () -> Unit = {
                                val syncActive = hasNotificationPermission && appearance.liveBackgroundSyncEnabled
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Avatar with crisp subtle gradient ring
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .border(
                                                width = 2.dp,
                                                brush = Brush.linearGradient(listOf(primaryColor, tertiaryColor)),
                                                shape = CircleShape
                                            )
                                            .padding(3.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!photoUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = photoUrl,
                                                contentDescription = "Profile photo",
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Text(
                                                text = RelayFormatters.initials(displayName),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }

                                    // Identity + inline live-sync chip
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
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.Verified,
                                                contentDescription = null,
                                                tint = primaryColor,
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .graphicsLayer {
                                                        val s = 0.6f + 0.4f * iconEntrance.value
                                                        scaleX = s
                                                        scaleY = s
                                                    }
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
                                        Row(
                                            modifier = Modifier.padding(top = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.5.dp)
                                                    .graphicsLayer {
                                                        val s = if (syncActive) pulseDot else 1f
                                                        scaleX = s
                                                        scaleY = s
                                                    }
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (syncActive) relaySuccessColor()
                                                        else MaterialTheme.colorScheme.tertiary
                                                    )
                                            )
                                            Text(
                                                text = if (syncActive) "Live sync active" else "Alerts paused",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 10.sp
                                                ),
                                                color = if (syncActive) relaySuccessColor() else MaterialTheme.colorScheme.tertiary,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    // Clean Close Button aligned top-right beside identity block
                                    Box(
                                        modifier = Modifier.align(Alignment.Top)
                                    ) {
                                        RelayIconButton(
                                            onClick = onDismiss,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(
                                                        alpha = if (useLiquidTopCard) 0.58f else 0.92f
                                                    )
                                                )
                                                .testTag("profile_close_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Close profile",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (useLiquidTopCard) {
                                CompositionLocalProvider(LocalLiquidBackdrop provides topCardBackdrop) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidGlassSurface(
                                                shape = heroShape,
                                                elevation = 8.dp,
                                                tintAlpha = 0.42f,
                                                glassCornerRadius = 20.dp,
                                                refractionScale = 0.85f,
                                                enableGlass = true
                                            )
                                            .testTag("profile_top_card_liquid_glass")
                                    ) {
                                        topCardContent()
                                    }
                                }
                            } else {
                                Surface(
                                    color = heroSolidBg,
                                    shape = heroShape,
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_top_card_solid")
                                ) {
                                    topCardContent()
                                }
                            }
                        }

                        // 2. Animated Performance Card (smooth 0 -> N count-up + animated bar + micro-icon motion)
                        val shimmerBrush = if (isStatsLoading) rememberRelayShimmerBrush() else null
                        val p = statsReveal.value
                        val animTeams = (teamsCount * p).roundToInt()
                        val animDone = (totalDone.toFloat() * p).roundToInt()
                        val animRate = (onTimePercent * p).roundToInt()
                        val animStreak = (streakDays.toFloat() * p).roundToInt()
                        val animBest = (bestStreakDays.toFloat() * p).roundToInt()
                        val rateFraction = if (hasRateData) (onTimePercent / 100f).coerceIn(0f, 1f) * p else 0f

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "RELAY PERFORMANCE",
                                        style = RelayTypeTokens.SectionEyebrow,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (isStatsLoading) "Syncing…" else if (hasRateData) "$animRate% on-time" else "No tasks yet",
                                        style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (hasRateData && onTimePercent >= 80) relaySuccessColor() else primaryColor
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                ) {
                                    if (shimmerBrush != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.45f)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(shimmerBrush)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(rateFraction.coerceIn(0f, 1f))
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(primaryColor, tertiaryColor)
                                                    )
                                                )
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min)
                                        .padding(top = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ProfilePrimaryStatCell(
                                        label = "TEAMS",
                                        value = animTeams.toString(),
                                        dotColor = secondaryColor,
                                        shimmerBrush = shimmerBrush,
                                        popScale = 0.92f + 0.08f * p,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ProfileStatDivider()
                                    ProfilePrimaryStatCell(
                                        label = "DONE",
                                        value = animDone.toString(),
                                        dotColor = relaySuccessColor(),
                                        shimmerBrush = shimmerBrush,
                                        popScale = 0.92f + 0.08f * p,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ProfileStatDivider()
                                    ProfilePrimaryStatCell(
                                        label = "ON-TIME",
                                        value = if (hasRateData) "$animRate%" else "—",
                                        dotColor = primaryColor,
                                        shimmerBrush = shimmerBrush,
                                        popScale = 0.92f + 0.08f * p,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                RelayCardDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ProfileMiniMetricPill(
                                        icon = Icons.Outlined.LocalFireDepartment,
                                        label = "Streak",
                                        value = "${animStreak}d",
                                        tint = tertiaryColor,
                                        shimmerBrush = shimmerBrush,
                                        iconModifier = Modifier.graphicsLayer {
                                            val s = 1f + flameBreath * 0.14f
                                            scaleX = s
                                            scaleY = s
                                            rotationZ = (flameBreath - 0.5f) * 10f
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ProfileMiniMetricPill(
                                        icon = Icons.Outlined.WorkspacePremium,
                                        label = "Best",
                                        value = "${animBest}d",
                                        tint = primaryColor,
                                        shimmerBrush = shimmerBrush,
                                        iconModifier = Modifier.graphicsLayer {
                                            val s = 0.96f + flameBreath * 0.10f
                                            scaleX = s
                                            scaleY = s
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ProfileMiniMetricPill(
                                        icon = Icons.Outlined.Schedule,
                                        label = "Reply",
                                        value = avgReplyLabel,
                                        tint = secondaryColor,
                                        shimmerBrush = shimmerBrush,
                                        iconModifier = Modifier.graphicsLayer {
                                            rotationZ = clockTick
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // 3. Grouped Navigation Rows with lightweight entrance icon motion
                        RelaySolidCard(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            cornerRadius = 18.dp
                        ) {
                            AnimatedProfileRow(
                                icon = Icons.Outlined.Palette,
                                title = "Theme & Settings",
                                subtitle = "${appearance.themeMode.label} • ${appearance.colorPreset.label}",
                                iconTint = primaryColor,
                                iconRotation = (1f - iconEntrance.value) * -28f,
                                onClick = {
                                    onDismiss()
                                    onOpenSettings()
                                },
                                modifier = Modifier.testTag("profile_settings_menu_item")
                            )
                            RelayCardDivider()
                            AnimatedProfileRow(
                                icon = Icons.Outlined.History,
                                title = "Task History",
                                subtitle = "$totalLoggedCount tasks logged",
                                iconTint = secondaryColor,
                                iconRotation = (1f - iconEntrance.value) * -45f,
                                onClick = {
                                    onDismiss()
                                    onOpenHistory()
                                },
                                modifier = Modifier.testTag("profile_history_menu_item")
                            )
                            if (!hasNotificationPermission) {
                                RelayCardDivider()
                                AnimatedProfileRow(
                                    icon = Icons.Outlined.NotificationsActive,
                                    title = "Enable Lockscreen Alerts",
                                    subtitle = "Tap to allow instant task notifications",
                                    subtitleColor = MaterialTheme.colorScheme.error,
                                    iconTint = MaterialTheme.colorScheme.error,
                                    iconRotation = (flameBreath - 0.5f) * 14f,
                                    onClick = {
                                        onDismiss()
                                        onRequestNotifications()
                                    }
                                )
                            }
                        }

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

@Composable
private fun AnimatedProfileRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color,
    iconRotation: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val appearance = com.example.ui.theme.LocalAppAppearance.current
    val badgeShape = RoundedCornerShape(13.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(badgeShape)
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = iconRotation }
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ProfileStatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight()
            .padding(vertical = 3.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun ProfilePrimaryStatCell(
    label: String,
    value: String,
    dotColor: Color,
    shimmerBrush: Brush?,
    popScale: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (shimmerBrush != null) {
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(shimmerBrush)
            )
        } else {
            Text(
                text = value,
                style = RelayTypeTokens.TabularMetric.copy(fontSize = 18.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    scaleX = popScale
                    scaleY = popScale
                }
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = RelayTypeTokens.SectionEyebrow.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProfileMiniMetricPill(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    shimmerBrush: Brush?,
    iconModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(11.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = iconModifier.size(14.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                if (shimmerBrush != null) {
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(shimmerBrush)
                    )
                } else {
                    Text(
                        text = value,
                        style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
