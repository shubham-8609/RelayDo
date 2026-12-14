package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.RelayTypeTokens
import kotlin.math.PI
import kotlin.math.sin

@Immutable
private data class WalkthroughStepSpec(
    val icon: ImageVector,
    val badge: String,
    val title: String,
    val description: String,
    val tip: String
)

private val WALKTHROUGH_STEPS = listOf(
    WalkthroughStepSpec(
        icon = Icons.Rounded.Inbox,
        badge = "INBOX & FILTERS",
        title = "Clear Focus on What's Due",
        description = "Every task card shows one clean countdown so your inbox stays calm. Tap any card for exact timestamps, full notes, or quick responses.",
        tip = "Use the Filter button on the right of Inbox to combine status and category filters."
    ),
    WalkthroughStepSpec(
        icon = Icons.Rounded.Groups,
        badge = "DUOS & SQUADS",
        title = "Share Clickable Team Links",
        description = "Spin up a 2-person Duo or up to 12-person Squad in the Teams tab. Share your clickable invite link so teammates jump right in.",
        tip = "You can revoke or regenerate invite links anytime from your team card."
    ),
    WalkthroughStepSpec(
        icon = Icons.Rounded.NotificationsActive,
        badge = "DELEGATION & ALERTS",
        title = "Priority Alerts & Repeating Nudges",
        description = "Tap Assign Task to delegate with Urgent, High, Medium, or Low priority icons, quiet delivery, or custom repeating overdue reminders.",
        tip = "Keep Always-On Sync enabled in Settings so alerts arrive even when locked."
    ),
    WalkthroughStepSpec(
        icon = Icons.Rounded.Tune,
        badge = "TOUCH-SLIDE & THEMES",
        title = "Slide Navigation & Dual Theme Engine",
        description = "Press and drag horizontally across the floating bottom bar to glide between tabs, or switch between Material 3 Expressive, MIUI, and Liquid Glass.",
        tip = "Reopen this walkthrough anytime from your Profile menu or Settings."
    )
)

/**
 * On-demand Animated Floating Walkthrough Guide Overlay.
 * Strictly launched from Profile or Settings — never auto-shown on login.
 */
