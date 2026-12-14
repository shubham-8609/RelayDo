package com.example.ui.screens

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.onGoogleSignInClicked
import com.example.ui.theme.RelayTypeTokens
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.sin

@Immutable
private data class LandingSlideSpec(
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val tags: List<String>
)

private val LANDING_SLIDES = listOf(
    LandingSlideSpec(
        eyebrow = "TEAMS & INVITE LINKS",
        title = "Duos & Squads in One Tap",
        subtitle = "Create a 2-person Duo or up to 12-person Squad and share a clickable HTTPS link that opens right into your team.",
        tags = listOf("Duos & Squads", "Clickable Join Links")
    ),
    LandingSlideSpec(
        eyebrow = "LOCKSCREEN & NUDGES",
        title = "Smart Deadlines & Live Alerts",
        subtitle = "Delegate with status-bar priority icons, quiet delivery, and custom repeating overdue nudges that ring even when locked.",
        tags = listOf("Priority Icons", "Persistent Overdue Nudges")
    ),
    LandingSlideSpec(
        eyebrow = "HAND-OFFS & STYLE",
        title = "Live Timestamps, Your Theme",
        subtitle = "Track exact finish times, propose new due dates, and switch effortlessly between M3 Expressive, MIUI, and Liquid Glass.",
        tags = listOf("Exact Timestamps", "M3 • MIUI • Liquid Glass")
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    pendingInviteCode: String?,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var autoChecking by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val pagerState = rememberPagerState(pageCount = { LANDING_SLIDES.size })

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                autoChecking = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                autoChecking = false
            },
            scope = scope
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.surface
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.22f)
                        )
                    )
                )
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            val horizontalPad = if (maxWidth >= 600.dp) 32.dp else 20.dp
            val isWide = maxWidth >= 600.dp

            Column(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = horizontalPad, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Top Brand Header + Skip Control
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_relaydo_icon_1797166096099),
                            contentDescription = "RelayDo emblem",
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Duo & Squad Task Relay",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = pagerState.currentPage < LANDING_SLIDES.lastIndex,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(180))
                    ) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage(LANDING_SLIDES.lastIndex)
                                }
                            },
                            modifier = Modifier.testTag("landing_skip_button")
                        ) {
                            Text(
                                text = "Skip",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2. 3-Slide Theme-Adaptive Illustrated HorizontalPager
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 2.dp),
                        pageSpacing = 16.dp,
                        beyondViewportPageCount = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("landing_feature_pager")
                    ) { page ->
                        val slide = LANDING_SLIDES[page]
                        LandingSlideCard(
                            pageIndex = page,
                            slide = slide,
                            isWide = isWide,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    // Smooth Material 3 depth & fade transition read strictly in draw phase
                                    val pageOffset = (
                                        (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                                    ).absoluteValue.coerceIn(0f, 1f)
                                    val scale = 0.94f + (1f - pageOffset) * 0.06f
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = 0.55f + (1f - pageOffset) * 0.45f
                                }
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Animated Spring Pill Page Indicators + Next Shortcut
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LANDING_SLIDES.indices.forEach { idx ->
                                val selected = pagerState.currentPage == idx
                                val dotWidth by animateDpAsState(
                                    targetValue = if (selected) 28.dp else 8.dp,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "landingDotWidth_$idx"
                                )
                                val dotColor by animateColorAsState(
                                    targetValue = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    animationSpec = tween(220),
                                    label = "landingDotColor_$idx"
                                )
                                Box(
                                    modifier = Modifier
                                        .height(8.dp)
                                        .width(dotWidth)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                        .clickable {
                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                        }
                                        .testTag("landing_indicator_$idx")
                                )
                            }
                        }

                        if (pagerState.currentPage < LANDING_SLIDES.lastIndex) {
                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .testTag("landing_next_button")
                            ) {
                                Text(
                                    text = "Next",
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Next slide",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "Ready to roll",
                                style = RelayTypeTokens.SectionEyebrow,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // 3. Bottom Pending Invite Banner + Error + Persistent Google Sign-In CTA
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!pendingInviteCode.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "Invite link ready ($pendingInviteCode) — sign in to join your team!",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = errorMessage != null, enter = fadeIn()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading || autoChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (autoChecking) "Checking session..." else "Signing in...",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.auth_continue_google),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LandingSlideCard(
    pageIndex: Int,
    slide: LandingSlideSpec,
    isWide: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Theme-adaptive Canvas illustration container
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (isWide) 380.dp else 340.dp)
                    .aspectRatio(1.48f)
            ) {
                LandingSlideVectorArtwork(
                    pageIndex = pageIndex,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Text(
                text = slide.eyebrow,
                style = RelayTypeTokens.SectionEyebrow,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            Text(
                text = slide.title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = slide.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                slide.tags.forEach { tag ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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

/**
 * Procedural vector artwork for the 3 pre-login slides, dynamically colored from
 * MaterialTheme.colorScheme so Light, Dark, AMOLED, and Dynamic wallpaper themes all match seamlessly.
 */
@Composable
private fun LandingSlideVectorArtwork(
    pageIndex: Int,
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
    val onSurface = scheme.onSurface
    val cardInk = if (isDark) Color(0xFFF6F7FB) else Color(0xFF1A1B22)

    val infinite = rememberInfiniteTransition(label = "landingSlideArt_$pageIndex")
    val pulseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "landingPulse_$pageIndex"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pulse = pulseState.value

        // Ambient soft theme glow blobs
        drawCircle(
            color = primary.copy(alpha = if (isDark) 0.16f else 0.12f),
            radius = w * 0.34f,
            center = Offset(w * 0.20f, h * 0.24f)
        )
        drawCircle(
            color = tertiary.copy(alpha = if (isDark) 0.14f else 0.10f),
            radius = w * 0.30f,
            center = Offset(w * 0.82f, h * 0.78f)
        )

        when (pageIndex) {
            0 -> drawSlideTeamsArtwork(w, h, pulse, primary, primaryContainer, secondary, tertiary, surfaceHigh, onSurface)
            1 -> drawSlideAlertsArtwork(w, h, pulse, primary, secondary, tertiary, error, surfaceHigh, cardInk)
            else -> drawSlideHandOffArtwork(w, h, pulse, primary, primaryContainer, secondary, tertiary, surfaceHigh, cardInk)
        }
    }
}

private fun DrawScope.drawSlideTeamsArtwork(
    w: Float,
    h: Float,
    pulse: Float,
    primary: Color,
    primaryContainer: Color,
    secondary: Color,
    tertiary: Color,
    surfaceHigh: Color,
    onSurface: Color
) {
    val floatDy = (pulse - 0.5f) * 8f

    // Connecting glowing link arcs between 3 teammates
    val left = Offset(w * 0.23f, h * 0.48f + floatDy * 0.6f)
    val center = Offset(w * 0.50f, h * 0.33f - floatDy)
    val right = Offset(w * 0.77f, h * 0.48f + floatDy * 0.6f)

    drawLine(primary.copy(alpha = 0.55f), left, center, strokeWidth = 7f, cap = StrokeCap.Round)
    drawLine(secondary.copy(alpha = 0.55f), center, right, strokeWidth = 7f, cap = StrokeCap.Round)
    drawLine(tertiary.copy(alpha = 0.35f), left, right, strokeWidth = 5f, cap = StrokeCap.Round)

    // Pulsing outer halo around lead node
    drawCircle(
        color = primary.copy(alpha = 0.14f + pulse * 0.12f),
        radius = w * 0.12f + pulse * 8f,
        center = center
    )

    // 3 avatar medallions
    listOf(
        Triple(left, secondary, w * 0.085f),
        Triple(center, primary, w * 0.105f),
        Triple(right, tertiary, w * 0.085f)
    ).forEach { (pt, col, r) ->
        drawCircle(col.copy(alpha = 0.20f), radius = r + 7f, center = pt)
        drawCircle(col, radius = r, center = pt)
        // Minimal person silhouette
        drawCircle(Color.White, radius = r * 0.29f, center = Offset(pt.x, pt.y - r * 0.18f))
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(pt.x - r * 0.42f, pt.y + r * 0.18f),
            size = Size(r * 0.84f, r * 0.35f),
            cornerRadius = CornerRadius(r, r)
        )
    }

    // Bottom clickable invite-link capsule card
    val pillW = w * 0.72f
    val pillH = h * 0.21f
    val pillLeft = (w - pillW) / 2f
    val pillTop = h * 0.70f
    drawRoundRect(
        color = surfaceHigh,
        topLeft = Offset(pillLeft, pillTop),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
    )
    drawRoundRect(
        color = primary.copy(alpha = 0.40f),
        topLeft = Offset(pillLeft, pillTop),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
        style = Stroke(width = 2.5f)
    )
    // Link icon circle inside capsule
    val iconCenter = Offset(pillLeft + pillH * 0.55f, pillTop + pillH * 0.50f)
    drawCircle(primaryContainer, radius = pillH * 0.33f, center = iconCenter)
    drawCircle(primary, radius = pillH * 0.16f, center = iconCenter, style = Stroke(width = 4f))
    // Stylized URL bars
    drawRoundRect(
        color = onSurface.copy(alpha = 0.75f),
        topLeft = Offset(pillLeft + pillH * 1.05f, pillTop + pillH * 0.32f),
        size = Size(pillW * 0.46f, pillH * 0.16f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = primary.copy(alpha = 0.60f),
        topLeft = Offset(pillLeft + pillH * 1.05f, pillTop + pillH * 0.58f),
        size = Size(pillW * 0.28f, pillH * 0.13f),
        cornerRadius = CornerRadius(6f, 6f)
    )
}

private fun DrawScope.drawSlideAlertsArtwork(
    w: Float,
    h: Float,
    pulse: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    error: Color,
    surfaceHigh: Color,
    cardInk: Color
) {
    val floatDy = (pulse - 0.5f) * 6f

    // Stylized phone lockscreen notification cards stacked with depth
    val cardW = w * 0.68f
    val cardH = h * 0.30f
    val cardLeft = (w - cardW) / 2f
    val topCardY = h * 0.22f + floatDy

    // Back stacked quiet notification card
    drawRoundRect(
        color = surfaceHigh.copy(alpha = 0.62f),
        topLeft = Offset(cardLeft + w * 0.05f, topCardY + cardH * 0.85f),
        size = Size(cardW - w * 0.10f, cardH * 0.85f),
        cornerRadius = CornerRadius(24f, 24f)
    )

    // Front active lockscreen alert card
    drawRoundRect(
        color = surfaceHigh,
        topLeft = Offset(cardLeft, topCardY),
        size = Size(cardW, cardH),
        cornerRadius = CornerRadius(26f, 26f)
    )
    drawRoundRect(
        color = primary.copy(alpha = 0.45f),
        topLeft = Offset(cardLeft, topCardY),
        size = Size(cardW, cardH),
        cornerRadius = CornerRadius(26f, 26f),
        style = Stroke(width = 2.5f)
    )

    // Left priority accent bar
    drawRoundRect(
        color = error,
        topLeft = Offset(cardLeft + 12f, topCardY + 14f),
        size = Size(8f, cardH - 28f),
        cornerRadius = CornerRadius(6f, 6f)
    )

    // Pulsing bell medallion on left of alert card
    val bellCenter = Offset(cardLeft + cardH * 0.64f, topCardY + cardH * 0.50f)
    drawCircle(
        color = primary.copy(alpha = 0.16f + pulse * 0.14f),
        radius = cardH * 0.34f + pulse * 6f,
        center = bellCenter
    )
    drawCircle(primary, radius = cardH * 0.26f, center = bellCenter)
    // Lightning / priority glyph inside circle
    val bolt = Path().apply {
        moveTo(bellCenter.x + 2f, bellCenter.y - cardH * 0.14f)
        lineTo(bellCenter.x - cardH * 0.09f, bellCenter.y + 2f)
        lineTo(bellCenter.x + 1f, bellCenter.y + 2f)
        lineTo(bellCenter.x - 3f, bellCenter.y + cardH * 0.14f)
        lineTo(bellCenter.x + cardH * 0.09f, bellCenter.y - 2f)
        lineTo(bellCenter.x - 1f, bellCenter.y - 2f)
        close()
    }
    drawPath(bolt, color = Color.White)

    // Notification copy skeleton lines
    val textLeft = bellCenter.x + cardH * 0.42f
    drawRoundRect(
        color = cardInk.copy(alpha = 0.78f),
        topLeft = Offset(textLeft, topCardY + cardH * 0.27f),
        size = Size(cardW * 0.45f, cardH * 0.15f),
        cornerRadius = CornerRadius(8f, 8f)
    )
    drawRoundRect(
        color = cardInk.copy(alpha = 0.36f),
        topLeft = Offset(textLeft, topCardY + cardH * 0.55f),
        size = Size(cardW * 0.34f, cardH * 0.12f),
        cornerRadius = CornerRadius(8f, 8f)
    )

    // Floating overdue repeat-timer badge on upper right
    val badgeCenter = Offset(cardLeft + cardW - 10f, topCardY + 6f)
    drawCircle(tertiary, radius = w * 0.072f, center = badgeCenter)
    drawCircle(
        color = Color.White,
        radius = w * 0.042f,
        center = badgeCenter,
        style = Stroke(width = 3.5f)
    )
    drawLine(
        color = Color.White,
        start = badgeCenter,
        end = Offset(badgeCenter.x, badgeCenter.y - w * 0.025f),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.White,
        start = badgeCenter,
        end = Offset(badgeCenter.x + w * 0.022f, badgeCenter.y + w * 0.01f),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )

    // Bottom radar ripple rings
    val waveY = h * 0.80f
    for (i in 0..2) {
        val r = w * (0.04f + i * 0.032f)
        drawCircle(
            color = secondary.copy(alpha = (0.45f - i * 0.12f)),
            radius = r,
            center = Offset(w * 0.50f, waveY),
            style = Stroke(width = 3f)
        )
    }
    drawCircle(primary, radius = w * 0.022f, center = Offset(w * 0.50f, waveY))
}

private fun DrawScope.drawSlideHandOffArtwork(
    w: Float,
    h: Float,
    pulse: Float,
    primary: Color,
    primaryContainer: Color,
    secondary: Color,
    tertiary: Color,
    surfaceHigh: Color,
    cardInk: Color
) {
    val floatDy = (pulse - 0.5f) * 6f

    // Central sleek task hand-off card with completion badge
    val cardW = w * 0.66f
    val cardH = h * 0.44f
    val cardLeft = (w - cardW) / 2f
    val cardTop = h * 0.14f + floatDy

    drawRoundRect(
        color = surfaceHigh,
        topLeft = Offset(cardLeft, cardTop),
        size = Size(cardW, cardH),
        cornerRadius = CornerRadius(26f, 26f)
    )
    drawRoundRect(
        color = primary.copy(alpha = 0.35f),
        topLeft = Offset(cardLeft, cardTop),
        size = Size(cardW, cardH),
        cornerRadius = CornerRadius(26f, 26f),
        style = Stroke(width = 2.5f)
    )

    // Checkmark circle on left
    val checkCenter = Offset(cardLeft + cardW * 0.22f, cardTop + cardH * 0.50f)
    drawCircle(primary.copy(alpha = 0.18f), radius = cardH * 0.34f, center = checkCenter)
    drawCircle(primary, radius = cardH * 0.24f, center = checkCenter)
    val checkPath = Path().apply {
        moveTo(checkCenter.x - cardH * 0.10f, checkCenter.y)
        lineTo(checkCenter.x - cardH * 0.02f, checkCenter.y + cardH * 0.08f)
        lineTo(checkCenter.x + cardH * 0.11f, checkCenter.y - cardH * 0.08f)
    }
    drawPath(
        path = checkPath,
        color = Color.White,
        style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Task rows + timestamp chip
    val rx = cardLeft + cardW * 0.42f
    drawRoundRect(
        color = cardInk.copy(alpha = 0.78f),
        topLeft = Offset(rx, cardTop + cardH * 0.25f),
        size = Size(cardW * 0.46f, cardH * 0.14f),
        cornerRadius = CornerRadius(8f, 8f)
    )
    drawRoundRect(
        color = primaryContainer,
        topLeft = Offset(rx, cardTop + cardH * 0.52f),
        size = Size(cardW * 0.34f, cardH * 0.22f),
        cornerRadius = CornerRadius(14f, 14f)
    )

    // Floating Liquid Glass navigation capsule preview at bottom
    val navW = w * 0.76f
    val navH = h * 0.22f
    val navLeft = (w - navW) / 2f
    val navTop = h * 0.68f

    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(
                primary.copy(alpha = 0.24f),
                secondary.copy(alpha = 0.20f),
                tertiary.copy(alpha = 0.24f)
            )
        ),
        topLeft = Offset(navLeft, navTop),
        size = Size(navW, navH),
        cornerRadius = CornerRadius(navH / 2f, navH / 2f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.50f),
        topLeft = Offset(navLeft, navTop),
        size = Size(navW, navH),
        cornerRadius = CornerRadius(navH / 2f, navH / 2f),
        style = Stroke(width = 2.5f)
    )

    // Sliding refractive droplet pill inside the mini glass bar
    val dropletW = navW * 0.28f
    val dropletX = navLeft + 8f + (navW - dropletW - 16f) * (0.5f + 0.35f * sin(pulse * PI.toFloat()))
    drawRoundRect(
        color = primary.copy(alpha = 0.85f),
        topLeft = Offset(dropletX, navTop + 6f),
        size = Size(dropletW, navH - 12f),
        cornerRadius = CornerRadius((navH - 12f) / 2f, (navH - 12f) / 2f)
    )

    // Subtle decorative sparkle dots
    for (i in 0..3) {
        val cx = navLeft + navW * (0.16f + i * 0.225f)
        drawCircle(
            color = Color.White.copy(alpha = 0.72f),
            radius = 5.5f,
            center = Offset(cx, navTop + navH * 0.50f)
        )
    }
}
