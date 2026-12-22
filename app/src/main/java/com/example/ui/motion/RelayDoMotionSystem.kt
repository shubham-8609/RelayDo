package com.example.ui.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * RelayDo Motion & Illustration System adapted from the parameterized Material 3
 * motion engine with zero-allocation [StrokeCache], pre-allocated [Path] reuse,
 * and strict dynamic [MaterialTheme.colorScheme] token inheritance.
 */
@Immutable
data class RelayDoMotionTokens(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val tertiary: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outlineVariant: Color,
    val isDark: Boolean
)

@Composable
fun rememberRelayDoMotionTokens(
    colorScheme: ColorScheme = MaterialTheme.colorScheme
): RelayDoMotionTokens = remember(colorScheme) {
    RelayDoMotionTokens(
        primary = colorScheme.primary,
        onPrimary = colorScheme.onPrimary,
        primaryContainer = colorScheme.primaryContainer,
        onPrimaryContainer = colorScheme.onPrimaryContainer,
        secondary = colorScheme.secondary,
        tertiary = colorScheme.tertiary,
        surface = colorScheme.surface,
        surfaceVariant = colorScheme.surfaceVariant,
        onSurface = colorScheme.onSurface,
        onSurfaceVariant = colorScheme.onSurfaceVariant,
        outlineVariant = colorScheme.outlineVariant,
        isDark = colorScheme.surface.luminance() < 0.4f
    )
}

object RelayDoEasings {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedStandard = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
}