@Composable
fun FloatingWalkthroughGuideOverlay(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(visible) {
        if (visible) {
            stepIndex = 0
        }
    }

    if (visible) {
        BackHandler { onDismiss() }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180))
    ) {
        val scrimInteraction = remember { MutableInteractionSource() }
        val cardInteraction = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss
                )
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .testTag("walkthrough_guide_overlay"),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(
                    initialScale = 0.90f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(tween(220)),
                exit = scaleOut(targetScale = 0.94f, animationSpec = tween(160)) + fadeOut(tween(160))
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(if (appearance.isMiui) 24.dp else 30.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 24.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .clickable(
                            interactionSource = cardInteraction,
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Top Header: Step Pill + Skip Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Explore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "GUIDE • ${stepIndex + 1} OF ${WALKTHROUGH_STEPS.size}",
                                        style = RelayTypeTokens.SectionEyebrow,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("walkthrough_skip_button")
                            ) {
                                Text(
                                    text = "Skip",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // Directional Animated Step Content
                        AnimatedContent(
                            targetState = stepIndex,
                            transitionSpec = {
                                val forward = targetState >= initialState
                                val inOffset: (Int) -> Int = { if (forward) it / 4 else -it / 4 }
                                val outOffset: (Int) -> Int = { if (forward) -it / 6 else it / 6 }
                                (slideInHorizontally(
                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
                                    initialOffsetX = inOffset
                                ) + fadeIn(tween(220))) togetherWith (slideOutHorizontally(
                                    animationSpec = tween(180),
                                    targetOffsetX = outOffset
                                ) + fadeOut(tween(150)))
                            },
                            label = "walkthroughStepTransition"
                        ) { currentIdx ->
                            val step = WALKTHROUGH_STEPS[currentIdx]
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Animated theme-adaptive vector step artwork
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(22.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.92f)
                                ) {
                                    WalkthroughStepArtwork(
                                        stepIndex = currentIdx,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RelayIconBadge(
                                        icon = step.icon,
                                        tint = MaterialTheme.colorScheme.primary,
                                        size = 40.dp,
                                        iconSize = 20.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = step.badge,
                                            style = RelayTypeTokens.SectionEyebrow,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = step.title,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Text(
                                    text = step.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                // Pro-Tip Highlight Pill
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Tip: ${step.tip}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        // Step Progress Dots
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WALKTHROUGH_STEPS.indices.forEach { idx ->
                                    val selected = idx == stepIndex
                                    val dotWidth by animateDpAsState(
                                        targetValue = if (selected) 26.dp else 8.dp,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        ),
                                        label = "guideDotWidth_$idx"
                                    )
                                    val dotColor by animateColorAsState(
                                        targetValue = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        animationSpec = tween(200),
                                        label = "guideDotColor_$idx"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(8.dp)
                                            .width(dotWidth)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                            .clickable { stepIndex = idx }
                                    )
                                }
                            }
                        }

                        // Bottom Action Row (Back + Next / Finish)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (stepIndex > 0) {
                                RelayTonalButton(
                                    onClick = { stepIndex = (stepIndex - 1).coerceAtLeast(0) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("walkthrough_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Back",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val isLast = stepIndex == WALKTHROUGH_STEPS.lastIndex
                            RelayPrimaryButton(
                                onClick = {
                                    if (isLast) onDismiss() else stepIndex += 1
                                },
                                modifier = Modifier
                                    .weight(if (stepIndex > 0) 1.35f else 1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("walkthrough_next_button")
                            ) {
                                Text(
                                    text = if (isLast) "Done" else "Next",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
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

@Composable
private fun WalkthroughStepArtwork(
    stepIndex: Int,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.4f
    val primary = scheme.primary
    val primaryContainer = scheme.primaryContainer
    val secondary = scheme.secondary
    val tertiary = scheme.tertiary
    val error = scheme.error
    val surfaceHigh = scheme.surfaceContainerHigh
    val ink = if (isDark) Color(0xFFF3F4F8) else Color(0xFF1A1B22)

    val infinite = rememberInfiniteTransition(label = "guideArt_$stepIndex")
    val phaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "guidePhase_$stepIndex"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val phase = phaseState.value

        drawCircle(
            color = primary.copy(alpha = if (isDark) 0.16f else 0.10f),
            radius = h * 0.65f,
            center = Offset(w * 0.18f, h * 0.25f)
        )
        drawCircle(
            color = tertiary.copy(alpha = if (isDark) 0.14f else 0.09f),
            radius = h * 0.55f,
            center = Offset(w * 0.85f, h * 0.82f)
        )

        when (stepIndex) {
            0 -> drawGuideInbox(w, h, phase, primary, primaryContainer, secondary, surfaceHigh, ink)
            1 -> drawGuideTeams(w, h, phase, primary, secondary, tertiary, surfaceHigh, ink)
            2 -> drawGuideAlerts(w, h, phase, primary, tertiary, error, surfaceHigh, ink)
            else -> drawGuideGlassNav(w, h, phase, primary, secondary, tertiary, surfaceHigh)
        }
    }
}

private fun DrawScope.drawGuideInbox(
    w: Float,
    h: Float,
    phase: Float,
    primary: Color,
    primaryContainer: Color,
    secondary: Color,
    surfaceHigh: Color,
    ink: Color
) {
    val dy = (phase - 0.5f) * 6f
    val cardW = w * 0.62f
    val cardH = h * 0.54f
    val left = w * 0.10f
    val top = h * 0.23f + dy

    drawRoundRect(
        color = surfaceHigh,
        topLeft = Offset(left, top),
        size = Size(cardW, cardH),
        cornerRadius = CornerRadius(22f, 22f)
    )
    drawRoundRect(
        color = primary,
        topLeft = Offset(left + 10f, top + 12f),
        size = Size(7f, cardH - 24f),
        cornerRadius = CornerRadius(5f, 5f)
    )
    val checkCenter = Offset(left + cardH * 0.50f + 8f, top + cardH * 0.50f)
    drawCircle(primary, radius = cardH * 0.24f, center = checkCenter)
    val check = Path().apply {
        moveTo(checkCenter.x - cardH * 0.09f, checkCenter.y)
        lineTo(checkCenter.x - cardH * 0.02f, checkCenter.y + cardH * 0.08f)
        lineTo(checkCenter.x + cardH * 0.10f, checkCenter.y - cardH * 0.08f)
    }
    drawPath(check, Color.White, style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    drawRoundRect(
        color = ink.copy(alpha = 0.75f),
        topLeft = Offset(checkCenter.x + cardH * 0.36f, top + cardH * 0.26f),
        size = Size(cardW * 0.48f, cardH * 0.16f),
        cornerRadius = CornerRadius(7f, 7f)
    )
    drawRoundRect(
        color = primaryContainer,
        topLeft = Offset(checkCenter.x + cardH * 0.36f, top + cardH * 0.54f),
        size = Size(cardW * 0.34f, cardH * 0.20f),
        cornerRadius = CornerRadius(12f, 12f)
    )

    // Floating Filter Pill on the right
    val fLeft = w * 0.76f
    val fTop = h * 0.32f - dy
    drawRoundRect(
        color = secondary.copy(alpha = 0.22f),
        topLeft = Offset(fLeft, fTop),
        size = Size(w * 0.17f, h * 0.36f),
        cornerRadius = CornerRadius(18f, 18f)
    )
    for (i in 0..2) {
        val barW = w * (0.10f - i * 0.022f)
        val bx = fLeft + (w * 0.17f - barW) / 2f
        val by = fTop + h * (0.11f + i * 0.075f)
        drawLine(primary, Offset(bx, by), Offset(bx + barW, by), strokeWidth = 5f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawGuideTeams(
    w: Float,
    h: Float,
    phase: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    surfaceHigh: Color,
    ink: Color
) {
    val leftPt = Offset(w * 0.24f, h * 0.45f)
    val midPt = Offset(w * 0.50f, h * 0.36f - phase * 6f)
    val rightPt = Offset(w * 0.76f, h * 0.45f)

    drawLine(primary.copy(alpha = 0.55f), leftPt, midPt, strokeWidth = 6f, cap = StrokeCap.Round)
    drawLine(secondary.copy(alpha = 0.55f), midPt, rightPt, strokeWidth = 6f, cap = StrokeCap.Round)

    listOf(
        Triple(leftPt, secondary, h * 0.17f),
        Triple(midPt, primary, h * 0.20f),
        Triple(rightPt, tertiary, h * 0.17f)
    ).forEach { (pt, col, r) ->
        drawCircle(col.copy(alpha = 0.18f), radius = r + 6f, center = pt)
        drawCircle(col, radius = r, center = pt)
        drawCircle(Color.White, radius = r * 0.30f, center = Offset(pt.x, pt.y - r * 0.16f))
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(pt.x - r * 0.42f, pt.y + r * 0.18f),
            size = Size(r * 0.84f, r * 0.34f),
            cornerRadius = CornerRadius(r, r)
        )
    }

    // Bottom link bar
    drawRoundRect(
        color = surfaceHigh,
        topLeft = Offset(w * 0.22f, h * 0.72f),
        size = Size(w * 0.56f, h * 0.18f),
        cornerRadius = CornerRadius(24f, 24f)
    )
    drawRoundRect(
        color = ink.copy(alpha = 0.55f),
        topLeft = Offset(w * 0.30f, h * 0.785f),
        size = Size(w * 0.40f, h * 0.055f),
        cornerRadius = CornerRadius(6f, 6f)
    )
}

private fun DrawScope.drawGuideAlerts(
    w: Float,
    h: Float,
    phase: Float,
    primary: Color,
    tertiary: Color,
    error: Color,
    surfaceHigh: Color,
    ink: Color
) {
    val cx = w * 0.32f
    val cy = h * 0.50f
    // Pulsing broadcast waves
    drawCircle(primary.copy(alpha = 0.14f + phase * 0.14f), radius = h * 0.34f + phase * 7f, center = Offset(cx, cy))
    drawCircle(primary, radius = h * 0.24f, center = Offset(cx, cy))
    val bolt = Path().apply {
        moveTo(cx + 2f, cy - h * 0.13f)
        lineTo(cx - h * 0.09f, cy + 2f)
        lineTo(cx + 1f, cy + 2f)
        lineTo(cx - 2f, cy + h * 0.13f)
        lineTo(cx + h * 0.09f, cy - 2f)
        lineTo(cx - 1f, cy - 2f)
        close()
    }
    drawPath(bolt, Color.White)

    // Stacked priority pills on right
    val colors = listOf(error, primary, tertiary)
    colors.forEachIndexed { idx, col ->
        val y = h * (0.20f + idx * 0.23f)
        drawRoundRect(
            color = surfaceHigh,
            topLeft = Offset(w * 0.52f, y),
            size = Size(w * 0.38f, h * 0.17f),
            cornerRadius = CornerRadius(16f, 16f)
        )
        drawCircle(col, radius = h * 0.048f, center = Offset(w * 0.56f, y + h * 0.085f))
        drawRoundRect(
            color = ink.copy(alpha = 0.60f),
            topLeft = Offset(w * 0.61f, y + h * 0.06f),
            size = Size(w * (0.24f - idx * 0.03f), h * 0.05f),
            cornerRadius = CornerRadius(6f, 6f)
        )
    }
}

private fun DrawScope.drawGuideGlassNav(
    w: Float,
    h: Float,
    phase: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    surfaceHigh: Color
) {
    // Floating glass capsule with animated touch-sliding droplet
    val navW = w * 0.80f
    val navH = h * 0.42f
    val navLeft = (w - navW) / 2f
    val navTop = (h - navH) / 2f

    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(
                primary.copy(alpha = 0.26f),
                secondary.copy(alpha = 0.22f),
                tertiary.copy(alpha = 0.26f)
            )
        ),
        topLeft = Offset(navLeft, navTop),
        size = Size(navW, navH),
        cornerRadius = CornerRadius(navH / 2f, navH / 2f)
    )
    drawRoundRect(
        color = surfaceHigh.copy(alpha = 0.45f),
        topLeft = Offset(navLeft, navTop),
        size = Size(navW, navH),
        cornerRadius = CornerRadius(navH / 2f, navH / 2f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.58f),
        topLeft = Offset(navLeft, navTop),
        size = Size(navW, navH),
        cornerRadius = CornerRadius(navH / 2f, navH / 2f),
        style = Stroke(width = 3f)
    )

    val pillW = navW * 0.27f
    val slideT = 0.5f + 0.42f * sin((phase - 0.5f) * PI.toFloat())
    val pillX = navLeft + 8f + (navW - pillW - 16f) * slideT

    drawRoundRect(
        color = primary.copy(alpha = 0.86f),
        topLeft = Offset(pillX, navTop + 7f),
        size = Size(pillW, navH - 14f),
        cornerRadius = CornerRadius((navH - 14f) / 2f, (navH - 14f) / 2f)
    )

    for (i in 0..3) {
        val dotX = navLeft + navW * (0.145f + i * 0.236f)
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = 7f,
            center = Offset(dotX, navTop + navH * 0.50f)
        )
    }
}
