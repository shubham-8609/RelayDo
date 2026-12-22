package com.example.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.motion.EmptyActivityQuiet
import com.example.ui.motion.EmptyHistoryClean
import com.example.ui.motion.EmptyInboxCaughtUp
import com.example.ui.motion.EmptySentClean
import com.example.ui.motion.EmptyTeamsReady
import com.example.ui.theme.LocalAppAppearance
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class RelayIllustrationType {
    INBOX_EMPTY,
    SENT_EMPTY,
    TEAMS_EMPTY,
    ACTIVITY_EMPTY,
    HISTORY_EMPTY
}

/**
 * Spacious Empty State Scene with realistic, Figma-inspired animated miniature UI illustrations
 * and crisp embedded typography that dynamically inherits the active MaterialTheme palette.
 * Respects Settings -> "Use Illustrations".
 */
@Composable
fun RelayEmptyStateScene(
    type: RelayIllustrationType,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionIcon: ImageVector = Icons.Rounded.Add,
    onActionClick: (() -> Unit)? = null
) {
    val appearance = LocalAppAppearance.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = if (appearance.useImagesEnabled) 18.dp else 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (appearance.useImagesEnabled) {
            val sceneModifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 330.dp)
                .testTag("vector_illustration_${type.name.lowercase()}")
            when (type) {
                RelayIllustrationType.INBOX_EMPTY -> EmptyInboxCaughtUp(
                    title = title,
                    badgeText = if (title.contains("No matching", ignoreCase = true)) "Filter" else "Clear!",
                    modifier = sceneModifier
                )
                RelayIllustrationType.SENT_EMPTY -> EmptySentClean(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 260.dp)
                        .testTag("vector_illustration_${type.name.lowercase()}")
                )
                RelayIllustrationType.TEAMS_EMPTY -> EmptyTeamsReady(
                    modifier = sceneModifier
                )
                RelayIllustrationType.ACTIVITY_EMPTY -> EmptyActivityQuiet(
                    title = title,
                    modifier = sceneModifier
                )
                RelayIllustrationType.HISTORY_EMPTY -> EmptyHistoryClean(
                    title = title,
                    modifier = sceneModifier
                )
            }
        } else {
            Spacer(modifier = Modifier.height(12.dp))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (appearance.useImagesEnabled) subtitle else "$title — $subtitle",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Spacer(modifier = Modifier.height(2.dp))
            RelayPrimaryButton(
                onClick = onActionClick,
                modifier = Modifier
                    .heightIn(min = 46.dp)
                    .testTag("empty_state_cta")
            ) {
                Icon(actionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
                Text(
                    text = actionLabel,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Animated UI-card & vector illustration synchronized with Figma timeline keyframes (`2:63`).
 * Renders real crisp text and layered app chrome using Compose TextMeasurer so every color tint,
 * badge, surface card, and animated highlight updates automatically with the app theme.
 */
@Composable
fun ThemeAdaptiveVectorScene(
    type: RelayIllustrationType,
    screenTitle: String,
    modifier: Modifier = Modifier,
    badgeText: String = ""
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.4f
    val textMeasurer = rememberTextMeasurer()

    val primary = scheme.primary
    val primaryContainer = scheme.primaryContainer
    val onPrimaryContainer = scheme.onPrimaryContainer
    val secondary = scheme.secondary
    val tertiary = scheme.tertiary
    val cardSurface = scheme.surfaceContainerLow
    val cardElevated = scheme.surfaceContainerHigh
    val outline = scheme.outlineVariant
    val onSurface = scheme.onSurface
    val onSurfaceVariant = scheme.onSurfaceVariant

    val infinite = rememberInfiniteTransition(label = "emptyScene_${type.name}")
    val breathe = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emptyBreathe"
    )
    val sweep = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "emptySweep"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 324.dp)
                .aspectRatio(1.42f)
        ) {
            val w = size.width
            val h = size.height
            val b = breathe.value
            val t = sweep.value
            val floatDy = (b - 0.5f) * 8f

            // Ambient radial theme aura backdrop
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = if (isDark) 0.22f else 0.14f), Color.Transparent),
                    center = Offset(w * 0.26f, h * 0.34f),
                    radius = w * 0.42f
                ),
                center = Offset(w * 0.26f, h * 0.34f),
                radius = w * 0.42f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tertiary.copy(alpha = if (isDark) 0.18f else 0.12f), Color.Transparent),
                    center = Offset(w * 0.78f, h * 0.68f),
                    radius = w * 0.36f
                ),
                center = Offset(w * 0.78f, h * 0.68f),
                radius = w * 0.36f
            )

            // Back stacked ghost preview card for authentic UI depth
            val backLeft = w * 0.14f
            val backTop = h * 0.16f - floatDy * 0.4f
            drawRoundRect(
                color = cardElevated.copy(alpha = 0.72f),
                topLeft = Offset(backLeft, backTop),
                size = Size(w * 0.72f, h * 0.56f),
                cornerRadius = CornerRadius(24f, 24f)
            )
            drawRoundRect(
                color = outline.copy(alpha = 0.55f),
                topLeft = Offset(backLeft, backTop),
                size = Size(w * 0.72f, h * 0.56f),
                cornerRadius = CornerRadius(24f, 24f),
                style = Stroke(width = 1.5f)
            )

            // Front main floating app UI card (animated gently per Figma 2:65 motion)
            val cardW = w * 0.76f
            val cardH = h * 0.58f
            val cardLeft = (w - cardW) / 2f
            val cardTop = h * 0.22f + floatDy
            drawRoundRect(
                color = cardSurface,
                topLeft = Offset(cardLeft, cardTop),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(26f, 26f)
            )
            drawRoundRect(
                color = primary.copy(alpha = 0.32f),
                topLeft = Offset(cardLeft, cardTop),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(26f, 26f),
                style = Stroke(width = 2f)
            )

            // Crisp micro-typography styles bound to active MaterialTheme
            val titleStyle = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = onSurface
            )
            val subStyle = TextStyle(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = onSurfaceVariant
            )
            val chipStyle = TextStyle(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = onPrimaryContainer
            )

            when (type) {
                RelayIllustrationType.INBOX_EMPTY -> {
                    val cCenter = Offset(cardLeft + cardH * 0.38f, cardTop + cardH * 0.40f)
                    drawCircle(
                        color = primary.copy(alpha = 0.14f + b * 0.12f),
                        radius = cardH * (0.23f + 0.035f * b),
                        center = cCenter
                    )
                    drawCircle(primary, radius = cardH * 0.17f, center = cCenter)
                    val checkPath = Path().apply {
                        moveTo(cCenter.x - cardH * 0.065f, cCenter.y)
                        lineTo(cCenter.x - cardH * 0.01f, cCenter.y + cardH * 0.055f)
                        lineTo(cCenter.x + cardH * 0.08f, cCenter.y - cardH * 0.055f)
                    }
                    drawPath(
                        checkPath,
                        color = Color.White,
                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    drawCanvasText(textMeasurer, "Inbox clear", Offset(cardLeft + cardH * 0.64f, cardTop + cardH * 0.24f), titleStyle)
                    drawCanvasText(textMeasurer, "0 pending • On schedule", Offset(cardLeft + cardH * 0.64f, cardTop + cardH * 0.42f), subStyle)

                    drawBottomPillBadge(
                        textMeasurer = textMeasurer,
                        label = badgeText.ifBlank { "Next relay ready" },
                        left = cardLeft + 18f,
                        top = cardTop + cardH * 0.64f,
                        width = cardW - 36f,
                        height = cardH * 0.24f,
                        bgColor = primaryContainer,
                        textStyle = chipStyle
                    )

                    // Floating sparkle badge top-right
                    drawFloatingStatusDot(
                        center = Offset(cardLeft + cardW - 18f, cardTop + 8f - floatDy * 0.5f),
                        color = tertiary,
                        pulse = b
                    )
                }

                RelayIllustrationType.SENT_EMPTY -> {
                    val leftDot = Offset(cardLeft + 34f, cardTop + cardH * 0.36f)
                    val rightDot = Offset(cardLeft + cardW - 34f, cardTop + cardH * 0.36f)
                    drawLine(
                        color = primary.copy(alpha = 0.28f),
                        start = leftDot,
                        end = rightDot,
                        strokeWidth = 5f,
                        cap = StrokeCap.Round
                    )
                    // Animated gliding relay baton orb along track
                    val batonX = leftDot.x + (rightDot.x - leftDot.x) * t
                    drawCircle(primary.copy(alpha = 0.24f), radius = 14f, center = Offset(batonX, leftDot.y))
                    drawCircle(primary, radius = 8f, center = Offset(batonX, leftDot.y))
                    drawCircle(secondary, radius = 7f, center = leftDot)
                    drawCircle(tertiary, radius = 7f, center = rightDot)

                    drawCanvasText(textMeasurer, "No active relays", Offset(cardLeft + 22f, cardTop + cardH * 0.52f), titleStyle)
                    drawBottomPillBadge(
                        textMeasurer = textMeasurer,
                        label = "Assign Task below to start",
                        left = cardLeft + 18f,
                        top = cardTop + cardH * 0.70f,
                        width = cardW - 36f,
                        height = cardH * 0.22f,
                        bgColor = primaryContainer,
                        textStyle = chipStyle
                    )
                }

                RelayIllustrationType.TEAMS_EMPTY -> {
                    val cy = cardTop + cardH * 0.34f
                    val pts = listOf(
                        Triple(Offset(cardLeft + cardW * 0.25f, cy + 4f), secondary, 18f),
                        Triple(Offset(cardLeft + cardW * 0.50f, cy - 6f + (b - 0.5f) * 4f), primary, 22f),
                        Triple(Offset(cardLeft + cardW * 0.75f, cy + 4f), tertiary, 18f)
                    )
                    drawLine(primary.copy(alpha = 0.45f), pts[0].first, pts[1].first, strokeWidth = 5f, cap = StrokeCap.Round)
                    drawLine(secondary.copy(alpha = 0.45f), pts[1].first, pts[2].first, strokeWidth = 5f, cap = StrokeCap.Round)
                    pts.forEach { (pt, col, r) ->
                        drawCircle(col.copy(alpha = 0.18f), radius = r + 6f, center = pt)
                        drawCircle(col, radius = r, center = pt)
                        drawCircle(Color.White, radius = r * 0.28f, center = Offset(pt.x, pt.y - r * 0.16f))
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(pt.x - r * 0.40f, pt.y + r * 0.18f),
                            size = Size(r * 0.80f, r * 0.34f),
                            cornerRadius = CornerRadius(r, r)
                        )
                    }
                    drawCanvasText(textMeasurer, "Duo or Squad ready", Offset(cardLeft + 22f, cardTop + cardH * 0.54f), titleStyle)
                    drawBottomPillBadge(
                        textMeasurer = textMeasurer,
                        label = "Invite via code or QR badge",
                        left = cardLeft + 18f,
                        top = cardTop + cardH * 0.72f,
                        width = cardW - 36f,
                        height = cardH * 0.21f,
                        bgColor = primaryContainer,
                        textStyle = chipStyle
                    )
                }

                RelayIllustrationType.ACTIVITY_EMPTY -> {
                    val bellCenter = Offset(cardLeft + cardH * 0.34f, cardTop + cardH * 0.40f)
                    // Expanding radar alert wave rings
                    for (ring in 0..1) {
                        val prog = (t + ring * 0.5f) % 1f
                        drawCircle(
                            color = primary.copy(alpha = (1f - prog) * 0.35f),
                            radius = cardH * (0.14f + prog * 0.17f),
                            center = bellCenter,
                            style = Stroke(width = 3f)
                        )
                    }
                    drawCircle(primary, radius = cardH * 0.16f, center = bellCenter)
                    drawCircle(Color.White, radius = cardH * 0.055f, center = bellCenter)

                    drawCanvasText(textMeasurer, "Quiet feed", Offset(cardLeft + cardH * 0.60f, cardTop + cardH * 0.24f), titleStyle)
                    drawCanvasText(textMeasurer, "Live updates stream here", Offset(cardLeft + cardH * 0.60f, cardTop + cardH * 0.42f), subStyle)
                    drawBottomPillBadge(
                        textMeasurer = textMeasurer,
                        label = "All caught up",
                        left = cardLeft + 18f,
                        top = cardTop + cardH * 0.65f,
                        width = cardW - 36f,
                        height = cardH * 0.24f,
                        bgColor = primaryContainer,
                        textStyle = chipStyle
                    )
                }

                RelayIllustrationType.HISTORY_EMPTY -> {
                    val clkCenter = Offset(cardLeft + cardH * 0.34f, cardTop + cardH * 0.40f)
                    drawCircle(primary.copy(alpha = 0.16f), radius = cardH * 0.18f, center = clkCenter)
                    drawCircle(primary, radius = cardH * 0.14f, center = clkCenter, style = Stroke(width = 4f))
                    val angle = (t * 2f * PI).toFloat()
                    drawLine(
                        primary,
                        clkCenter,
                        Offset(clkCenter.x + cos(angle) * cardH * 0.075f, clkCenter.y + sin(angle) * cardH * 0.075f),
                        strokeWidth = 3.5f,
                        cap = StrokeCap.Round
                    )
                    drawLine(primary, clkCenter, Offset(clkCenter.x, clkCenter.y - cardH * 0.06f), strokeWidth = 3.5f, cap = StrokeCap.Round)

                    drawCanvasText(textMeasurer, "No history yet", Offset(cardLeft + cardH * 0.58f, cardTop + cardH * 0.24f), titleStyle)
                    drawCanvasText(textMeasurer, "Completed & archived logs", Offset(cardLeft + cardH * 0.58f, cardTop + cardH * 0.42f), subStyle)
                    drawBottomPillBadge(
                        textMeasurer = textMeasurer,
                        label = "Exact timestamps tracked",
                        left = cardLeft + 18f,
                        top = cardTop + cardH * 0.65f,
                        width = cardW - 36f,
                        height = cardH * 0.24f,
                        bgColor = primaryContainer,
                        textStyle = chipStyle
                    )
                }
            }
        }

        Text(
            text = screenTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
    }
}

private fun DrawScope.drawCanvasText(
    measurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    style: TextStyle
) {
    val result = measurer.measure(text = text, style = style, maxLines = 1)
    drawText(textLayoutResult = result, topLeft = topLeft)
}

private fun DrawScope.drawBottomPillBadge(
    textMeasurer: TextMeasurer,
    label: String,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    bgColor: Color,
    textStyle: TextStyle
) {
    drawRoundRect(
        color = bgColor,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(height / 2f, height / 2f)
    )
    val result = textMeasurer.measure(text = label, style = textStyle, maxLines = 1)
    val tx = left + (width - result.size.width) / 2f
    val ty = top + (height - result.size.height) / 2f
    drawText(textLayoutResult = result, topLeft = Offset(tx.coerceAtLeast(left + 8f), ty))
}

private fun DrawScope.drawFloatingStatusDot(
    center: Offset,
    color: Color,
    pulse: Float
) {
    drawCircle(color.copy(alpha = 0.22f), radius = 14f + pulse * 4f, center = center)
    drawCircle(color, radius = 9f, center = center)
    drawCircle(Color.White, radius = 3.5f, center = center)
}