private class StrokeCache {
    var lastScale: Float = -1f
    var strokeThin: Stroke = Stroke(width = 1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    var strokeBase: Stroke = Stroke(width = 1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    var strokeBold: Stroke = Stroke(width = 2.35f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    var strokeDashed: Stroke = Stroke(width = 1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun sync(scale: Float) {
        if (scale == lastScale || scale <= 0f) return
        lastScale = scale
        strokeThin = Stroke(width = 1.15f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
        strokeBase = Stroke(width = 1.85f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
        strokeBold = Stroke(width = 2.35f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
        strokeDashed = Stroke(
            width = 1.75f * scale,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.5f * scale, 5.5f * scale), 0f)
        )
    }
}

private inline fun DrawScope.withViewBox(
    viewBoxWidth: Float,
    viewBoxHeight: Float,
    block: (scale: Float) -> Unit
) {
    if (size.width <= 0f || size.height <= 0f) return
    val scale = minOf(size.width / viewBoxWidth, size.height / viewBoxHeight)
    val offsetX = (size.width - viewBoxWidth * scale) * 0.5f
    val offsetY = (size.height - viewBoxHeight * scale) * 0.5f
    translate(left = offsetX, top = offsetY) {
        block(scale)
    }
}

private fun segmentProgress(t: Float, start: Float, end: Float): Float {
    if (end <= start) return 0f
    return ((t - start) / (end - start)).coerceIn(0f, 1f)
}

private fun lerpFloat(a: Float, b: Float, f: Float): Float = a + (b - a) * f

private fun DrawScope.drawLiquidGlassCard(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    radius: Float,
    scale: Float,
    tokens: RelayDoMotionTokens,
    borderStroke: Stroke,
    elevated: Boolean = false,
    fillColor: Color = tokens.surface,
    alpha: Float = 1f
) {
    val l = left * scale
    val t = top * scale
    val w = width * scale
    val h = height * scale
    val r = radius * scale

    val plateOffset = (if (elevated) 3.5f else 1.8f) * scale
    drawRoundRect(
        color = tokens.onSurface.copy(alpha = (if (elevated) 0.08f else 0.045f) * alpha),
        topLeft = Offset(l, t + plateOffset),
        size = Size(w, h),
        cornerRadius = CornerRadius(r, r)
    )
    drawRoundRect(
        color = fillColor.copy(alpha = 0.94f * alpha),
        topLeft = Offset(l, t),
        size = Size(w, h),
        cornerRadius = CornerRadius(r, r)
    )
    drawLine(
        color = tokens.onPrimary.copy(alpha = 0.22f * alpha),
        start = Offset(l + r * 0.8f, t + 1f * scale),
        end = Offset(l + w - r * 0.8f, t + 1f * scale),
        strokeWidth = 1f * scale,
        cap = StrokeCap.Round
    )
    drawRoundRect(
        color = (if (elevated) tokens.primary.copy(alpha = 0.45f) else tokens.outlineVariant)
            .copy(alpha = alpha),
        topLeft = Offset(l, t),
        size = Size(w, h),
        cornerRadius = CornerRadius(r, r),
        style = borderStroke
    )
}

internal fun DrawScope.drawRelayPaperPlane(
    planeSize: Float,
    scale: Float,
    tokens: RelayDoMotionTokens,
    upperWingPath: Path,
    lowerWingPath: Path,
    foldPath: Path,
    outlineStroke: Stroke,
    alpha: Float = 1f
) {
    val s = planeSize * scale
    val halfW = s * 0.56f
    val halfH = s * 0.42f

    upperWingPath.rewind()
    upperWingPath.moveTo(-halfW, -halfH * 0.85f)
    upperWingPath.lineTo(halfW, 0f)
    upperWingPath.lineTo(-halfW * 0.62f, halfH * 0.08f)
    upperWingPath.close()

    foldPath.rewind()
    foldPath.moveTo(-halfW * 0.62f, halfH * 0.08f)
    foldPath.lineTo(halfW, 0f)
    foldPath.lineTo(-halfW * 0.48f, halfH * 0.58f)
    foldPath.close()

    lowerWingPath.rewind()
    lowerWingPath.moveTo(-halfW * 0.62f, halfH * 0.08f)
    lowerWingPath.lineTo(-halfW * 0.12f, halfH * 0.34f)
    lowerWingPath.lineTo(-halfW * 0.88f, halfH * 0.82f)
    lowerWingPath.close()

    drawPath(upperWingPath, color = tokens.primary.copy(alpha = alpha))
    drawPath(lowerWingPath, color = tokens.primary.copy(alpha = 0.78f * alpha))
    drawPath(foldPath, color = tokens.primaryContainer.copy(alpha = alpha))

    drawPath(path = upperWingPath, color = tokens.primary.copy(alpha = alpha), style = outlineStroke)
    drawLine(
        color = tokens.onPrimary.copy(alpha = 0.72f * alpha),
        start = Offset(-halfW * 0.58f, halfH * 0.06f),
        end = Offset(halfW * 0.85f, 0f),
        strokeWidth = 1.4f * scale,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawTouchRipple(
    centerX: Float,
    centerY: Float,
    pulseProgress: Float,
    scale: Float,
    tokens: RelayDoMotionTokens,
    stroke: Stroke,
    visibleAlpha: Float = 1f
) {
    if (visibleAlpha <= 0.01f) return
    val cx = centerX * scale
    val cy = centerY * scale

    if (pulseProgress > 0f && pulseProgress < 1f) {
        val eased = RelayDoEasings.EmphasizedDecelerate.transform(pulseProgress)
        val ringRadius = lerpFloat(7f, 22f, eased) * scale
        val ringAlpha = (1f - eased) * 0.55f * visibleAlpha
        drawCircle(
            color = tokens.primary.copy(alpha = ringAlpha),
            radius = ringRadius,
            center = Offset(cx, cy),
            style = stroke
        )
    }

    drawCircle(
        color = tokens.primary.copy(alpha = 0.20f * visibleAlpha),
        radius = 10.5f * scale,
        center = Offset(cx, cy)
    )
    drawCircle(
        color = tokens.primary.copy(alpha = 0.92f * visibleAlpha),
        radius = 4.8f * scale,
        center = Offset(cx, cy)
    )
    drawCircle(
        color = tokens.onPrimary.copy(alpha = 0.9f * visibleAlpha),
        radius = 2f * scale,
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawVectorGear(
    center: Offset,
    outerRadius: Float,
    teeth: Int,
    rotationDeg: Float,
    color: Color,
    holeColor: Color,
    path: Path
) {
    val innerR = outerRadius * 0.78f
    val holeR = outerRadius * 0.36f
    val step = (2.0 * PI / (teeth * 2)).toFloat()

    path.rewind()
    for (i in 0 until teeth * 2) {
        val r = if (i % 2 == 0) outerRadius else innerR
        val angle = i * step
        val x = center.x + cos(angle) * r
        val y = center.y + sin(angle) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()

    rotate(degrees = rotationDeg, pivot = center) {
        drawPath(path, color = color)
        drawCircle(color = holeColor, radius = holeR, center = center)
    }
}

private fun DrawScope.drawBotanicalLeaf(
    base: Offset,
    length: Float,
    width: Float,
    angleDeg: Float,
    color: Color,
    stemColor: Color,
    path: Path,
    stroke: Stroke
) {
    rotate(degrees = angleDeg, pivot = base) {
        path.rewind()
        path.moveTo(base.x, base.y)
        path.quadraticTo(
            base.x - width, base.y - length * 0.52f,
            base.x, base.y - length
        )
        path.quadraticTo(
            base.x + width, base.y - length * 0.52f,
            base.x, base.y
        )
        path.close()
        drawPath(path, color = color)
        drawLine(
            color = stemColor,
            start = base,
            end = Offset(base.x, base.y - length * 0.78f),
            strokeWidth = stroke.width * 0.65f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun rememberMotionLoop(durationMs: Int, label: String): Float {
    val transition = rememberInfiniteTransition(label = label)
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "${label}_phase"
    )
    return value
}

/**
 * Upgraded Lottie-style animated Inbox empty state inspired by modern editorial empty states:
 * rotating background gears, gently swaying organic leaf fronds, floating center status card
 * displaying dynamic theme-inherited copy, subtle badge pulse, and RelayDo's resting paper plane.
 *
 * ViewBox: 320x220
 */
@Composable
fun EmptyInboxCaughtUp(
    title: String = "All Caught Up",
    badgeText: String = "Clear!",
    modifier: Modifier = Modifier,
    tokens: RelayDoMotionTokens = rememberRelayDoMotionTokens()
) {
    val cycle = rememberMotionLoop(durationMs = 5600, label = "inbox_caught_up_lottie")
    val textMeasurer = rememberTextMeasurer()

    val gearPath = remember { Path() }
    val leafPath = remember { Path() }
    val upperWing = remember { Path() }
    val lowerWing = remember { Path() }
    val foldPath = remember { Path() }
    val arcPath = remember { Path() }
    val strokes = remember { StrokeCache() }

    val primaryHeadlineStyle = remember(tokens.onSurface) {
        TextStyle(
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = tokens.onSurface
        )
    }
    val subHeadlineStyle = remember(tokens.primary) {
        TextStyle(
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = tokens.primary
        )
    }
    val badgeStyle = remember(tokens.onPrimary) {
        TextStyle(
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = tokens.onPrimary
        )
    }

    Canvas(modifier = modifier.aspectRatio(320f / 220f)) {
        withViewBox(320f, 220f) { scale ->
            strokes.sync(scale)
            val phaseRad = cycle * 2f * PI.toFloat()
            val sway = sin(phaseRad)
            val slowSway = sin(phaseRad * 2f)
            val floatPx = sway * 3.dp.toPx()
            val bgHole = if (tokens.isDark) tokens.surface else tokens.surfaceVariant

            // 1) Soft ambient radial glow behind scene
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.primaryContainer.copy(alpha = if (tokens.isDark) 0.42f else 0.56f),
                        Color.Transparent
                    ),
                    center = Offset(160f * scale, 114f * scale),
                    radius = 122f * scale
                ),
                radius = 122f * scale,
                center = Offset(160f * scale, 114f * scale)
            )

            // 2) Rotating soft background gears (inspired by Lottie empty-state motion)
            drawVectorGear(
                center = Offset(94f * scale, 52f * scale),
                outerRadius = 15f * scale,
                teeth = 8,
                rotationDeg = cycle * 360f,
                color = tokens.onSurfaceVariant.copy(alpha = 0.22f),
                holeColor = bgHole,
                path = gearPath
            )
            drawVectorGear(
                center = Offset(122f * scale, 40f * scale),
                outerRadius = 10f * scale,
                teeth = 6,
                rotationDeg = -cycle * 360f * 1.33f,
                color = tokens.onSurfaceVariant.copy(alpha = 0.16f),
                holeColor = bgHole,
                path = gearPath
            )
            drawVectorGear(
                center = Offset(228f * scale, 60f * scale),
                outerRadius = 11f * scale,
                teeth = 7,
                rotationDeg = cycle * 360f * 0.85f,
                color = tokens.secondary.copy(alpha = 0.22f),
                holeColor = bgHole,
                path = gearPath
            )

            // 3) Swaying organic leaf fronds flanking the card
            drawBotanicalLeaf(
                base = Offset(72f * scale, 174f * scale),
                length = 92f * scale,
                width = 24f * scale,
                angleDeg = -32f + sway * 3.8f,
                color = tokens.primary.copy(alpha = 0.82f),
                stemColor = tokens.surface.copy(alpha = 0.35f),
                path = leafPath,
                stroke = strokes.strokeThin
            )
            drawBotanicalLeaf(
                base = Offset(68f * scale, 174f * scale),
                length = 64f * scale,
                width = 18f * scale,
                angleDeg = -56f + slowSway * 3.2f,
                color = tokens.tertiary.copy(alpha = 0.56f),
                stemColor = tokens.surface.copy(alpha = 0.30f),
                path = leafPath,
                stroke = strokes.strokeThin
            )
            drawBotanicalLeaf(
                base = Offset(248f * scale, 174f * scale),
                length = 82f * scale,
                width = 22f * scale,
                angleDeg = 30f - sway * 3.6f,
                color = tokens.primary.copy(alpha = 0.72f),
                stemColor = tokens.surface.copy(alpha = 0.35f),
                path = leafPath,
                stroke = strokes.strokeThin
            )
            drawBotanicalLeaf(
                base = Offset(252f * scale, 174f * scale),
                length = 52f * scale,
                width = 15f * scale,
                angleDeg = 54f - slowSway * 2.8f,
                color = tokens.secondary.copy(alpha = 0.45f),
                stemColor = tokens.surface.copy(alpha = 0.28f),
                path = leafPath,
                stroke = strokes.strokeThin
            )

            // 4) Grounded base horizon bar + flowing dashed cable/relay arc
            drawLine(
                color = tokens.outlineVariant,
                start = Offset(46f * scale, 176f * scale),
                end = Offset(274f * scale, 176f * scale),
                strokeWidth = 2.0f * scale,
                cap = StrokeCap.Round
            )
            arcPath.rewind()
            arcPath.moveTo(74f * scale, 176f * scale)
            arcPath.cubicTo(
                92f * scale, 198f * scale,
                148f * scale, 200f * scale,
                168f * scale, 178f * scale
            )
            drawPath(
                path = arcPath,
                color = tokens.primary.copy(alpha = 0.52f),
                style = strokes.strokeDashed
            )

            // 5) Crisp Center Status Device Card (like the reference video's framed card)
            val frameX = 82f
            val frameY = 74f
            val frameW = 156f
            val frameH = 98f
            drawLiquidGlassCard(
                left = frameX,
                top = frameY,
                width = frameW,
                height = frameH,
                radius = 16f,
                scale = scale,
                tokens = tokens,
                borderStroke = strokes.strokeBold,
                elevated = true,
                fillColor = tokens.surface
            )

            // Inner tinted screen window
            val screenInset = 8f
            drawRoundRect(
                color = tokens.primaryContainer.copy(alpha = if (tokens.isDark) 0.22f else 0.35f),
                topLeft = Offset((frameX + screenInset) * scale, (frameY + screenInset) * scale),
                size = Size((frameW - screenInset * 2) * scale, (frameH - screenInset * 2) * scale),
                cornerRadius = CornerRadius(10f * scale, 10f * scale)
            )

            // Real embedded crisp typography centered inside the screen
            val titleMeasure = textMeasurer.measure(title, style = primaryHeadlineStyle)
            drawText(
                textLayoutResult = titleMeasure,
                topLeft = Offset(
                    x = (frameX + frameW * 0.5f) * scale - titleMeasure.size.width * 0.5f,
                    y = (frameY + 34f) * scale - titleMeasure.size.height * 0.5f
                )
            )
            val subMeasure = textMeasurer.measure("0 pending tasks", style = subHeadlineStyle)
            drawText(
                textLayoutResult = subMeasure,
                topLeft = Offset(
                    x = (frameX + frameW * 0.5f) * scale - subMeasure.size.width * 0.5f,
                    y = (frameY + 60f) * scale - subMeasure.size.height * 0.5f
                )
            )

            // 6) Gently hovering RelayDo paper plane docked above the card
            translate(left = 198f * scale, top = 66f * scale + floatPx) {
                rotate(degrees = -12f + sway * 3.5f, pivot = Offset.Zero) {
                    drawRelayPaperPlane(
                        planeSize = 44f,
                        scale = scale,
                        tokens = tokens,
                        upperWingPath = upperWing,
                        lowerWingPath = lowerWing,
                        foldPath = foldPath,
                        outlineStroke = strokes.strokeBase
                    )
                }
            }

            // 7) Subtle pulsing status speech badge on the right (echoes the video's accent callout)
            val badgeScale = 1f + sin(phaseRad * 2f) * 0.045f
            val badgeCenter = Offset(256f * scale, 114f * scale - floatPx * 0.4f)
            scale(scale = badgeScale, pivot = badgeCenter) {
                val bw = 54f * scale
                val bh = 24f * scale
                drawRoundRect(
                    color = tokens.primary,
                    topLeft = Offset(badgeCenter.x - bw * 0.5f, badgeCenter.y - bh * 0.5f),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(12f * scale, 12f * scale)
                )
                val badgeLayout = textMeasurer.measure(badgeText, style = badgeStyle)
                drawText(
                    textLayoutResult = badgeLayout,
                    topLeft = Offset(
                        x = badgeCenter.x - badgeLayout.size.width * 0.5f,
                        y = badgeCenter.y - badgeLayout.size.height * 0.5f
                    )
                )
            }

            // Soft sparkle dots drifting subtly
            drawCircle(
                color = tokens.tertiary.copy(alpha = (0.35f + 0.35f * (sway * 0.5f + 0.5f))),
                radius = 3.2f * scale,
                center = Offset(152f * scale, (44f + sway * 4f) * scale)
            )
            drawCircle(
                color = tokens.secondary.copy(alpha = (0.35f + 0.35f * (-sway * 0.5f + 0.5f))),
                radius = 2.6f * scale,
                center = Offset(270f * scale, (82f - sway * 3f) * scale)
            )
        }
    }
}

@Composable
fun EmptySentClean(
    modifier: Modifier = Modifier,
    tokens: RelayDoMotionTokens = rememberRelayDoMotionTokens()
) {
    val cycle = rememberMotionLoop(durationMs = 3200, label = "sent_clean_breath")
    val breath = sin(cycle * 2f * PI.toFloat())
    val flapPath = remember { Path() }
    val arcPath = remember { Path() }
    val upperWing = remember { Path() }
    val lowerWing = remember { Path() }
    val foldPath = remember { Path() }
    val strokes = remember { StrokeCache() }

    Canvas(modifier = modifier.aspectRatio(240f / 200f)) {
        val floatPx = breath * 3.dp.toPx()
        withViewBox(240f, 200f) { scale ->
            strokes.sync(scale)

            drawCircle(
                color = tokens.primaryContainer.copy(alpha = 0.52f),
                radius = 64f * scale,
                center = Offset(120f * scale, 108f * scale)
            )
            arcPath.rewind()
            arcPath.moveTo(120f * scale, 106f * scale)
            arcPath.quadraticTo(136f * scale, 58f * scale, 182f * scale, 38f * scale)
            drawPath(path = arcPath, color = tokens.secondary.copy(alpha = 0.55f), style = strokes.strokeDashed)

            flapPath.rewind()
            flapPath.moveTo(64f * scale, 102f * scale)
            flapPath.lineTo(120f * scale, 68f * scale)
            flapPath.lineTo(176f * scale, 102f * scale)
            flapPath.close()
            drawPath(flapPath, color = tokens.surfaceVariant)
            drawPath(flapPath, color = tokens.outlineVariant, style = strokes.strokeBase)

            drawLiquidGlassCard(
                left = 64f,
                top = 102f,
                width = 112f,
                height = 66f,
                radius = 16f,
                scale = scale,
                tokens = tokens,
                borderStroke = strokes.strokeBase,
                fillColor = tokens.surface
            )

            flapPath.rewind()
            flapPath.moveTo(70f * scale, 108f * scale)
            flapPath.lineTo(120f * scale, 138f * scale)
            flapPath.lineTo(170f * scale, 108f * scale)
            drawPath(path = flapPath, color = tokens.outlineVariant, style = strokes.strokeBase)

            translate(left = 128f * scale, top = 76f * scale + floatPx) {
                rotate(degrees = -26f + breath * 1.8f, pivot = Offset.Zero) {
                    drawRelayPaperPlane(
                        planeSize = 46f,
                        scale = scale,
                        tokens = tokens,
                        upperWingPath = upperWing,
                        lowerWingPath = lowerWing,
                        foldPath = foldPath,
                        outlineStroke = strokes.strokeBase
                    )
                }
            }

            val sx = 182f * scale
            val sy = 38f * scale - floatPx * 0.4f
            drawLine(tokens.tertiary, Offset(sx - 6f * scale, sy), Offset(sx + 6f * scale, sy), 1.85f * scale, StrokeCap.Round)
            drawLine(tokens.tertiary, Offset(sx, sy - 6f * scale), Offset(sx, sy + 6f * scale), 1.85f * scale, StrokeCap.Round)
        }
    }
}

@Composable
fun EmptyTeamsReady(
    modifier: Modifier = Modifier,
    tokens: RelayDoMotionTokens = rememberRelayDoMotionTokens()
) {
    // Continuous relay flight around a 5-node Duo/Squad constellation web
    val t = rememberMotionLoop(durationMs = 7600, label = "teams_network_web")
    val textMeasurer = rememberTextMeasurer()

    val webPath = remember { Path() }
    val trailPath = remember { Path() }
    val wrapTrailPath = remember { Path() }
    val measure = remember { PathMeasure() }
    val upperWing = remember { Path() }
    val lowerWing = remember { Path() }
    val foldPath = remember { Path() }
    val strokes = remember { StrokeCache() }

    val hubLabelStyle = remember(tokens.onPrimaryContainer) {
        TextStyle(
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = tokens.onPrimaryContainer,
            letterSpacing = 0.6.sp
        )
    }

    Canvas(modifier = modifier.aspectRatio(320f / 220f)) {
        withViewBox(320f, 220f) { scale ->
            strokes.sync(scale)
            val phaseRad = t * 2f * PI.toFloat()

            // Soft ambient radial glow behind the network constellation
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.primaryContainer.copy(alpha = if (tokens.isDark) 0.42f else 0.56f),
                        Color.Transparent
                    ),
                    center = Offset(160f * scale, 112f * scale),
                    radius = 128f * scale
                ),
                radius = 128f * scale,
                center = Offset(160f * scale, 112f * scale)
            )

            // Subtle outer orbital web ring
            drawOval(
                color = tokens.outlineVariant.copy(alpha = 0.35f),
                topLeft = Offset(46f * scale, 34f * scale),
                size = Size(228f * scale, 152f * scale),
                style = strokes.strokeDashed
            )

            // 5 interconnected Duo / Squad user nodes in viewBox coordinates
            val n0 = Offset(90f * scale, 162f * scale)
            val n1 = Offset(58f * scale, 94f * scale)
            val n2 = Offset(160f * scale, 48f * scale)
            val n3 = Offset(262f * scale, 94f * scale)
            val n4 = Offset(230f * scale, 162f * scale)
            val centerHub = Offset(160f * scale, 114f * scale)

            // Background mesh / web chords connecting members across the squad
            val meshColor = tokens.outlineVariant.copy(alpha = 0.55f)
            drawLine(meshColor, n0, n3, strokeWidth = 1.25f * scale, cap = StrokeCap.Round)
            drawLine(meshColor, n1, n4, strokeWidth = 1.25f * scale, cap = StrokeCap.Round)
            drawLine(meshColor, n0, n2, strokeWidth = 1.15f * scale, cap = StrokeCap.Round)
            drawLine(meshColor, n2, n4, strokeWidth = 1.15f * scale, cap = StrokeCap.Round)
            drawLine(meshColor, n1, n3, strokeWidth = 1.15f * scale, cap = StrokeCap.Round)
            drawLine(tokens.primary.copy(alpha = 0.22f), n0, n4, strokeWidth = 1.25f * scale, cap = StrokeCap.Round)

            // Spoke lines linking every node through the central relay hub
            val spokeColor = tokens.primary.copy(alpha = 0.24f)
            drawLine(spokeColor, centerHub, n0, strokeWidth = 1.1f * scale)
            drawLine(spokeColor, centerHub, n1, strokeWidth = 1.1f * scale)
            drawLine(spokeColor, centerHub, n2, strokeWidth = 1.1f * scale)
            drawLine(spokeColor, centerHub, n3, strokeWidth = 1.1f * scale)
            drawLine(spokeColor, centerHub, n4, strokeWidth = 1.1f * scale)

            // Closed curved Bezier outer route linking all 5 users: n0 -> n1 -> n2 -> n3 -> n4 -> n0
            webPath.rewind()
            webPath.moveTo(n0.x, n0.y)
            webPath.quadraticTo(52f * scale, 138f * scale, n1.x, n1.y)
            webPath.quadraticTo(96f * scale, 48f * scale, n2.x, n2.y)
            webPath.quadraticTo(224f * scale, 48f * scale, n3.x, n3.y)
            webPath.quadraticTo(268f * scale, 138f * scale, n4.x, n4.y)
            webPath.quadraticTo(160f * scale, 198f * scale, n0.x, n0.y)
            webPath.close()

            drawPath(
                path = webPath,
                color = tokens.primary.copy(alpha = 0.30f),
                style = strokes.strokeBase
            )

            measure.setPath(webPath, false)
            val totalLen = measure.length
            val headDist = (t * totalLen).coerceIn(0f, totalLen)
            val trailLen = totalLen * 0.22f
            val tailDist = headDist - trailLen

            if (totalLen > 1f) {
                if (tailDist >= 0f) {
                    trailPath.rewind()
                    measure.getSegment(tailDist, headDist, trailPath, true)
                    drawPath(
                        path = trailPath,
                        color = tokens.primary.copy(alpha = 0.85f),
                        style = strokes.strokeDashed
                    )
                } else {
                    wrapTrailPath.rewind()
                    measure.getSegment(totalLen + tailDist, totalLen, wrapTrailPath, true)
                    drawPath(
                        path = wrapTrailPath,
                        color = tokens.primary.copy(alpha = 0.55f),
                        style = strokes.strokeDashed
                    )
                    trailPath.rewind()
                    measure.getSegment(0f, headDist.coerceAtLeast(1f), trailPath, true)
                    drawPath(
                        path = trailPath,
                        color = tokens.primary.copy(alpha = 0.85f),
                        style = strokes.strokeDashed
                    )
                }
            }

            // Secondary subtle signal pulse traveling back and forth across inner diagonal chord
            val pingProgress = (sin(phaseRad * 2f) * 0.5f + 0.5f)
            val pingX = lerpFloat(n1.x, n4.x, pingProgress)
            val pingY = lerpFloat(n1.y, n4.y, pingProgress)
            drawCircle(
                color = tokens.tertiary.copy(alpha = 0.32f),
                radius = 5.5f * scale,
                center = Offset(pingX, pingY)
            )
            drawCircle(
                color = tokens.tertiary,
                radius = 2.6f * scale,
                center = Offset(pingX, pingY)
            )

            // Draw the 5 Duo/Squad user avatar nodes with arrival ripple as the plane passes each node
            val nodes = arrayOf(n0, n1, n2, n3, n4)
            val accents = arrayOf(tokens.secondary, tokens.primary, tokens.tertiary, tokens.primary, tokens.secondary)
            for (i in nodes.indices) {
                val pt = nodes[i]
                val nodePhase = i / nodes.size.toFloat()
                val rawDiff = t - nodePhase
                val wrapped = when {
                    rawDiff > 0.5f -> rawDiff - 1f
                    rawDiff < -0.5f -> rawDiff + 1f
                    else -> rawDiff
                }
                val isLit = kotlin.math.abs(wrapped) < 0.08f
                val ripple = if (wrapped in 0f..0.14f) wrapped / 0.14f else -1f
                if (ripple >= 0f) {
                    val eased = RelayDoEasings.EmphasizedDecelerate.transform(ripple)
                    drawCircle(
                        color = accents[i].copy(alpha = (1f - eased) * 0.55f),
                        radius = lerpFloat(16f, 30f, eased) * scale,
                        center = pt,
                        style = strokes.strokeBase
                    )
                }

                val nodeRadius = (if (isLit) 17.5f else 15.5f) * scale
                drawCircle(tokens.surface, nodeRadius, pt)
                drawCircle(
                    color = accents[i].copy(alpha = if (isLit) 0.28f else 0.16f),
                    radius = nodeRadius - 2.6f * scale,
                    center = pt
                )
                drawCircle(
                    color = if (isLit) accents[i] else accents[i].copy(alpha = 0.78f),
                    radius = nodeRadius,
                    center = pt,
                    style = strokes.strokeBase
                )
                // User head + shoulders silhouette
                drawCircle(
                    color = accents[i],
                    radius = 3.6f * scale,
                    center = Offset(pt.x, pt.y - 2.8f * scale)
                )
                drawArc(
                    color = accents[i],
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(pt.x - 5.8f * scale, pt.y + 2.4f * scale),
                    size = Size(11.6f * scale, 7.2f * scale),
                    style = strokes.strokeBase
                )
            }

            // Central glassy Duo/Squad label pill resting quietly inside the web
            val pillFloat = sin(phaseRad * 2f) * 2.dp.toPx()
            val pillCenter = Offset(centerHub.x, centerHub.y + pillFloat)
            val pw = 86f
            val ph = 26f
            drawLiquidGlassCard(
                left = 160f - pw * 0.5f,
                top = (pillCenter.y / scale) - ph * 0.5f,
                width = pw,
                height = ph,
                radius = 13f,
                scale = scale,
                tokens = tokens,
                borderStroke = strokes.strokeBase,
                elevated = true,
                fillColor = tokens.surface
            )
            val hubMeasure = textMeasurer.measure("DUO • SQUAD", style = hubLabelStyle)
            drawText(
                textLayoutResult = hubMeasure,
                topLeft = Offset(
                    x = pillCenter.x - hubMeasure.size.width * 0.5f,
                    y = pillCenter.y - hubMeasure.size.height * 0.5f
                )
            )

            // RelayDo paper plane flying smoothly from user to user along the web route
            if (totalLen > 1f) {
                val pPos = measure.getPosition(headDist)
                val pTan = measure.getTangent(headDist)
                val angleDeg = (atan2(pTan.y, pTan.x) * 180f / PI).toFloat()
                val bankScale = 1f + sin(phaseRad * 5f) * 0.05f
                translate(left = pPos.x, top = pPos.y) {
                    scale(scale = bankScale, pivot = Offset.Zero) {
                        rotate(degrees = angleDeg, pivot = Offset.Zero) {
                            drawRelayPaperPlane(
                                planeSize = 30f,
                                scale = scale,
                                tokens = tokens,
                                upperWingPath = upperWing,
                                lowerWingPath = lowerWing,
                                foldPath = foldPath,
                                outlineStroke = strokes.strokeThin
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lottie-style animated Activity empty state matching [EmptyInboxCaughtUp]'s editorial family:
 * rotating gears, swaying botanical fronds, expanding radar rings around a gently swinging bell,
 * theme-adaptive framed status card, and pulsing "Synced" callout badge.
 *
 * ViewBox: 320x220
 */
@Composable
fun EmptyActivityQuiet(
    title: String = "No Alerts Yet",
    badgeText: String = "Synced",
    modifier: Modifier = Modifier,
    tokens: RelayDoMotionTokens = rememberRelayDoMotionTokens()
) {
    val cycle = rememberMotionLoop(durationMs = 5200, label = "activity_quiet_lottie")
    val textMeasurer = rememberTextMeasurer()

    val gearPath = remember { Path() }
    val leafPath = remember { Path() }
    val bellPath = remember { Path() }
    val strokes = remember { StrokeCache() }

    val primaryHeadlineStyle = remember(tokens.onSurface) {
        TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = tokens.onSurface)
    }
    val subHeadlineStyle = remember(tokens.primary) {
        TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = tokens.primary)
    }
    val badgeStyle = remember(tokens.onPrimary) {
        TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = tokens.onPrimary)
    }

    Canvas(modifier = modifier.aspectRatio(320f / 220f)) {
        withViewBox(320f, 220f) { scale ->
            strokes.sync(scale)
            val phaseRad = cycle * 2f * PI.toFloat()
            val sway = sin(phaseRad)
            val slowSway = sin(phaseRad * 2f)
            val floatPx = sway * 2.5.dp.toPx()
            val bgHole = if (tokens.isDark) tokens.surface else tokens.surfaceVariant

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.primaryContainer.copy(alpha = if (tokens.isDark) 0.40f else 0.54f),
                        Color.Transparent
                    ),
                    center = Offset(160f * scale, 114f * scale),
                    radius = 122f * scale
                ),
                radius = 122f * scale,
                center = Offset(160f * scale, 114f * scale)
            )

            drawVectorGear(Offset(96f * scale, 54f * scale), 14f * scale, 8, cycle * 360f, tokens.onSurfaceVariant.copy(alpha = 0.20f), bgHole, gearPath)
            drawVectorGear(Offset(226f * scale, 54f * scale), 12f * scale, 7, -cycle * 360f * 1.15f, tokens.secondary.copy(alpha = 0.22f), bgHole, gearPath)

            drawBotanicalLeaf(Offset(70f * scale, 174f * scale), 86f * scale, 22f * scale, -32f + sway * 3.5f, tokens.primary.copy(alpha = 0.78f), tokens.surface.copy(alpha = 0.35f), leafPath, strokes.strokeThin)
            drawBotanicalLeaf(Offset(66f * scale, 174f * scale), 58f * scale, 16f * scale, -56f + slowSway * 3f, tokens.tertiary.copy(alpha = 0.52f), tokens.surface.copy(alpha = 0.30f), leafPath, strokes.strokeThin)
            drawBotanicalLeaf(Offset(250f * scale, 174f * scale), 80f * scale, 20f * scale, 30f - sway * 3.4f, tokens.primary.copy(alpha = 0.70f), tokens.surface.copy(alpha = 0.35f), leafPath, strokes.strokeThin)

            drawLine(tokens.outlineVariant, Offset(46f * scale, 176f * scale), Offset(274f * scale, 176f * scale), 2.0f * scale, StrokeCap.Round)

            val frameX = 68f
            val frameY = 74f
            val frameW = 176f
            val frameH = 98f
            drawLiquidGlassCard(frameX, frameY, frameW, frameH, 16f, scale, tokens, strokes.strokeBold, elevated = true, fillColor = tokens.surface)
            val inset = 8f
            drawRoundRect(
                color = tokens.primaryContainer.copy(alpha = if (tokens.isDark) 0.22f else 0.34f),
                topLeft = Offset((frameX + inset) * scale, (frameY + inset) * scale),
                size = Size((frameW - inset * 2) * scale, (frameH - inset * 2) * scale),
                cornerRadius = CornerRadius(10f * scale, 10f * scale)
            )

            // Radar rings radiating behind softly swaying bell
            val bellCenter = Offset((frameX + 38f) * scale, (frameY + 49f) * scale)
            for (ring in 0..1) {
                val prog = (cycle * 2f + ring * 0.5f) % 1f
                drawCircle(
                    color = tokens.primary.copy(alpha = (1f - prog) * 0.38f),
                    radius = lerpFloat(14f, 30f, prog) * scale,
                    center = bellCenter,
                    style = strokes.strokeThin
                )
            }
            drawCircle(tokens.primary.copy(alpha = 0.16f), 17f * scale, bellCenter)
            val bellSwing = sin(phaseRad * 3f) * 9f
            rotate(degrees = bellSwing, pivot = Offset(bellCenter.x, bellCenter.y - 10f * scale)) {
                bellPath.rewind()
                bellPath.moveTo(bellCenter.x - 9f * scale, bellCenter.y + 6f * scale)
                bellPath.lineTo(bellCenter.x - 7f * scale, bellCenter.y - 4f * scale)
                bellPath.quadraticTo(bellCenter.x, bellCenter.y - 14f * scale, bellCenter.x + 7f * scale, bellCenter.y - 4f * scale)
                bellPath.lineTo(bellCenter.x + 9f * scale, bellCenter.y + 6f * scale)
                bellPath.close()
                drawPath(bellPath, color = tokens.primary)
                drawCircle(tokens.primary, 2.3f * scale, Offset(bellCenter.x, bellCenter.y - 10f * scale))
                drawCircle(tokens.secondary, 2.5f * scale, Offset(bellCenter.x + sway * 1.4f * scale, bellCenter.y + 8.2f * scale))
            }

            // Embedded status text
            val textX = (frameX + 68f) * scale
            val titleMeasure = textMeasurer.measure(title, style = primaryHeadlineStyle)
            drawText(titleMeasure, topLeft = Offset(textX, (frameY + 32f) * scale - titleMeasure.size.height * 0.5f))
            val subMeasure = textMeasurer.measure("Updates appear here", style = subHeadlineStyle)
            drawText(subMeasure, topLeft = Offset(textX, (frameY + 58f) * scale - subMeasure.size.height * 0.5f))

            // Right-side pulsing "Synced" badge
            val badgeScale = 1f + sin(phaseRad * 2f) * 0.045f
            val badgeCenter = Offset(256f * scale, 114f * scale - floatPx * 0.45f)
            scale(scale = badgeScale, pivot = badgeCenter) {
                val bw = 58f * scale
                val bh = 24f * scale
                drawRoundRect(
                    color = tokens.primary,
                    topLeft = Offset(badgeCenter.x - bw * 0.5f, badgeCenter.y - bh * 0.5f),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(12f * scale, 12f * scale)
                )
                val badgeLayout = textMeasurer.measure(badgeText, style = badgeStyle)
                drawText(
                    badgeLayout,
                    topLeft = Offset(
                        badgeCenter.x - badgeLayout.size.width * 0.5f,
                        badgeCenter.y - badgeLayout.size.height * 0.5f
                    )
                )
            }

            drawCircle(tokens.tertiary.copy(alpha = 0.35f + 0.35f * (sway * 0.5f + 0.5f)), 3.0f * scale, Offset(158f * scale, (44f + sway * 3.5f) * scale))
            drawCircle(tokens.secondary.copy(alpha = 0.35f + 0.35f * (-sway * 0.5f + 0.5f)), 2.5f * scale, Offset(268f * scale, (78f - sway * 3f) * scale))
        }
    }
}

/**
 * Lottie-style animated History empty state matching [EmptyInboxCaughtUp]'s editorial family:
 * rotating gears, swaying fronds, glassy status card with rotating clock dial, dynamic copy,
 * and pulsing "Ready" badge.
 *
 * ViewBox: 320x220
 */
@Composable
fun EmptyHistoryClean(
    title: String = "No History Yet",
    badgeText: String = "Ready",
    modifier: Modifier = Modifier,
    tokens: RelayDoMotionTokens = rememberRelayDoMotionTokens()
) {
    val cycle = rememberMotionLoop(durationMs = 5600, label = "history_clean_lottie")
    val textMeasurer = rememberTextMeasurer()

    val gearPath = remember { Path() }
    val leafPath = remember { Path() }
    val strokes = remember { StrokeCache() }

    val primaryHeadlineStyle = remember(tokens.onSurface) {
        TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = tokens.onSurface)
    }
    val subHeadlineStyle = remember(tokens.primary) {
        TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = tokens.primary)
    }
    val badgeStyle = remember(tokens.onPrimary) {
        TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = tokens.onPrimary)
    }

    Canvas(modifier = modifier.aspectRatio(320f / 220f)) {
        withViewBox(320f, 220f) { scale ->
            strokes.sync(scale)
            val phaseRad = cycle * 2f * PI.toFloat()
            val sway = sin(phaseRad)
            val slowSway = sin(phaseRad * 2f)
            val floatPx = sway * 2.5.dp.toPx()
            val bgHole = if (tokens.isDark) tokens.surface else tokens.surfaceVariant

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.primaryContainer.copy(alpha = if (tokens.isDark) 0.38f else 0.52f),
                        Color.Transparent
                    ),
                    center = Offset(160f * scale, 114f * scale),
                    radius = 122f * scale
                ),
                radius = 122f * scale,
                center = Offset(160f * scale, 114f * scale)
            )

            drawVectorGear(Offset(96f * scale, 52f * scale), 15f * scale, 8, -cycle * 360f, tokens.onSurfaceVariant.copy(alpha = 0.20f), bgHole, gearPath)
            drawVectorGear(Offset(124f * scale, 40f * scale), 10f * scale, 6, cycle * 360f * 1.33f, tokens.tertiary.copy(alpha = 0.22f), bgHole, gearPath)

            drawBotanicalLeaf(Offset(70f * scale, 174f * scale), 82f * scale, 22f * scale, -30f + sway * 3.4f, tokens.primary.copy(alpha = 0.78f), tokens.surface.copy(alpha = 0.35f), leafPath, strokes.strokeThin)
            drawBotanicalLeaf(Offset(250f * scale, 174f * scale), 86f * scale, 22f * scale, 32f - sway * 3.6f, tokens.primary.copy(alpha = 0.72f), tokens.surface.copy(alpha = 0.35f), leafPath, strokes.strokeThin)
            drawBotanicalLeaf(Offset(254f * scale, 174f * scale), 56f * scale, 16f * scale, 56f - slowSway * 2.8f, tokens.secondary.copy(alpha = 0.45f), tokens.surface.copy(alpha = 0.28f), leafPath, strokes.strokeThin)

            drawLine(tokens.outlineVariant, Offset(46f * scale, 176f * scale), Offset(274f * scale, 176f * scale), 2.0f * scale, StrokeCap.Round)

            val frameX = 68f
            val frameY = 74f
            val frameW = 176f
            val frameH = 98f
            drawLiquidGlassCard(frameX, frameY, frameW, frameH, 16f, scale, tokens, strokes.strokeBold, elevated = true, fillColor = tokens.surface)
            val inset = 8f
            drawRoundRect(
                color = tokens.primaryContainer.copy(alpha = if (tokens.isDark) 0.22f else 0.34f),
                topLeft = Offset((frameX + inset) * scale, (frameY + inset) * scale),
                size = Size((frameW - inset * 2) * scale, (frameH - inset * 2) * scale),
                cornerRadius = CornerRadius(10f * scale, 10f * scale)
            )

            // Animated circular clock dial with rotating hands + sweep arc
            val clockCenter = Offset((frameX + 38f) * scale, (frameY + 49f) * scale)
            val clockR = 18f * scale
            drawCircle(tokens.surface, clockR, clockCenter)
            drawCircle(tokens.primary.copy(alpha = 0.25f), clockR, clockCenter, style = strokes.strokeBase)
            drawArc(
                color = tokens.primary,
                startAngle = -90f,
                sweepAngle = cycle * 360f,
                useCenter = false,
                topLeft = Offset(clockCenter.x - clockR, clockCenter.y - clockR),
                size = Size(clockR * 2, clockR * 2),
                style = Stroke(width = 2.6f * scale, cap = StrokeCap.Round)
            )
            // Hour hand
            val hourRad = (cycle * 2f * PI).toFloat() - PI.toFloat() * 0.5f
            drawLine(
                color = tokens.onSurface,
                start = clockCenter,
                end = Offset(clockCenter.x + cos(hourRad) * 8f * scale, clockCenter.y + sin(hourRad) * 8f * scale),
                strokeWidth = 2.2f * scale,
                cap = StrokeCap.Round
            )
            // Minute hand
            val minRad = (cycle * 6f * PI).toFloat() - PI.toFloat() * 0.5f
            drawLine(
                color = tokens.primary,
                start = clockCenter,
                end = Offset(clockCenter.x + cos(minRad) * 11.5f * scale, clockCenter.y + sin(minRad) * 11.5f * scale),
                strokeWidth = 1.8f * scale,
                cap = StrokeCap.Round
            )
            drawCircle(tokens.secondary, 2.4f * scale, clockCenter)

            val textX = (frameX + 66f) * scale
            val titleMeasure = textMeasurer.measure(title, style = primaryHeadlineStyle)
            drawText(titleMeasure, topLeft = Offset(textX, (frameY + 32f) * scale - titleMeasure.size.height * 0.5f))
            val subMeasure = textMeasurer.measure("Timestamps tracked", style = subHeadlineStyle)
            drawText(subMeasure, topLeft = Offset(textX, (frameY + 58f) * scale - subMeasure.size.height * 0.5f))

            val badgeScale = 1f + sin(phaseRad * 2f) * 0.045f
            val badgeCenter = Offset(256f * scale, 114f * scale - floatPx * 0.45f)
            scale(scale = badgeScale, pivot = badgeCenter) {
                val bw = 54f * scale
                val bh = 24f * scale
                drawRoundRect(
                    color = tokens.primary,
                    topLeft = Offset(badgeCenter.x - bw * 0.5f, badgeCenter.y - bh * 0.5f),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(12f * scale, 12f * scale)
                )
                val badgeLayout = textMeasurer.measure(badgeText, style = badgeStyle)
                drawText(
                    badgeLayout,
                    topLeft = Offset(
                        badgeCenter.x - badgeLayout.size.width * 0.5f,
                        badgeCenter.y - badgeLayout.size.height * 0.5f
                    )
                )
            }

            drawCircle(tokens.tertiary.copy(alpha = 0.35f + 0.35f * (sway * 0.5f + 0.5f)), 3.0f * scale, Offset(196f * scale, (46f + sway * 3.5f) * scale))
            drawCircle(tokens.secondary.copy(alpha = 0.35f + 0.35f * (-sway * 0.5f + 0.5f)), 2.5f * scale, Offset(62f * scale, (78f - sway * 3f) * scale))
        }
    }
}

@Composable
fun GuideAssign(
    modifier: Modifier = Modifier,
    tokens: RelayDoMotionTokens = rememberRelayDoMotionTokens()
) {
    val t = rememberMotionLoop(durationMs = 4000, label = "guide_assign")
    val launchPath = remember { Path() }
    val launchMeasure = remember { PathMeasure() }
    val launchSegment = remember { Path() }
    val upperWing = remember { Path() }
    val lowerWing = remember { Path() }
    val foldPath = remember { Path() }
    val strokes = remember { StrokeCache() }

    Canvas(modifier = modifier.aspectRatio(320f / 200f)) {
        withViewBox(320f, 200f) { scale ->
            strokes.sync(scale)
            val chipSelected = if (t in 0.14f..0.92f) 1f else 0f
            val chipPulse = segmentProgress(t, 0.10f, 0.28f)
            val glide = RelayDoEasings.EmphasizedStandard.transform(segmentProgress(t, 0.28f, 0.46f))
            val assignPulse = segmentProgress(t, 0.48f, 0.66f)
            val buttonPress = sin(segmentProgress(t, 0.48f, 0.60f) * PI).toFloat()
            val planeFlight = RelayDoEasings.EmphasizedDecelerate.transform(segmentProgress(t, 0.56f, 0.86f))
            val pointerVisible = (1f - segmentProgress(t, 0.66f, 0.76f)) * segmentProgress(t, 0.02f, 0.08f)

            drawRoundRect(
                color = tokens.surfaceVariant.copy(alpha = 0.45f),
                topLeft = Offset(16f * scale, 16f * scale),
                size = Size(288f * scale, 168f * scale),
                cornerRadius = CornerRadius(24f * scale, 24f * scale)
            )
            drawLiquidGlassCard(36f, 34f, 190f, 132f, 18f, scale, tokens, strokes.strokeBase, elevated = true, fillColor = tokens.surface)
            drawRoundRect(tokens.onSurface.copy(alpha = 0.80f), Offset(52f * scale, 52f * scale), Size(96f * scale, 7f * scale), CornerRadius(3.5f * scale))
            drawRoundRect(tokens.onSurfaceVariant.copy(alpha = 0.45f), Offset(52f * scale, 65f * scale), Size(68f * scale, 5f * scale), CornerRadius(2.5f * scale))

            val chipY = 84f
            drawRoundRect(tokens.surfaceVariant, Offset(52f * scale, chipY * scale), Size(44f * scale, 22f * scale), CornerRadius(11f * scale))
            drawCircle(tokens.secondary.copy(alpha = 0.6f), 3.5f * scale, Offset(64f * scale, (chipY + 11f) * scale))
            drawRoundRect(tokens.onSurfaceVariant.copy(alpha = 0.55f), Offset(72f * scale, (chipY + 9f) * scale), Size(16f * scale, 4f * scale), CornerRadius(2f * scale))

            drawRoundRect(tokens.surfaceVariant, Offset(102f * scale, chipY * scale), Size(44f * scale, 22f * scale), CornerRadius(11f * scale))
            drawCircle(tokens.primary.copy(alpha = 0.6f), 3.5f * scale, Offset(114f * scale, (chipY + 11f) * scale))
            drawRoundRect(tokens.onSurfaceVariant.copy(alpha = 0.55f), Offset(122f * scale, (chipY + 9f) * scale), Size(16f * scale, 4f * scale), CornerRadius(2f * scale))

            val highFill = if (chipSelected > 0.5f) tokens.primaryContainer else tokens.surfaceVariant
            drawRoundRect(highFill, Offset(152f * scale, chipY * scale), Size(56f * scale, 22f * scale), CornerRadius(11f * scale))
            if (chipSelected > 0.5f) {
                drawRoundRect(tokens.primary, Offset(152f * scale, chipY * scale), Size(56f * scale, 22f * scale), CornerRadius(11f * scale), style = strokes.strokeBase)
            }
            drawCircle(tokens.tertiary, 4f * scale, Offset(164f * scale, (chipY + 11f) * scale))
            drawRoundRect(
                if (chipSelected > 0.5f) tokens.onPrimaryContainer else tokens.onSurfaceVariant,
                Offset(173f * scale, (chipY + 9f) * scale),
                Size(24f * scale, 4f * scale),
                CornerRadius(2f * scale)
            )

            val btnScale = 1f - buttonPress * 0.06f
            val btnCenter = Offset(172f * scale, 140f * scale)
            scale(scale = btnScale, pivot = btnCenter) {
                drawRoundRect(tokens.primary, Offset(132f * scale, 126f * scale), Size(80f * scale, 28f * scale), CornerRadius(14f * scale))
                val plusX = 148f * scale
                val plusY = 140f * scale
                drawLine(tokens.onPrimary, Offset(plusX - 4f * scale, plusY), Offset(plusX + 4f * scale, plusY), 2f * scale, StrokeCap.Round)
                drawLine(tokens.onPrimary, Offset(plusX, plusY - 4f * scale), Offset(plusX, plusY + 4f * scale), 2f * scale, StrokeCap.Round)
                drawRoundRect(tokens.onPrimary, Offset(158f * scale, 137.5f * scale), Size(40f * scale, 5f * scale), CornerRadius(2.5f * scale))
            }

            val recipientCenter = Offset(274f * scale, 74f * scale)
            drawCircle(if (planeFlight > 0.85f) tokens.primaryContainer else tokens.surface, 20f * scale, recipientCenter)
            drawCircle(if (planeFlight > 0.85f) tokens.primary else tokens.outlineVariant, 20f * scale, recipientCenter, style = strokes.strokeBase)
            drawCircle(tokens.onSurfaceVariant, 4.5f * scale, Offset(recipientCenter.x, recipientCenter.y - 3.5f * scale))
            drawArc(
                color = tokens.onSurfaceVariant,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(recipientCenter.x - 7.5f * scale, recipientCenter.y + 3f * scale),
                size = Size(15f * scale, 9f * scale),
                style = strokes.strokeBase
            )

            launchPath.rewind()
            launchPath.moveTo(214f * scale, 138f * scale)
            launchPath.quadraticTo(254f * scale, 132f * scale, 268f * scale, 98f * scale)
            launchMeasure.setPath(launchPath, false)

            if (planeFlight > 0.02f) {
                val segEnd = (planeFlight * launchMeasure.length).coerceAtLeast(1f)
                launchSegment.rewind()
                launchMeasure.getSegment(0f, segEnd, launchSegment, true)
                drawPath(path = launchSegment, color = tokens.secondary.copy(alpha = 0.65f), style = strokes.strokeDashed)
                val pPos = launchMeasure.getPosition(segEnd)
                val pTan = launchMeasure.getTangent(segEnd)
                val angle = (atan2(pTan.y, pTan.x) * 180f / PI).toFloat()
                val planeAlpha = 1f - segmentProgress(planeFlight, 0.85f, 1f)
                translate(left = pPos.x, top = pPos.y) {
                    rotate(degrees = angle, pivot = Offset.Zero) {
                        drawRelayPaperPlane(24f, scale, tokens, upperWing, lowerWing, foldPath, strokes.strokeThin, planeAlpha)
                    }
                }
            }

            drawTouchRipple(
                centerX = lerpFloat(180f, 172f, glide),
                centerY = lerpFloat(95f, 140f, glide),
                pulseProgress = if (glide < 0.1f) chipPulse else assignPulse,
                scale = scale,
                tokens = tokens,
                stroke = strokes.strokeBase,
                visibleAlpha = pointerVisible
            )
        }
    }
}

@Composable
fun GuideSwipeClear(
    modifier: Modifier = Modifier,
    tokens: RelayDoMotionTokens = rememberRelayDoMotionTokens()
) {
    val t = rememberMotionLoop(durationMs = 3600, label = "guide_swipe_clear")
    val checkPath = remember { Path() }
    val arrowPath = remember { Path() }
    val strokes = remember { StrokeCache() }

    Canvas(modifier = modifier.aspectRatio(320f / 200f)) {
        withViewBox(320f, 200f) { scale ->
            strokes.sync(scale)
            val engagePulse = segmentProgress(t, 0.08f, 0.24f)
            val swipe = RelayDoEasings.EmphasizedStandard.transform(segmentProgress(t, 0.22f, 0.60f))
            val cardFade = 1f - segmentProgress(t, 0.54f, 0.68f)
            val lowerLift = RelayDoEasings.EmphasizedDecelerate.transform(segmentProgress(t, 0.62f, 0.78f))
            val resetFade = 1f - segmentProgress(t, 0.88f, 0.98f)
            val pointerAlpha = segmentProgress(t, 0.04f, 0.12f) * (1f - segmentProgress(t, 0.56f, 0.66f))

            drawRoundRect(
                color = tokens.surfaceVariant.copy(alpha = 0.45f),
                topLeft = Offset(16f * scale, 16f * scale),
                size = Size(288f * scale, 168f * scale),
                cornerRadius = CornerRadius(24f * scale, 24f * scale)
            )
            clipRect(20f * scale, 20f * scale, 300f * scale, 180f * scale) {
                val cardX = 54f
                val cardW = 212f
                val cardH = 58f
                val topCardY = 40f
                val trayAlpha = (swipe * 1.4f).coerceIn(0f, 1f) * cardFade
                if (trayAlpha > 0.01f) {
                    drawRoundRect(
                        color = tokens.primaryContainer.copy(alpha = trayAlpha),
                        topLeft = Offset(cardX * scale, topCardY * scale),
                        size = Size(cardW * scale, cardH * scale),
                        cornerRadius = CornerRadius(16f * scale, 16f * scale)
                    )
                    val cx = (cardX + cardW - 28f) * scale
                    val cy = (topCardY + cardH * 0.5f) * scale
                    checkPath.rewind()
                    checkPath.moveTo(cx - 6f * scale, cy + 0.5f * scale)
                    checkPath.lineTo(cx - 1.5f * scale, cy + 5f * scale)
                    checkPath.lineTo(cx + 7f * scale, cy - 4.5f * scale)
                    drawPath(checkPath, tokens.onPrimaryContainer.copy(alpha = trayAlpha), style = strokes.strokeBold)
                }

                val curX = cardX - swipe * 186f
                if (cardFade > 0.01f) {
                    drawLiquidGlassCard(curX, topCardY, cardW, cardH, 16f, scale, tokens, strokes.strokeBase, elevated = swipe > 0.05f, fillColor = tokens.surface, alpha = cardFade)
                    drawCircle(tokens.primary.copy(alpha = 0.16f * cardFade), 14f * scale, Offset((curX + 26f) * scale, (topCardY + 29f) * scale))
                    drawCircle(tokens.primary.copy(alpha = cardFade), 5f * scale, Offset((curX + 26f) * scale, (topCardY + 29f) * scale))
                    drawRoundRect(tokens.onSurface.copy(alpha = 0.80f * cardFade), Offset((curX + 50f) * scale, (topCardY + 18f) * scale), Size(102f * scale, 6f * scale), CornerRadius(3f * scale))
                    drawRoundRect(tokens.onSurfaceVariant.copy(alpha = 0.50f * cardFade), Offset((curX + 50f) * scale, (topCardY + 32f) * scale), Size(72f * scale, 5f * scale), CornerRadius(2.5f * scale))
                }

                val lowerY = lerpFloat(110f, topCardY, lowerLift * resetFade)
                drawLiquidGlassCard(cardX, lowerY, cardW, cardH, 16f, scale, tokens, strokes.strokeThin, fillColor = tokens.surface.copy(alpha = 0.85f))
                drawCircle(tokens.secondary.copy(alpha = 0.20f), 14f * scale, Offset((cardX + 26f) * scale, (lowerY + 29f) * scale))
                drawCircle(tokens.secondary, 5f * scale, Offset((cardX + 26f) * scale, (lowerY + 29f) * scale))
                drawRoundRect(tokens.onSurface.copy(alpha = 0.65f), Offset((cardX + 50f) * scale, (lowerY + 18f) * scale), Size(88f * scale, 6f * scale), CornerRadius(3f * scale))
                drawRoundRect(tokens.onSurfaceVariant.copy(alpha = 0.42f), Offset((cardX + 50f) * scale, (lowerY + 32f) * scale), Size(60f * scale, 5f * scale), CornerRadius(2.5f * scale))

                if (pointerAlpha > 0.05f) {
                    val arrowX = lerpFloat(210f, 118f, swipe)
                    val arrowY = topCardY + 29f
                    drawLine(tokens.primary.copy(alpha = 0.72f * pointerAlpha), Offset((arrowX - 16f) * scale, arrowY * scale), Offset((arrowX - 42f) * scale, arrowY * scale), 2f * scale, StrokeCap.Round)
                    arrowPath.rewind()
                    arrowPath.moveTo((arrowX - 35f) * scale, (arrowY - 6f) * scale)
                    arrowPath.lineTo((arrowX - 43f) * scale, arrowY * scale)
                    arrowPath.lineTo((arrowX - 35f) * scale, (arrowY + 6f) * scale)
                    drawPath(arrowPath, tokens.primary.copy(alpha = 0.85f * pointerAlpha), style = strokes.strokeBase)
                    drawTouchRipple(arrowX, arrowY, engagePulse, scale, tokens, strokes.strokeBase, pointerAlpha)
                }
            }
        }
    }
}

private val QrMatrixDots = listOf(
    3 to 0, 4 to 0, 5 to 0,
    3 to 1, 5 to 1,
    0 to 3, 2 to 3, 4 to 3, 5 to 3,
    1 to 4, 3 to 4, 5 to 4,
    0 to 5, 2 to 5, 3 to 5, 5 to 5
)

@Composable
fun GuideQrJoin(
    modifier: Modifier = Modifier,
    tokens: RelayDoMotionTokens = rememberRelayDoMotionTokens()
) {
    val t = rememberMotionLoop(durationMs = 4200, label = "guide_qr_join")
    val bracketPath = remember { Path() }
    val arrowPath = remember { Path() }
    val checkPath = remember { Path() }
    val strokes = remember { StrokeCache() }

    Canvas(modifier = modifier.aspectRatio(320f / 200f)) {
        withViewBox(320f, 200f) { scale ->
            strokes.sync(scale)
            val scanSweep = segmentProgress(t, 0.06f, 0.46f)
            val scanActive = if (t in 0.06f..0.48f) 1f else 0f
            val connectProgress = RelayDoEasings.EmphasizedDecelerate.transform(segmentProgress(t, 0.46f, 0.64f))
            val connectedHold = if (t in 0.56f..0.90f) 1f else 0f
            val connectPulse = segmentProgress(t, 0.56f, 0.76f)

            drawRoundRect(
                color = tokens.surfaceVariant.copy(alpha = 0.45f),
                topLeft = Offset(16f * scale, 16f * scale),
                size = Size(288f * scale, 168f * scale),
                cornerRadius = CornerRadius(24f * scale, 24f * scale)
            )
            val qrCardX = 46f
            val qrCardY = 42f
            val qrCardSize = 116f
            drawLiquidGlassCard(qrCardX, qrCardY, qrCardSize, qrCardSize, 20f, scale, tokens, strokes.strokeBase, elevated = true, fillColor = tokens.surface)

            val gridOriginX = qrCardX + 20f
            val gridOriginY = qrCardY + 20f
            val cell = 12.6f
            drawRoundRect(tokens.onSurface, Offset(gridOriginX * scale, gridOriginY * scale), Size(26f * scale, 26f * scale), CornerRadius(5f * scale), style = strokes.strokeBold)
            drawRoundRect(tokens.primary, Offset((gridOriginX + 7f) * scale, (gridOriginY + 7f) * scale), Size(12f * scale, 12f * scale), CornerRadius(3f * scale))
            QrMatrixDots.forEach { (gx, gy) ->
                val isCenterAccent = (gx == 3 && gy == 3) || (gx == 4 && gy == 3)
                drawRoundRect(
                    color = if (isCenterAccent) tokens.primary else tokens.onSurface.copy(alpha = 0.85f),
                    topLeft = Offset((gridOriginX + gx * cell) * scale, (gridOriginY + gy * cell) * scale),
                    size = Size(8.4f * scale, 8.4f * scale),
                    cornerRadius = CornerRadius(2.2f * scale, 2.2f * scale)
                )
            }

            val bInset = 6f
            val bLen = 14f
            val bLeft = qrCardX - bInset
            val bRight = qrCardX + qrCardSize + bInset
            val bTop = qrCardY - bInset
            val bBottom = qrCardY + qrCardSize + bInset
            bracketPath.rewind()
            bracketPath.moveTo(bLeft * scale, (bTop + bLen) * scale); bracketPath.lineTo(bLeft * scale, bTop * scale); bracketPath.lineTo((bLeft + bLen) * scale, bTop * scale)
            bracketPath.moveTo((bRight - bLen) * scale, bTop * scale); bracketPath.lineTo(bRight * scale, bTop * scale); bracketPath.lineTo(bRight * scale, (bTop + bLen) * scale)
            bracketPath.moveTo(bLeft * scale, (bBottom - bLen) * scale); bracketPath.lineTo(bLeft * scale, bBottom * scale); bracketPath.lineTo((bLeft + bLen) * scale, bBottom * scale)
            bracketPath.moveTo((bRight - bLen) * scale, bBottom * scale); bracketPath.lineTo(bRight * scale, bBottom * scale); bracketPath.lineTo(bRight * scale, (bBottom - bLen) * scale)
            drawPath(bracketPath, if (connectedHold > 0.5f) tokens.tertiary else tokens.primary, style = strokes.strokeBold)

            if (scanActive > 0.5f) {
                val pingPong = if (scanSweep < 0.5f) scanSweep * 2f else (1f - scanSweep) * 2f
                val scanY = lerpFloat(qrCardY + 12f, qrCardY + qrCardSize - 12f, pingPong)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(tokens.primary.copy(alpha = 0f), tokens.primary.copy(alpha = 0.24f), tokens.primary.copy(alpha = 0f)),
                        startY = (scanY - 12f) * scale,
                        endY = (scanY + 12f) * scale
                    ),
                    topLeft = Offset((qrCardX + 6f) * scale, (scanY - 12f) * scale),
                    size = Size((qrCardSize - 12f) * scale, 24f * scale)
                )
                drawLine(tokens.primary, Offset((qrCardX + 8f) * scale, scanY * scale), Offset((qrCardX + qrCardSize - 8f) * scale, scanY * scale), 2f * scale, StrokeCap.Round)
            }

            val arrowStartX = 176f
            val arrowEndX = lerpFloat(176f, 212f, connectProgress)
            val arrowY = 100f
            drawLine(tokens.outlineVariant.copy(alpha = 0.6f), Offset(arrowStartX * scale, arrowY * scale), Offset(212f * scale, arrowY * scale), 1.85f * scale, StrokeCap.Round)
            if (connectProgress > 0.05f) {
                drawLine(tokens.primary, Offset(arrowStartX * scale, arrowY * scale), Offset(arrowEndX * scale, arrowY * scale), 2.2f * scale, StrokeCap.Round)
                if (connectProgress > 0.7f) {
                    arrowPath.rewind()
                    arrowPath.moveTo(205f * scale, (arrowY - 6f) * scale)
                    arrowPath.lineTo(213f * scale, arrowY * scale)
                    arrowPath.lineTo(205f * scale, (arrowY + 6f) * scale)
                    drawPath(arrowPath, tokens.primary, style = strokes.strokeBase)
                }
            }

            drawLiquidGlassCard(222f, 56f, 68f, 88f, 18f, scale, tokens, strokes.strokeBase, elevated = connectedHold > 0.5f, fillColor = tokens.surface)
            val av1 = Offset(246f * scale, 88f * scale)
            val av2 = Offset(266f * scale, 88f * scale)
            drawCircle(if (connectedHold > 0.5f) tokens.primaryContainer else tokens.surfaceVariant, 13f * scale, av1)
            drawCircle(tokens.primary, 13f * scale, av1, style = strokes.strokeBase)
            drawCircle(if (connectedHold > 0.5f) tokens.tertiary.copy(alpha = 0.24f) else tokens.surfaceVariant, 13f * scale, av2)
            drawCircle(tokens.tertiary, 13f * scale, av2, style = strokes.strokeBase)

            val statusY = 122f
            drawRoundRect(
                color = if (connectedHold > 0.5f) tokens.primary else tokens.surfaceVariant,
                topLeft = Offset(236f * scale, (statusY - 10f) * scale),
                size = Size(40f * scale, 20f * scale),
                cornerRadius = CornerRadius(10f * scale, 10f * scale)
            )
            if (connectedHold > 0.5f) {
                val cx = 256f * scale
                val cy = statusY * scale
                checkPath.rewind()
                checkPath.moveTo(cx - 4.5f * scale, cy + 0.5f * scale)
                checkPath.lineTo(cx - 1f * scale, cy + 4f * scale)
                checkPath.lineTo(cx + 5f * scale, cy - 3.5f * scale)
                drawPath(checkPath, tokens.onPrimary, style = strokes.strokeBase)
            } else {
                drawRoundRect(tokens.onSurfaceVariant.copy(alpha = 0.45f), Offset(244f * scale, (statusY - 2f) * scale), Size(24f * scale, 4f * scale), CornerRadius(2f * scale))
            }

            if (connectPulse > 0f && connectPulse < 1f) {
                val eased = RelayDoEasings.EmphasizedDecelerate.transform(connectPulse)
                drawCircle(tokens.primary.copy(alpha = (1f - eased) * 0.48f), lerpFloat(16f, 36f, eased) * scale, Offset(256f * scale, 100f * scale), style = strokes.strokeBase)
            }
        }
    }
}
