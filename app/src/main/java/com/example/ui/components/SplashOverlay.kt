package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Restored original RelayDo splash choreography (1.3s active duration = previous 1.0s + 0.3s):
 * - Immediate frame-0 rounded-square launcher badge (zero blank flash) sliding in gently from left to center
 * - Relay baton wing glides forward with speed trail into the chevron pass glyph
 * - Expanding circular wave halo pulses outward on arrival at center
 * - Mint completion dot pops with spring overshoot as "RelayDo" reveals beneath
 */
@Composable
fun RelaySplashOverlay(
    onFinished: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(true) }

    val badgeOffsetX = remember { Animatable(-28f) }
    val badgeScale = remember { Animatable(0.84f) }
    val batonShift = remember { Animatable(-24f) }
    val arrowAlpha = remember { Animatable(0.32f) }
    val dotScale = remember { Animatable(0f) }
    val haloProgress = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleSlideY = remember { Animatable(16f) }

    // Pre-allocated Paths reused every frame for zero GC pressure during launch
    val leftWingPath = remember { Path() }
    val chevronPath = remember { Path() }

    LaunchedEffect(Unit) {
        launch {
            badgeOffsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            badgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.64f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            delay(130)
            launch {
                batonShift.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.70f,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            launch {
                arrowAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            }
        }
        // Release expanding center wave halo + mint completion dot pop once emblem reaches center
        launch {
            delay(360)
            launch {
                haloProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
            }
            dotScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.45f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        launch {
            delay(420)
            launch { titleAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
            launch { titleSlideY.animateTo(0f, tween(440, easing = FastOutSlowInEasing)) }
        }

        // 1300ms active choreography (+0.3s over prior 1000ms) followed by crisp exit
        delay(1300)
        visible = false
        delay(240)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(220)) + scaleOut(targetScale = 1.04f, animationSpec = tween(220)),
        modifier = modifier
    ) {
        val scheme = MaterialTheme.colorScheme
        val primary = scheme.primary
        val tertiary = scheme.tertiary
        val background = scheme.background
        val dotMint = Color(0xFFB7F7D8)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            primary.copy(alpha = 0.14f),
                            background,
                            tertiary.copy(alpha = 0.10f)
                        )
                    )
                )
                .testTag("relay_splash_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Canvas(modifier = Modifier.size(168.dp)) {
                    val scale = size.minDimension / 108f
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val hProg = haloProgress.value.coerceIn(0f, 1f)

                    // Expanding wave ring releasing from center
                    if (hProg > 0.01f) {
                        val outerR = (38f + 40f * hProg) * scale
                        val innerR = (34f + 24f * hProg) * scale
                        drawCircle(
                            color = primary.copy(alpha = (1f - hProg) * 0.34f),
                            radius = outerR,
                            center = center,
                            style = Stroke(width = (3.2f * (1f - hProg * 0.6f)) * scale)
                        )
                        drawCircle(
                            color = tertiary.copy(alpha = (1f - hProg) * 0.24f),
                            radius = innerR,
                            center = center
                        )
                    }

                    // Rounded-square RelayDo launcher icon arriving gently from left to center
                    withTransform({
                        translate(left = badgeOffsetX.value * scale, top = 0f)
                        scale(scaleX = badgeScale.value, scaleY = badgeScale.value, pivot = center)
                    }) {
                        val boxSize = 72f * scale
                        val boxTopLeft = Offset(center.x - boxSize * 0.5f, center.y - boxSize * 0.5f)
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(primary, tertiary),
                                start = boxTopLeft,
                                end = Offset(boxTopLeft.x + boxSize, boxTopLeft.y + boxSize)
                            ),
                            topLeft = boxTopLeft,
                            size = Size(boxSize, boxSize),
                            cornerRadius = CornerRadius(20f * scale, 20f * scale)
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.24f),
                            topLeft = Offset(31f * scale, 37f * scale),
                            size = Size(44f * scale, 34f * scale),
                            cornerRadius = CornerRadius(6f * scale, 6f * scale)
                        )

                        // Left Relay Baton Wing sliding forward into the forward arrow
                        withTransform({
                            translate(left = batonShift.value * scale * 0.65f, top = 0f)
                        }) {
                            val trail = (-batonShift.value / 24f).coerceIn(0f, 1f)
                            if (trail > 0.05f) {
                                drawLine(
                                    color = Color.White.copy(alpha = trail * 0.55f),
                                    start = Offset(18f * scale, 48.5f * scale),
                                    end = Offset(30f * scale, 48.5f * scale),
                                    strokeWidth = 3.2f * scale,
                                    cap = StrokeCap.Round
                                )
                            }
                            leftWingPath.rewind()
                            leftWingPath.moveTo(29f * scale, 38.1f * scale)
                            leftWingPath.lineTo(29f * scale, 59.0f * scale)
                            leftWingPath.cubicTo(29f * scale, 61.3f * scale, 31.5f * scale, 62.8f * scale, 33.5f * scale, 61.6f * scale)
                            leftWingPath.lineTo(44.5f * scale, 55.2f * scale)
                            leftWingPath.lineTo(44.5f * scale, 41.9f * scale)
                            leftWingPath.lineTo(33.5f * scale, 35.5f * scale)
                            leftWingPath.cubicTo(31.5f * scale, 34.3f * scale, 29f * scale, 35.8f * scale, 29f * scale, 38.1f * scale)
                            leftWingPath.close()
                            drawPath(leftWingPath, color = Color.White)
                        }

                        // Primary Forward Chevron Arrow
                        withTransform({
                            translate(left = -batonShift.value * scale * 0.25f, top = 0f)
                        }) {
                            chevronPath.rewind()
                            chevronPath.moveTo(50.5f * scale, 31f * scale)
                            chevronPath.lineTo(74.5f * scale, 45f * scale)
                            chevronPath.cubicTo(77.2f * scale, 46.6f * scale, 77.2f * scale, 50.5f * scale, 74.5f * scale, 52.1f * scale)
                            chevronPath.lineTo(50.5f * scale, 66.1f * scale)
                            chevronPath.cubicTo(47.8f * scale, 67.7f * scale, 44.5f * scale, 65.7f * scale, 44.5f * scale, 62.6f * scale)
                            chevronPath.lineTo(44.5f * scale, 34.5f * scale)
                            chevronPath.cubicTo(44.5f * scale, 31.4f * scale, 47.8f * scale, 29.4f * scale, 50.5f * scale, 31f * scale)
                            chevronPath.close()
                            drawPath(chevronPath, color = Color.White.copy(alpha = arrowAlpha.value))
                        }

                        // Mint Completion Dot pop with overshoot
                        val dScale = dotScale.value
                        if (dScale > 0.01f) {
                            val dotCenter = Offset(71.5f * scale, 72.5f * scale)
                            withTransform({
                                scale(scaleX = dScale, scaleY = dScale, pivot = dotCenter)
                            }) {
                                drawCircle(
                                    color = dotMint,
                                    radius = 6.5f * scale,
                                    center = dotCenter
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        alpha = titleAlpha.value
                        translationY = titleSlideY.value * density
                    }
                ) {
                    Text(
                        text = "RelayDo",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onBackground
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Pass tasks • Ring on time",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = primary
                    )
                }
            }
        }
    }
}
