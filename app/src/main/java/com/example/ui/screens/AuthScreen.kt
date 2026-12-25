package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.example.ui.components.RelayLoadingIndicator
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.network.AndroidConnectivityChecker
import com.example.ui.theme.RelayTypeTokens
import com.example.ui.theme.relaySuccessColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.absoluteValue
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
        eyebrow = "1 OF 6 • TEAMS & QR INVITES",
        title = "Duos & Squads in Seconds",
        subtitle = "Create a 2-person Duo or up to 20-member Squad. Invite teammates immediately with a scannable QR badge or 6-char team code — no links needed.",
        tags = listOf("Duos & Squads", "QR Badge & Scan")
    ),
    LandingSlideSpec(
        eyebrow = "2 OF 6 • SMART ASSIGNMENT",
        title = "Delegate with Clear Priority",
        subtitle = "Pick a teammate, tap urgency chips, choose a due time, and send. Try tapping priority chips above to preview how RelayDo highlights tasks.",
        tags = listOf("Interactive Preview", "Due Countdowns")
    ),
    LandingSlideSpec(
        eyebrow = "3 OF 6 • LIVE ALERTS & NUDGES",
        title = "Instant Alerts & Overdue Nudges",
        subtitle = "Every assignment rings with priority styling and live sync. Need a follow-up? Send a polite manual nudge with a built-in 1-minute cooldown.",
        tags = listOf("Priority Icons", "1-Min Nudge Guard")
    ),
    LandingSlideSpec(
        eyebrow = "4 OF 6 • CLOSE THE LOOP",
        title = "Complete or Request More Time",
        subtitle = "Finish tasks in one tap to send back exact completion timestamps, or tap +30m to ask for an extension (up to 2 requests if unchanged). Try it above!",
        tags = listOf("Exact Timestamps", "Up to 2 Extensions")
    ),
    LandingSlideSpec(
        eyebrow = "5 OF 6 • HOME SCREEN WIDGET",
        title = "Quick Pulse Right on Home",
        subtitle = "Keep Active, Overdue, and Done counters on your launcher and finish your next urgent task in one tap. Tap the check button above to test it live.",
        tags = listOf("Quick Pulse Widget", "One-Tap Complete")
    ),
    LandingSlideSpec(
        eyebrow = "6 OF 6 • THEMES & GESTURES",
        title = "Your Colors, Glass or Solid",
        subtitle = "Glide between tabs with the floating pill, swipe alerts to clear, and personalize Material 3, AMOLED, and Liquid Glass finishes. Try the swatches above!",
        tags = listOf("Scrub & Swipe", "M3 • Liquid Glass")
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    pendingInviteCode: String?,
    connectivityChecker: com.example.domain.repository.ConnectivityChecker? = null,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val ownedChecker = remember(context, connectivityChecker) {
        if (connectivityChecker == null) AndroidConnectivityChecker(context) else null
    }
    val resolvedChecker = connectivityChecker ?: ownedChecker!!
    androidx.compose.runtime.DisposableEffect(ownedChecker) {
        onDispose { ownedChecker?.unregister() }
    }
    val isOnline by resolvedChecker.isOnline.collectAsStateWithLifecycle()

    var isLoading by remember { mutableStateOf(false) }
    var autoChecking by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var slowConnectionMessage by remember { mutableStateOf<String?>(null) }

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
            scope = scope,
            connectivityChecker = resolvedChecker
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
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.24f)
                        )
                    )
                )
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            val horizontalPad = if (maxWidth >= 600.dp) 32.dp else 18.dp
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
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                contentDescription = "RelayDo emblem",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = 1.48f
                                        scaleY = 1.48f
                                    }
                            )
                        }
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
                            Text(text = "Skip", maxLines = 1, softWrap = false)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 2. 6-Slide Interactive & Theme-Adaptive Feature Showcase
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 2.dp),
                        pageSpacing = 14.dp,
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
                                    val pageOffset = (
                                        (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                                    ).absoluteValue.coerceIn(0f, 1f)
                                    val s = 0.94f + (1f - pageOffset) * 0.06f
                                    scaleX = s
                                    scaleY = s
                                    alpha = 0.56f + (1f - pageOffset) * 0.44f
                                }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Animated Spring Pill Page Indicators + Next Shortcut
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LANDING_SLIDES.indices.forEach { idx ->
                                val selected = pagerState.currentPage == idx
                                val dotWidth by animateDpAsState(
                                    targetValue = if (selected) 26.dp else 7.dp,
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
                                        .height(7.dp)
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
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("landing_next_button")
                            ) {
                                Text(text = "Next", maxLines = 1, softWrap = false)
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
                        .padding(top = 16.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    text = "Invite code ready ($pendingInviteCode) — sign in to join your team!",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = !isOnline, enter = fadeIn(), exit = fadeOut()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_offline_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WifiOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "No internet connection. Reconnect to sign in with Google.",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = slowConnectionMessage != null && isOnline && isLoading,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_slow_connection_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.HourglassTop,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = slowConnectionMessage.orEmpty(),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = errorMessage != null, enter = fadeIn(), exit = fadeOut()) {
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
                            if (!resolvedChecker.isCurrentlyConnected()) {
                                slowConnectionMessage = null
                                isLoading = false
                                errorMessage = "No internet connection. Connect to Wi-Fi or mobile data and try again."
                                return@Button
                            }
                            errorMessage = null
                            slowConnectionMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    slowConnectionMessage = null
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    slowConnectionMessage = null
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                    slowConnectionMessage = null
                                },
                                onSlowConnection = {
                                    slowConnectionMessage = "Internet connection is slow — still signing in…"
                                },
                                connectivityChecker = resolvedChecker
                            )
                        },
                        enabled = !isLoading && !autoChecking,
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
                            RelayLoadingIndicator(
                                size = 22.dp,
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
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (isWide) 400.dp else 360.dp)
                    .aspectRatio(1.48f)
            ) {
                when (pageIndex) {
                    0 -> LandingTeamsWebStage()
                    1 -> LandingAssignInteractiveStage()
                    2 -> LandingAlertsRadarStage()
                    3 -> LandingLoopInteractiveStage()
                    4 -> LandingWidgetInteractiveStage()
                    else -> LandingThemesInteractiveStage()
                }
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
 * Slide 1: Animated Duo/Squad constellation network web + scanning QR team badge.
 */
@Composable
private fun LandingTeamsWebStage() {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.4f
    val textMeasurer = rememberTextMeasurer()
    val inf = rememberInfiniteTransition(label = "landingTeamsWeb")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "teamsWebCycle"
    )

    val primary = scheme.primary
    val primaryContainer = scheme.primaryContainer
    val onPrimaryContainer = scheme.onPrimaryContainer
    val secondary = scheme.secondary
    val tertiary = scheme.tertiary
    val surfaceCard = scheme.surface
    val surfaceHigh = scheme.surfaceContainerHigh
    val onSurface = scheme.onSurface

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pulse = sin(t * 2f * PI).toFloat() * 0.5f + 0.5f

        drawCircle(primary.copy(alpha = if (isDark) 0.16f else 0.12f), w * 0.34f, Offset(w * 0.22f, h * 0.26f))
        drawCircle(tertiary.copy(alpha = if (isDark) 0.14f else 0.10f), w * 0.28f, Offset(w * 0.80f, h * 0.34f))

        val n0 = Offset(w * 0.20f, h * 0.44f + (pulse - 0.5f) * 6f)
        val n1 = Offset(w * 0.42f, h * 0.22f - (pulse - 0.5f) * 6f)
        val n2 = Offset(w * 0.64f, h * 0.28f + (pulse - 0.5f) * 4f)
        val n3 = Offset(w * 0.82f, h * 0.45f - (pulse - 0.5f) * 5f)
        val pts = listOf(n0, n1, n2, n3)

        // Network web chords
        drawLine(primary.copy(alpha = 0.48f), n0, n1, 5f, StrokeCap.Round)
        drawLine(secondary.copy(alpha = 0.48f), n1, n2, 5f, StrokeCap.Round)
        drawLine(tertiary.copy(alpha = 0.48f), n2, n3, 5f, StrokeCap.Round)
        drawLine(primary.copy(alpha = 0.26f), n0, n2, 3f, StrokeCap.Round)
        drawLine(secondary.copy(alpha = 0.26f), n1, n3, 3f, StrokeCap.Round)

        // Gliding relay dot jumping across the 3 edges
        val seg = (t * 3f).toInt().coerceIn(0, 2)
        val segT = (t * 3f) - seg
        val start = pts[seg]
        val end = pts[seg + 1]
        val rx = start.x + (end.x - start.x) * segT
        val ry = start.y + (end.y - start.y) * segT
        drawCircle(primary.copy(alpha = 0.28f), 14f, Offset(rx, ry))
        drawCircle(primary, 6.5f, Offset(rx, ry))

        // Avatar nodes
        val cols = listOf(secondary, primary, tertiary, primary)
        pts.forEachIndexed { idx, pt ->
            val r = if (idx == 1) w * 0.088f else w * 0.072f
            drawCircle(cols[idx].copy(alpha = 0.20f), r + 6f, pt)
            drawCircle(cols[idx], r, pt)
            drawCircle(Color.White, r * 0.29f, Offset(pt.x, pt.y - r * 0.16f))
            drawRoundRect(
                Color.White,
                Offset(pt.x - r * 0.42f, pt.y + r * 0.18f),
                Size(r * 0.84f, r * 0.34f),
                CornerRadius(r, r)
            )
        }

        // Bottom QR Badge Capsule with sweeping scan bar
        val pillW = w * 0.82f
        val pillH = h * 0.28f
        val pillLeft = (w - pillW) / 2f
        val pillTop = h * 0.63f
        drawRoundRect(surfaceHigh, Offset(pillLeft, pillTop), Size(pillW, pillH), CornerRadius(pillH / 2f, pillH / 2f))
        drawRoundRect(primary.copy(alpha = 0.42f), Offset(pillLeft, pillTop), Size(pillW, pillH), CornerRadius(pillH / 2f, pillH / 2f), style = Stroke(2.5f))

        val qrS = pillH * 0.72f
        val qrLeft = pillLeft + pillH * 0.22f
        val qrTop = pillTop + (pillH - qrS) / 2f
        drawRoundRect(surfaceCard, Offset(qrLeft, qrTop), Size(qrS, qrS), CornerRadius(8f, 8f))
        drawCircle(primary, qrS * 0.16f, Offset(qrLeft + qrS * 0.32f, qrTop + qrS * 0.32f))
        drawCircle(primary, qrS * 0.16f, Offset(qrLeft + qrS * 0.68f, qrTop + qrS * 0.32f))
        drawCircle(primary, qrS * 0.16f, Offset(qrLeft + qrS * 0.32f, qrTop + qrS * 0.68f))
        drawCircle(tertiary, qrS * 0.14f, Offset(qrLeft + qrS * 0.68f, qrTop + qrS * 0.68f))
        val scanY = qrTop + 4f + (qrS - 8f) * pulse
        drawLine(primary, Offset(qrLeft + 3f, scanY), Offset(qrLeft + qrS - 3f, scanY), 2.5f, StrokeCap.Round)

        val boldLabel = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = onSurface)
        val chipLabel = TextStyle(fontSize = 8.8.sp, fontWeight = FontWeight.Bold, color = onPrimaryContainer)
        drawLandingText(textMeasurer, "Launch Squad • K7M2XP", Offset(qrLeft + qrS + 14f, pillTop + pillH * 0.20f), boldLabel)
        drawRoundRect(primaryContainer, Offset(qrLeft + qrS + 14f, pillTop + pillH * 0.54f), Size(pillW * 0.56f, pillH * 0.30f), CornerRadius(10f, 10f))
        drawLandingText(textMeasurer, "Scan QR or enter 6-char code", Offset(qrLeft + qrS + 22f, pillTop + pillH * 0.58f), chipLabel)
    }
}

