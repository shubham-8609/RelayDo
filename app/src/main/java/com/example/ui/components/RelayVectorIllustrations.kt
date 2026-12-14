package com.example.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
 * Clean, spacious Empty State Scene inspired by minimal editorial vector screens.
 * - When Settings -> "Use images" is ON: renders a rich, theme-adaptive multi-layer vector scene
 *   whose leaves, gears, badges, and highlights dynamically recolor with the active theme & Color Style.
 * - When Settings -> "Use images" is OFF: keeps the canvas clean and blank with only the subtle
 *   info icon, caption, and optional primary action button.
 */
@Composable
fun RelayEmptyStateScene(
    type: RelayIllustrationType,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val appearance = LocalAppAppearance.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = if (appearance.useImagesEnabled) 22.dp else 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (appearance.useImagesEnabled) {
            ThemeAdaptiveVectorScene(
                type = type,
                badgeText = when (type) {
                    RelayIllustrationType.INBOX_EMPTY -> "All Set!"
                    RelayIllustrationType.SENT_EMPTY -> "Ready!"
                    RelayIllustrationType.TEAMS_EMPTY -> "Squad!"
                    RelayIllustrationType.ACTIVITY_EMPTY -> "Quiet"
                    RelayIllustrationType.HISTORY_EMPTY -> "Clean"
                },
                screenTitle = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 320.dp)
                    .testTag("vector_illustration_${type.name.lowercase()}")
            )
        } else {
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Minimal (i) info caption row matching the clean minimal layout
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
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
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
 * Multi-layer vector/SVG-style illustration rendered natively in Jetpack Compose Canvas
 * so every single layer dynamically adapts to MaterialTheme.colorScheme (Primary, Secondary,
 * Tertiary, Surface, Outline) in real time when the user switches palettes or Color Styles.
 */
@Composable
fun ThemeAdaptiveVectorScene(
    type: RelayIllustrationType,
    badgeText: String,
    screenTitle: String,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.4f

    val primary = scheme.primary
    val primaryMuted = scheme.primary.copy(alpha = if (isDark) 0.30f else 0.22f)
    val secondary = scheme.secondary
    val tertiary = scheme.tertiary
    val frameColor = if (isDark) Color(0xFF2B2C34) else Color(0xFF2F3241)
    val frameHighlight = if (isDark) Color(0xFF3E404C) else Color(0xFF474B5E)
    val screenBg = if (isDark) Color(0xFFF6F7FB) else Color(0xFFFFFFFF)
    val screenInk = Color(0xFF1A1B22)
    val gearTint = scheme.onSurfaceVariant.copy(alpha = if (isDark) 0.55f else 0.45f)

    // Gentle living float & slow gear rotation — read strictly in draw phase (zero recompositions)
    val infinite = rememberInfiniteTransition(label = "vectorFloat")
    val floatYState = infinite.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vectorFloatY"
    )
    val gearAngleState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(18000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Restart
        ),
        label = "vectorGearRot"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 310.dp)
                .aspectRatio(1.42f)
                .graphicsLayer {
                    translationY = floatYState.value * density
                }
        ) {
            val w = size.width
            val h = size.height
            val gearAngle = gearAngleState.value

            // 1. Ambient theme-tinted botanical leaves & organic back silhouettes
            drawBotanicalLeaves(
                w = w,
                h = h,
                primary = primary,
                primaryMuted = primaryMuted,
                secondary = secondary
            )

            // 2. Floating rotating gears / tech accents (upper left & upper right)
            drawGear(
                center = Offset(w * 0.14f, h * 0.24f),
                outerRadius = w * 0.032f,
                innerRadius = w * 0.015f,
                teeth = 8,
                color = gearTint,
                rotationDeg = gearAngle * 0.4f
            )
            drawGear(
                center = Offset(w * 0.44f, h * 0.14f),
                outerRadius = w * 0.052f,
                innerRadius = w * 0.024f,
                teeth = 9,
                color = gearTint.copy(alpha = 0.72f),
                rotationDeg = -gearAngle * 0.35f
            )
            drawGear(
                center = Offset(w * 0.86f, h * 0.19f),
                outerRadius = w * 0.034f,
                innerRadius = w * 0.016f,
                teeth = 8,
                color = secondary.copy(alpha = 0.65f),
                rotationDeg = gearAngle * 0.5f
            )

            // 3. Central Editorial Device / Clipboard Frame
            val boardLeft = w * 0.17f
            val boardTop = h * 0.24f
            val boardW = w * 0.62f
            val boardH = h * 0.54f

            // Base laptop/board shadow bar
            drawRoundRect(
                color = frameColor.copy(alpha = 0.85f),
                topLeft = Offset(w * 0.11f, boardTop + boardH - 2f),
                size = Size(w * 0.74f, h * 0.065f),
                cornerRadius = CornerRadius(18f, 18f)
            )
            // Main outer bezel
            drawRoundRect(
                color = frameColor,
                topLeft = Offset(boardLeft, boardTop),
                size = Size(boardW, boardH),
                cornerRadius = CornerRadius(24f, 24f)
            )
            // Inner crisp screen card
            val pad = w * 0.028f
            val scrLeft = boardLeft + pad
            val scrTop = boardTop + pad
            val scrW = boardW - pad * 2f
            val scrH = boardH - pad * 2f
            drawRoundRect(
                color = screenBg,
                topLeft = Offset(scrLeft, scrTop),
                size = Size(scrW, scrH),
                cornerRadius = CornerRadius(14f, 14f)
            )
            // Top window bar dots
            drawRoundRect(
                color = frameHighlight.copy(alpha = 0.16f),
                topLeft = Offset(scrLeft, scrTop),
                size = Size(scrW, scrH * 0.15f),
                cornerRadius = CornerRadius(12f, 12f)
            )
            drawCircle(primary, radius = 4.2f, center = Offset(scrLeft + 14f, scrTop + scrH * 0.075f))
            drawCircle(secondary, radius = 4.2f, center = Offset(scrLeft + 27f, scrTop + scrH * 0.075f))
            drawCircle(tertiary, radius = 4.2f, center = Offset(scrLeft + 40f, scrTop + scrH * 0.075f))

            // 4. Scene-Specific Foreground Vector Artwork inside & around the screen
            when (type) {
                RelayIllustrationType.INBOX_EMPTY -> {
                    // Big themed checkmark badge + sleek checklist bars
                    val cx = scrLeft + scrW * 0.5f
                    val cy = scrTop + scrH * 0.54f
                    drawCircle(primary.copy(alpha = 0.16f), radius = scrH * 0.28f, center = Offset(cx, cy))
                    drawCircle(primary, radius = scrH * 0.20f, center = Offset(cx, cy))
                    val checkPath = Path().apply {
                        moveTo(cx - scrH * 0.08f, cy)
                        lineTo(cx - scrH * 0.015f, cy + scrH * 0.065f)
                        lineTo(cx + scrH * 0.095f, cy - scrH * 0.06f)
                    }
                    drawPath(
                        path = checkPath,
                        color = Color.White,
                        style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Bottom progress bar inside screen
                    drawRoundRect(
                        color = primary.copy(alpha = 0.22f),
                        topLeft = Offset(scrLeft + scrW * 0.16f, scrTop + scrH * 0.85f),
                        size = Size(scrW * 0.68f, 8f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    // Stylized cord & plug below laptop (nod to the uploaded reference!)
                    drawConnectorCable(w, h, primary, frameColor)
                }

                RelayIllustrationType.SENT_EMPTY -> {
                    // Paper plane vector launching across screen with dashed flight arc
                    val cx = scrLeft + scrW * 0.54f
                    val cy = scrTop + scrH * 0.50f
                    val arcPath = Path().apply {
                        moveTo(scrLeft + scrW * 0.14f, scrTop + scrH * 0.78f)
                        quadraticTo(scrLeft + scrW * 0.30f, scrTop + scrH * 0.42f, cx - 18f, cy + 6f)
                    }
                    drawPath(
                        arcPath,
                        color = primary.copy(alpha = 0.45f),
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                    val plane = Path().apply {
                        moveTo(cx - 32f, cy + 10f)
                        lineTo(cx + 34f, cy - 18f)
                        lineTo(cx + 6f, cy + 28f)
                        lineTo(cx - 4f, cy + 12f)
                        close()
                    }
                    drawPath(plane, color = primary)
                    drawLine(
                        color = Color.White.copy(alpha = 0.75f),
                        start = Offset(cx - 4f, cy + 12f),
                        end = Offset(cx + 30f, cy - 14f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                    drawConnectorCable(w, h, secondary, frameColor)
                }

                RelayIllustrationType.TEAMS_EMPTY -> {
                    // Three connected Duo/Squad member nodes with glowing link bridges
                    val cy = scrTop + scrH * 0.56f
                    val leftNode = Offset(scrLeft + scrW * 0.28f, cy + 8f)
                    val centerNode = Offset(scrLeft + scrW * 0.50f, cy - 10f)
                    val rightNode = Offset(scrLeft + scrW * 0.72f, cy + 8f)
                    drawLine(primary.copy(alpha = 0.5f), leftNode, centerNode, strokeWidth = 5f, cap = StrokeCap.Round)
                    drawLine(secondary.copy(alpha = 0.5f), centerNode, rightNode, strokeWidth = 5f, cap = StrokeCap.Round)
                    listOf(
                        Triple(leftNode, secondary, 18f),
                        Triple(centerNode, primary, 23f),
                        Triple(rightNode, tertiary, 18f)
                    ).forEach { (pt, col, r) ->
                        drawCircle(col.copy(alpha = 0.18f), radius = r + 7f, center = pt)
                        drawCircle(col, radius = r, center = pt)
                        // Minimal head & shoulders silhouette
                        drawCircle(Color.White, radius = r * 0.30f, center = Offset(pt.x, pt.y - r * 0.18f))
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(pt.x - r * 0.42f, pt.y + r * 0.18f),
                            size = Size(r * 0.84f, r * 0.36f),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                    drawConnectorCable(w, h, primary, frameColor)
                }

                RelayIllustrationType.ACTIVITY_EMPTY -> {
                    // Bell with ripple rings
                    val cx = scrLeft + scrW * 0.50f
                    val cy = scrTop + scrH * 0.55f
                    drawCircle(primary.copy(alpha = 0.10f), radius = scrH * 0.34f, center = Offset(cx, cy))
                    drawCircle(primary.copy(alpha = 0.20f), radius = scrH * 0.24f, center = Offset(cx, cy))
                    val bell = Path().apply {
                        moveTo(cx, cy - 26f)
                        cubicTo(cx - 24f, cy - 26f, cx - 24f, cy + 6f, cx - 28f, cy + 16f)
                        lineTo(cx + 28f, cy + 16f)
                        cubicTo(cx + 24f, cy + 6f, cx + 24f, cy - 26f, cx, cy - 26f)
                        close()
                    }
                    drawPath(bell, color = primary)
                    drawCircle(screenInk, radius = 5.5f, center = Offset(cx, cy + 20f))
                    drawConnectorCable(w, h, tertiary, frameColor)
                }

                RelayIllustrationType.HISTORY_EMPTY -> {
                    // Minimal timeline bars + clock ring
                    val cx = scrLeft + scrW * 0.34f
                    val cy = scrTop + scrH * 0.56f
                    drawCircle(primary.copy(alpha = 0.16f), radius = 28f, center = Offset(cx, cy))
                    drawCircle(primary, radius = 21f, center = Offset(cx, cy), style = Stroke(width = 5f))
                    drawLine(primary, Offset(cx, cy), Offset(cx, cy - 11f), strokeWidth = 4f, cap = StrokeCap.Round)
                    drawLine(primary, Offset(cx, cy), Offset(cx + 9f, cy + 5f), strokeWidth = 4f, cap = StrokeCap.Round)
                    // Right timeline lines
                    val lineX = scrLeft + scrW * 0.56f
                    listOf(0.42f, 0.57f, 0.72f).forEachIndexed { i, frac ->
                        val y = scrTop + scrH * frac
                        drawCircle(if (i == 0) primary else secondary, radius = 4.5f, center = Offset(lineX, y))
                        drawRoundRect(
                            color = screenInk.copy(alpha = 0.18f),
                            topLeft = Offset(lineX + 12f, y - 4f),
                            size = Size(scrW * (0.28f - i * 0.04f), 8f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                    drawConnectorCable(w, h, primary, frameColor)
                }
            }

            // 5. Speech Bubble Callout on the right (matching Image 1's "Oops!" theme-colored bubble)
            val bubbleLeft = w * 0.76f
            val bubbleTop = h * 0.42f
            val bubbleW = w * 0.18f
            val bubbleH = h * 0.13f
            drawRoundRect(
                color = primary,
                topLeft = Offset(bubbleLeft, bubbleTop),
                size = Size(bubbleW, bubbleH),
                cornerRadius = CornerRadius(12f, 12f)
            )
            // Speech bubble pointer triangle
            val tail = Path().apply {
                moveTo(bubbleLeft + 6f, bubbleTop + bubbleH - 4f)
                lineTo(bubbleLeft - 6f, bubbleTop + bubbleH + 8f)
                lineTo(bubbleLeft + 18f, bubbleTop + bubbleH - 2f)
                close()
            }
            drawPath(tail, color = primary)

            // Decorative sparkle dots inside speech bubble
            drawCircle(
                color = if (primary.luminance() > 0.45f) Color(0xFF16161C) else Color.White,
                radius = 3.2f,
                center = Offset(bubbleLeft + bubbleW * 0.30f, bubbleTop + bubbleH * 0.50f)
            )
            drawCircle(
                color = if (primary.luminance() > 0.45f) Color(0xFF16161C) else Color.White,
                radius = 3.2f,
                center = Offset(bubbleLeft + bubbleW * 0.50f, bubbleTop + bubbleH * 0.50f)
            )
            drawCircle(
                color = if (primary.luminance() > 0.45f) Color(0xFF16161C) else Color.White,
                radius = 3.2f,
                center = Offset(bubbleLeft + bubbleW * 0.70f, bubbleTop + bubbleH * 0.50f)
            )
        }

        // Crisp title positioned cleanly below the responsive canvas
        Text(
            text = screenTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
    }
}

private fun DrawScope.drawBotanicalLeaves(
    w: Float,
    h: Float,
    primary: Color,
    primaryMuted: Color,
    secondary: Color
) {
    // Left tall primary leaf flame
    val leftLeaf = Path().apply {
        moveTo(w * 0.18f, h * 0.76f)
        cubicTo(w * 0.04f, h * 0.60f, w * 0.16f, h * 0.34f, w * 0.14f, h * 0.18f)
        cubicTo(w * 0.24f, h * 0.28f, w * 0.26f, h * 0.54f, w * 0.22f, h * 0.76f)
        close()
    }
    drawPath(leftLeaf, color = primary.copy(alpha = 0.88f))

    // Left lower petal
    val leftSmall = Path().apply {
        moveTo(w * 0.18f, h * 0.75f)
        cubicTo(w * 0.02f, h * 0.72f, w * 0.01f, h * 0.54f, w * 0.08f, h * 0.50f)
        cubicTo(w * 0.15f, h * 0.56f, w * 0.18f, h * 0.65f, w * 0.18f, h * 0.75f)
        close()
    }
    drawPath(leftSmall, color = secondary.copy(alpha = 0.78f))

    // Right tall organic leaf
    val rightLeaf = Path().apply {
        moveTo(w * 0.74f, h * 0.74f)
        cubicTo(w * 0.72f, h * 0.44f, w * 0.78f, h * 0.22f, w * 0.86f, h * 0.12f)
        cubicTo(w * 0.88f, h * 0.36f, w * 0.84f, h * 0.58f, w * 0.79f, h * 0.74f)
        close()
    }
    drawPath(rightLeaf, color = primary.copy(alpha = 0.82f))

    // Soft muted dark/accent shadow leaf behind right side
    val rightShadow = Path().apply {
        moveTo(w * 0.78f, h * 0.74f)
        cubicTo(w * 0.85f, h * 0.52f, w * 0.96f, h * 0.38f, w * 0.92f, h * 0.26f)
        cubicTo(w * 0.86f, h * 0.30f, w * 0.78f, h * 0.50f, w * 0.74f, h * 0.74f)
        close()
    }
    drawPath(rightShadow, color = primaryMuted)
}

private fun DrawScope.drawConnectorCable(
    w: Float,
    h: Float,
    accent: Color,
    frameColor: Color
) {
    val cord = Path().apply {
        moveTo(w * 0.16f, h * 0.80f)
        cubicTo(w * 0.06f, h * 0.84f, w * 0.08f, h * 0.94f, w * 0.35f, h * 0.92f)
    }
    drawPath(cord, color = accent, style = Stroke(width = 4.5f, cap = StrokeCap.Round))

    // Plug body
    drawRoundRect(
        color = accent,
        topLeft = Offset(w * 0.35f, h * 0.86f),
        size = Size(w * 0.11f, h * 0.11f),
        cornerRadius = CornerRadius(14f, 14f)
    )
    // Two metal prongs
    drawLine(
        color = frameColor,
        start = Offset(w * 0.46f, h * 0.895f),
        end = Offset(w * 0.495f, h * 0.895f),
        strokeWidth = 4.5f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = frameColor,
        start = Offset(w * 0.46f, h * 0.935f),
        end = Offset(w * 0.495f, h * 0.935f),
        strokeWidth = 4.5f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawGear(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    teeth: Int,
    color: Color,
    rotationDeg: Float
) {
    rotate(degrees = rotationDeg, pivot = center) {
        val path = Path()
        val step = (2.0 * PI) / (teeth * 2)
        for (i in 0 until teeth * 2) {
            val r = if (i % 2 == 0) outerRadius else outerRadius * 0.74f
            val angle = i * step
            val x = center.x + (r * cos(angle)).toFloat()
            val y = center.y + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color = color)
        drawCircle(color = Color.Black.copy(alpha = 0.25f), radius = innerRadius, center = center)
    }
}