/**
 * Slide 2 (NEW & Interactive): Tap priority chips + Preview Send.
 */
@Composable
private fun LandingAssignInteractiveStage() {
    val scheme = MaterialTheme.colorScheme
    var selectedPriority by remember { mutableIntStateOf(1) }
    var sentPulse by remember { mutableStateOf(false) }
    val priorities = listOf(
        Triple("Low", relaySuccessColor(), "Due tomorrow"),
        Triple("High", scheme.primary, "Due in 2h"),
        Triple("Urgent", scheme.error, "Due in 30m")
    )

    LaunchedEffect(sentPulse) {
        if (sentPulse) {
            delay(1400L)
            sentPulse = false
        }
    }

    val (prioLabel, prioColor, dueLabel) = priorities[selectedPriority]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = scheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, prioColor.copy(alpha = 0.50f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Assign to Maya Chen", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                    Surface(color = scheme.surfaceContainerHigh, shape = CircleShape) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = prioColor, modifier = Modifier.size(11.dp))
                            Text(dueLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                        }
                    }
                }

                Text("Tap a priority to preview:", fontSize = 11.sp, color = scheme.onSurfaceVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    priorities.forEachIndexed { idx, (label, col, _) ->
                        val active = idx == selectedPriority
                        Surface(
                            color = if (active) col else scheme.surfaceContainerHigh,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { selectedPriority = idx }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else scheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = if (sentPulse) relaySuccessColor() else prioColor,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .clickable { sentPulse = true }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (sentPulse) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (sentPulse) "Sent ($prioLabel) • Alert delivered!" else "Send $prioLabel Task",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

/**
 * Slide 3: Upgraded Live Alerts & Persistent Nudges Radar Artwork.
 */
@Composable
private fun LandingAlertsRadarStage() {
    val scheme = MaterialTheme.colorScheme
    val inf = rememberInfiniteTransition(label = "landingAlerts")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = EaseInOutSine), RepeatMode.Restart),
        label = "alertRadarPulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.52f)
            for (i in 0..2) {
                val prog = (pulse + i * 0.33f) % 1f
                drawCircle(
                    color = scheme.primary.copy(alpha = (1f - prog) * 0.28f),
                    radius = size.minDimension * (0.18f + prog * 0.42f),
                    center = c,
                    style = Stroke(width = 3f)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = scheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.48f)),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(scheme.error)
                    )
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(scheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = scheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Review launch slides", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface, maxLines = 1)
                        Text("Due 5:00 PM • Instant lockscreen alert", fontSize = 11.sp, color = scheme.primary, maxLines = 1)
                    }
                }
            }

            Surface(
                color = scheme.surfaceContainerHigh,
                shape = CircleShape,
                border = BorderStroke(0.7.dp, scheme.outlineVariant)
            ) {
                Text(
                    text = "Manual nudge • 1-minute smart cooldown",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

/**
 * Slide 4 (NEW & Interactive): Complete or Request +30m Extension.
 */
@Composable
private fun LandingLoopInteractiveStage() {
    val scheme = MaterialTheme.colorScheme
    var completed by remember { mutableStateOf(false) }
    var extensionCount by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = scheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                1.dp,
                if (completed) relaySuccessColor().copy(alpha = 0.55f) else scheme.outlineVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Upload sprint deck",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = scheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = when {
                                completed -> "Completed 18m early • Timestamp sent"
                                extensionCount > 0 -> "Time request $extensionCount/2 sent to assigner"
                                else -> "Tap Complete or ask for +30m below"
                            },
                            fontSize = 11.sp,
                            color = if (completed) relaySuccessColor() else scheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    if (completed || extensionCount > 0) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Reset preview",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable {
                                    completed = false
                                    extensionCount = 0
                                }
                                .padding(2.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = if (completed) relaySuccessColor() else scheme.primary,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable { completed = !completed }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (completed) "Done!" else "Complete",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    val maxReached = extensionCount >= 2
                    Surface(
                        color = if (maxReached) scheme.surfaceContainerHigh else scheme.tertiaryContainer,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable(enabled = !completed && !maxReached) {
                                extensionCount += 1
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Outlined.EventRepeat,
                                contentDescription = null,
                                tint = if (maxReached) scheme.onSurfaceVariant else scheme.onTertiaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (maxReached) "Limit (2/2)" else "Ask +30m",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (maxReached) scheme.onSurfaceVariant else scheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Slide 5 (NEW & Interactive): Quick Pulse Home Screen Widget Preview.
 */
@Composable
private fun LandingWidgetInteractiveStage() {
    val scheme = MaterialTheme.colorScheme
    var doneTop by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = scheme.surface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.40f)),
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("RelayDo Quick Pulse", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                    Surface(
                        color = scheme.surfaceContainerHigh,
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { doneTop = false }
                    ) {
                        Text(
                            text = if (doneTop) "Reset" else "2 teams",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "Active" to (if (doneTop) "1" else "2"),
                        "Overdue" to "0",
                        "Done" to (if (doneTop) "7" else "6")
                    ).forEach { (lbl, value) ->
                        Surface(
                            color = scheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (lbl == "Active") scheme.primary else scheme.onSurface)
                                Text(lbl, fontSize = 11.sp, color = scheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                Surface(
                    color = if (doneTop) relaySuccessColor().copy(alpha = 0.14f) else scheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { doneTop = !doneTop }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (doneTop) relaySuccessColor() else scheme.error)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (doneTop) "Checked off from Home!" else "Send invoice PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = if (doneTop) "Tap Reset to try again" else "Tap check to complete in-place",
                                fontSize = 11.sp,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Toggle widget complete",
                            tint = if (doneTop) relaySuccessColor() else scheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Slide 6 (Interactive): Live Accent Swatch & Glass/Solid Nav Pill Showcase.
 */
@Composable
private fun LandingThemesInteractiveStage() {
    val scheme = MaterialTheme.colorScheme
    val swatches = listOf(scheme.primary, scheme.tertiary, Color(0xFF009688), Color(0xFFE91E63))
    var swatchIdx by remember { mutableIntStateOf(0) }
    var glassMode by remember { mutableStateOf(true) }
    val activeAccent by animateColorAsState(swatches[swatchIdx], label = "landingAccentSwatch")

    val inf = rememberInfiniteTransition(label = "landingNavSlide")
    val dropletPos by inf.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(2800, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "landingDroplet"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Accent swatches + Glass/Solid toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                swatches.forEachIndexed { idx, col ->
                    val selected = idx == swatchIdx
                    Box(
                        modifier = Modifier
                            .size(if (selected) 26.dp else 20.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(if (selected) 2.dp else 0.dp, scheme.onSurface, CircleShape)
                            .clickable { swatchIdx = idx }
                    )
                }
            }
            Surface(
                color = activeAccent.copy(alpha = 0.16f),
                shape = CircleShape,
                border = BorderStroke(0.8.dp, activeAccent.copy(alpha = 0.5f)),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { glassMode = !glassMode }
            ) {
                Text(
                    text = if (glassMode) "Glass Pill" else "Solid Bar",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = activeAccent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Mock preview card reacting to swatch color
        Surface(
            color = scheme.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.9.dp, activeAccent.copy(alpha = 0.40f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(activeAccent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = activeAccent, modifier = Modifier.size(16.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sprint review done", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
                    Text("Live theme adapts instantly", fontSize = 11.sp, color = scheme.onSurfaceVariant)
                }
            }
        }

        // Floating nav pill reacting to Glass vs Solid toggle and swatch color
        Surface(
            color = if (glassMode) scheme.surfaceContainerHigh.copy(alpha = 0.85f) else scheme.surface,
            shape = if (glassMode) CircleShape else RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.dp,
                if (glassMode) Color.White.copy(alpha = 0.55f) else scheme.outlineVariant
            ),
            shadowElevation = if (glassMode) 6.dp else 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            ) {
                val slotW = maxWidth / 4f
                Box(
                    modifier = Modifier
                        .graphicsLayer { translationX = dropletPos * slotW.toPx() }
                        .width(slotW)
                        .height(34.dp)
                        .clip(if (glassMode) CircleShape else RoundedCornerShape(10.dp))
                        .background(activeAccent.copy(alpha = 0.85f))
                )
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("Inbox", "Sent", "Teams", "Alerts").forEachIndexed { idx, lbl ->
                        val active = idx == dropletPos.toInt().coerceIn(0, 3)
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                text = lbl,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawLandingText(
    measurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    style: TextStyle
) {
    val result = measurer.measure(text = text, style = style, maxLines = 1)
    drawText(result, topLeft = topLeft)
}
