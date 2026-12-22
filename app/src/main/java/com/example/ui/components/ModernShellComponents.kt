package com.example.ui.components

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.RelayTab
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.LocalIsDarkTheme
import com.kyant.shapes.Capsule
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

@Immutable
data class RelayToastMessage(
    val id: Long,
    val text: String
)

/**
 * Scroll-reactive navigation chrome state inspired by Eclipse-2 (`ScrollEdgeEffect` + `GlassNavPill`):
 *  - Compacts the bottom floating pill gently after ~24dp downward scroll and restores on ~12dp upward scroll
 *  - Drives a smooth progressive blurred/frosted top bar fill once content scrolls underneath the header
 */
@Stable
class EclipseChromeState(
    private val compactThresholdPx: Float,
    private val expandThresholdPx: Float,
    private val topEdgeRangePx: Float
) {
    var scrollOffsetPx by mutableFloatStateOf(0f)
        private set
    var isNavCompacted by mutableStateOf(false)
        private set

    private var scrollAccumulator = 0f

    val topEdgeProgress: Float
        get() = (scrollOffsetPx / topEdgeRangePx).coerceIn(0f, 1f)

    fun onResetScroll() {
        scrollOffsetPx = 0f
        scrollAccumulator = 0f
        isNavCompacted = false
    }

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val dy = -available.y
            scrollOffsetPx = (scrollOffsetPx + dy).coerceAtLeast(0f)
            if (scrollOffsetPx <= 4f) {
                scrollAccumulator = 0f
            }
            // Keep bottom navigation pill at its normal full size & shape while scrolling
            isNavCompacted = false
            return Offset.Zero
        }
    }
}

@Composable
fun rememberEclipseChromeState(): EclipseChromeState {
    val density = LocalDensity.current
    val compactPx = with(density) { 24.dp.toPx() }
    val expandPx = with(density) { 12.dp.toPx() }
    val topRangePx = with(density) { 52.dp.toPx() }
    return remember(compactPx, expandPx, topRangePx) {
        EclipseChromeState(
            compactThresholdPx = compactPx,
            expandThresholdPx = expandPx,
            topEdgeRangePx = topRangePx
        )
    }
}

/**
 * Eclipse-2 inspired Dual-Finish Floating Capsule Navigation Pill:
 *  - **Frosted Liquid Glass Finish** (when Glass is enabled): `kyant0:backdrop` optical blur/lens,
 *    diagonal specular highlight rim, touch-follow shimmer, travelling lifted droplet pill with velocity
 *    stretch, horizontal scrubbing with rubber-band edge resistance, and spring icon bounce.
 *  - **Solid Ink Capsule Finish** (when Glass is off): crisp high-contrast `onSurface` ink pill with
 *    inverted `surface` icons, optional active dot (when labels hidden) or tonal indicator pill, red count
 *    badge on Activity, vertical separator hairline, and an integrated Quick Moon/Sun Theme Toggle cell!
 *  - Full TalkBack / Switch Access (`Role.Tab`, `selected`, `onClick`) + auto-expand when Touch Exploration is on.
 */
@Composable
fun EclipseNavPill(
    tabs: List<RelayTab>,
    currentTab: RelayTab,
    unreadAlerts: Int,
    pagerPositionProvider: (() -> Float)? = null,
    onScrubPosition: ((Float) -> Unit)? = null,
    onScrubStateChanged: ((Boolean) -> Unit)? = null,
    onSelectTab: (RelayTab) -> Unit,
    onToggleDarkLight: () -> Unit,
    isCompacted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    val touchExploration = remember(context) {
        runCatching {
            val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            am != null && am.isEnabled && am.isTouchExplorationEnabled
        }.getOrDefault(false)
    }

    val useGlassFinish = appearance.liquidGlassEnabled && appearance.glassyNavBar
    val showQuickThemeCell = !useGlassFinish
    val showLabels = useGlassFinish || appearance.showNavLabels

    val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)
    var isDragging by remember { mutableStateOf(false) }
    var isPressedDown by remember { mutableStateOf(false) }
    var touchOffset by remember { mutableStateOf(Offset.Zero) }
    var dragFraction by remember(tabs.size) { mutableFloatStateOf(selectedIndex.toFloat()) }
    var dragShiftPx by remember { mutableStateOf(Offset.Zero) }
    var hoveredIndex by remember(tabs.size) { mutableIntStateOf(selectedIndex) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(selectedIndex) {
        if (!isDragging) {
            hoveredIndex = selectedIndex
            dragFraction = selectedIndex.toFloat()
        }
    }

    val latestShowQuickThemeCell by rememberUpdatedState(showQuickThemeCell)
    val latestAppearance by rememberUpdatedState(appearance)
    val latestOnScrubPosition by rememberUpdatedState(onScrubPosition)
    val latestOnScrubStateChanged by rememberUpdatedState(onScrubStateChanged)
    val latestOnSelectTab by rememberUpdatedState(onSelectTab)
    val latestOnToggleDarkLight by rememberUpdatedState(onToggleDarkLight)

    val targetFraction = when {
        isDragging -> dragFraction
        pagerPositionProvider != null -> pagerPositionProvider()
        else -> selectedIndex.toFloat()
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = when {
            isDragging -> spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessHigh)
            pagerPositionProvider != null -> spring(dampingRatio = 0.96f, stiffness = Spring.StiffnessHigh)
            else -> tween(
                durationMillis = (appearance.tabAnimationDurationMs * 0.85f).roundToInt().coerceIn(140, 680),
                easing = FastOutSlowInEasing
            )
        },
        label = "eclipsePillFraction"
    )
    val liftAmount by animateFloatAsState(
        targetValue = if (isDragging || abs(animatedFraction - selectedIndex) > 0.08f) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.60f, stiffness = 360f),
        label = "eclipsePillLift"
    )
    val compactProgress by animateFloatAsState(
        targetValue = if (isCompacted && !touchExploration && !isDragging && !isPressedDown) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 280f),
        label = "eclipseCompact"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressedDown) 1.018f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "eclipsePressScale"
    )
    val rubberX by animateFloatAsState(
        targetValue = if (isPressedDown || isDragging) dragShiftPx.x else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "eclipseRubberX"
    )
    val rubberY by animateFloatAsState(
        targetValue = if (isPressedDown || isDragging) dragShiftPx.y else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "eclipseRubberY"
    )

    val cellCount = tabs.size + if (showQuickThemeCell) 1 else 0
    val visualFraction = animatedFraction.coerceIn(0f, (tabs.size - 1).coerceAtLeast(0).toFloat())
    val outerShape = Capsule()
    val containerColor = if (useGlassFinish) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.44f)
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val inactiveInk = if (useGlassFinish) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.64f)
    }
    val activeInk = if (useGlassFinish) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }

    val compactDropPx = 0f
    val compactFactor = 1f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .height(66.dp)
                .graphicsLayer {
                    scaleX = compactFactor * pressScale
                    scaleY = compactFactor * pressScale
                    translationX = rubberX
                    translationY = rubberY + compactDropPx * compactProgress
                }
                .let { mod ->
                    if (useGlassFinish) {
                        mod.liquidGlassSurface(
                            shape = Capsule(),
                            elevation = 14.dp,
                            tintAlpha = 0.44f,
                            tintColor = containerColor
                        )
                    } else {
                        mod
                            .shadow(14.dp, outerShape, ambientColor = Color.Black.copy(alpha = 0.22f))
                            .clip(outerShape)
                            .background(containerColor)
                    }
                }
                .drawBehind {
                    // Subtle Eclipse-2 touch-follow radial glow when glass pill is pressed
                    if (useGlassFinish && isPressedDown) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                                center = touchOffset,
                                radius = size.height * 1.15f
                            ),
                            center = touchOffset,
                            radius = size.height * 1.15f
                        )
                    }
                }
                .padding(horizontal = 5.dp, vertical = 5.dp)
                .selectableGroup()
        ) {
            val totalW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val cellW = totalW / cellCount.coerceAtLeast(1)
            barWidthPx = totalW

            val stretchVelocity = abs(visualFraction - targetFraction).coerceIn(0f, 0.35f) * 0.26f

            // Travelling lifted pill droplet beneath tabs
            val pillHeight = with(density) { maxHeight.toPx() }
            val extraLift = with(density) { 4.dp.toPx() } * liftAmount
            val pillWidthPx = cellW * (1f + stretchVelocity)
            val pillX = (visualFraction * cellW) - (pillWidthPx - cellW) * 0.5f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(tabs) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startX = down.position.x
                            val startY = down.position.y
                            val quickCellActive = latestShowQuickThemeCell
                            val activeCellCount = tabs.size + if (quickCellActive) 1 else 0
                            val downCell = ((startX / barWidthPx) * activeCellCount).toInt().coerceIn(0, activeCellCount - 1)
                            val startedInThemeCell = quickCellActive && downCell == tabs.size

                            isPressedDown = true
                            touchOffset = down.position
                            var moved = false
                            var currentTarget = downCell.coerceIn(0, tabs.size - 1)
                            if (!startedInThemeCell) {
                                hoveredIndex = currentTarget
                                dragFraction = currentTarget.toFloat()
                            }

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break

                                if (!change.pressed) {
                                    isPressedDown = false
                                    isDragging = false
                                    dragShiftPx = Offset.Zero
                                    if (moved) {
                                        latestOnScrubStateChanged?.invoke(false)
                                    }
                                    if (startedInThemeCell && !moved) {
                                        if (latestAppearance.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        latestOnToggleDarkLight()
                                    } else if (moved) {
                                        val finalTab = tabs[currentTarget]
                                        if (latestAppearance.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        latestOnSelectTab(finalTab)
                                    }
                                    break
                                }

                                val dx = change.position.x - startX
                                val dy = change.position.y - startY
                                touchOffset = change.position

                                fun rubber(dist: Float, maxDist: Float): Float =
                                    sign(dist) * maxDist * (1f - 1f / (abs(dist) / maxDist * 0.55f + 1f))
                                dragShiftPx = Offset(
                                    x = rubber(dx, 5f * density.density),
                                    y = rubber(dy, 2.5f * density.density)
                                )

                                if (!startedInThemeCell && !moved && abs(dx) > 12f && abs(dx) > abs(dy)) {
                                    moved = true
                                    isDragging = true
                                    latestOnScrubStateChanged?.invoke(true)
                                }

                                if (moved && !startedInThemeCell) {
                                    val activeW = (barWidthPx / activeCellCount.coerceAtLeast(1)).coerceAtLeast(1f)
                                    val rawIdx = (change.position.x / activeW) - 0.5f
                                    val clamped = rawIdx.coerceIn(0f, (tabs.size - 1).toFloat())
                                    // Rubber-band edge resistance beyond ends
                                    val edgeResisted = when {
                                        rawIdx < 0f -> (rawIdx * 0.33f).coerceAtLeast(-0.28f)
                                        rawIdx > (tabs.size - 1).toFloat() ->
                                            (tabs.size - 1).toFloat() + ((rawIdx - (tabs.size - 1)) * 0.33f).coerceAtMost(0.28f)
                                        else -> clamped
                                    }
                                    dragFraction = edgeResisted
                                    latestOnScrubPosition?.invoke(clamped)
                                    val nextTarget = clamped.roundToInt().coerceIn(0, tabs.size - 1)
                                    if (nextTarget != currentTarget) {
                                        currentTarget = nextTarget
                                        hoveredIndex = nextTarget
                                        if (latestAppearance.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                    change.consume()
                                }
                            }
                        }
                    }
            ) {
                // Travelling pill droplet (draw/offset phase only)
                val pillFill = if (useGlassFinish) {
                    if (isDark) Color.White.copy(alpha = 0.14f + 0.05f * liftAmount)
                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.13f + 0.05f * liftAmount)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.14f)
                }
                val pillRim = if (useGlassFinish) {
                    Brush.verticalGradient(
                        if (isDark) listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.04f))
                        else listOf(Color.White.copy(alpha = 0.90f), MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    )
                } else null

                Box(
                    modifier = Modifier
                        .offset { IntOffset(pillX.roundToInt(), (-extraLift * 0.35f).roundToInt()) }
                        .width(with(density) { pillWidthPx.toDp() })
                        .height(with(density) { (pillHeight + extraLift * 0.7f).toDp() })
                        .clip(CircleShape)
                        .background(pillFill)
                        .let { mod ->
                            if (pillRim != null) {
                                mod.drawBehind {
                                    // Crisp inner droplet highlight border
                                    drawRoundRect(
                                        brush = pillRim,
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f, size.height / 2f),
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                                    )
                                }
                            } else mod
                        }
                )

                // Tab Cells + Optional Theme Moon/Sun Toggle Cell
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { idx, tab ->
                        val proximity = (1f - abs(visualFraction - idx)).coerceIn(0f, 1f)
                        val tint = lerp(inactiveInk, activeInk, proximity)
                        val isSelected = idx == (if (isDragging) hoveredIndex else selectedIndex)
                        val bounceAnim = remember(tab) { Animatable(1f) }
                        LaunchedEffect(isSelected) {
                            if (isSelected) {
                                bounceAnim.snapTo(0.86f)
                                bounceAnim.animateTo(
                                    targetValue = 1f,
                                    animationSpec = spring(dampingRatio = 0.48f, stiffness = 460f)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        if (tab != currentTab && appearance.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelectTab(tab)
                                    }
                                )
                                .semantics {
                                    selected = currentTab == tab
                                    contentDescription = if (tab == RelayTab.ACTIVITY && unreadAlerts > 0) {
                                        "${tab.label}, $unreadAlerts unread alerts"
                                    } else {
                                        tab.label
                                    }
                                }
                                .testTag("nav_bar_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            val iconScale = (1f + 0.16f * proximity) * bounceAnim.value
                            val liftY = with(density) { (-2f * proximity).dp.toPx() }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.graphicsLayer {
                                    translationY = liftY
                                }
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                    )
                                    if (tab == RelayTab.ACTIVITY && unreadAlerts > 0) {
                                        Box(
                                            modifier = Modifier
                                                .offset(x = 7.dp, y = (-4).dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.error)
                                                .padding(horizontal = 4.5.dp, vertical = 1.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (unreadAlerts > 9) "9+" else unreadAlerts.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onError,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                if (showLabels) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = tint,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else if (currentTab == tab) {
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(activeInk)
                                    )
                                }
                            }
                        }
                    }

                    if (showQuickThemeCell) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(28.dp)
                                .background(inactiveInk.copy(alpha = 0.25f))
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        if (appearance.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onToggleDarkLight()
                                    }
                                )
                                .semantics {
                                    contentDescription = if (isDark) "Switch to Light Mode" else "Switch to Dark Mode"
                                }
                                .testTag("nav_bar_theme_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Classic opaque docked solid NavigationBar with direct taps only (no horizontal scrub,
 * no rubber-band bounce, and no scroll-shrink) used when "Floating Glassy Nav Pill" is disabled.
 */
@Composable
fun StandardSolidBottomNavBar(
    tabs: List<RelayTab>,
    currentTab: RelayTab,
    unreadAlerts: Int,
    onSelectTab: (RelayTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    val haptics = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        HorizontalDivider(
            thickness = 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp
        ) {
            tabs.forEach { tab ->
                val selected = currentTab == tab
                NavigationBarItem(
                    selected = selected,
                    onClick = {
                        if (tab != currentTab && appearance.hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelectTab(tab)
                    },
                    alwaysShowLabel = appearance.showNavLabels,
                    icon = {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                            if (tab == RelayTab.ACTIVITY && unreadAlerts > 0) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 7.dp, y = (-4).dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error)
                                        .padding(horizontal = 4.5.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (unreadAlerts > 9) "9+" else unreadAlerts.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onError,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    },
                    label = if (appearance.showNavLabels) {
                        {
                            Text(
                                text = tab.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else null,
                    modifier = Modifier.testTag("nav_bar_${tab.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
fun SlidableToastHost(
    toast: RelayToastMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop

    var isBeingDragged by remember(toast?.id) { mutableStateOf(false) }
    val dragX = remember(toast?.id) { Animatable(0f) }
    val dragY = remember(toast?.id) { Animatable(0f) }
    var cardWidthPx by remember { mutableFloatStateOf(600f) }

    LaunchedEffect(toast?.id, isBeingDragged) {
        if (toast != null && !isBeingDragged) {
            delay(3600L)
            onDismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = toast != null,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                initialOffsetY = { -it }
            ) + scaleIn(initialScale = 0.94f) + fadeIn(tween(180)),
            exit = slideOutVertically(
                animationSpec = tween(200),
                targetOffsetY = { -it }
            ) + scaleOut(targetScale = 0.94f) + fadeOut(tween(160))
        ) {
            toast?.let { msg ->
                val useGlass = appearance.liquidGlassEnabled
                val horizontalDismissPx = with(density) { 84.dp.toPx() }
                val verticalDismissPx = with(density) { 34.dp.toPx() }
                val dragAlpha = (1f - (abs(dragX.value) / (cardWidthPx * 0.65f)).coerceIn(0f, 0.75f))
                    .coerceAtMost(1f - ((-dragY.value) / (verticalDismissPx * 2.2f)).coerceIn(0f, 0.75f))

                Surface(
                    color = if (useGlass) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f)
                    else MaterialTheme.colorScheme.inverseSurface,
                    shape = CircleShape,
                    border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .onSizeChanged { cardWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                        .offset { IntOffset(dragX.value.roundToInt(), dragY.value.roundToInt()) }
                        .graphicsLayer { alpha = dragAlpha }
                        .pointerInput(msg.id) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startX = down.position.x
                                val startY = down.position.y
                                var tracking = false

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break

                                    if (!change.pressed) {
                                        isBeingDragged = false
                                        val curX = dragX.value
                                        val curY = dragY.value
                                        if (tracking && (abs(curX) >= horizontalDismissPx || curY <= -verticalDismissPx)) {
                                            scope.launch {
                                                if (abs(curX) >= horizontalDismissPx) {
                                                    dragX.animateTo(sign(curX) * cardWidthPx * 1.15f, tween(150))
                                                } else {
                                                    dragY.animateTo(-verticalDismissPx * 3f, tween(150))
                                                }
                                                onDismiss()
                                            }
                                        } else {
                                            scope.launch {
                                                launch { dragX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 420f)) }
                                                launch { dragY.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 420f)) }
                                            }
                                        }
                                        break
                                    }

                                    val dx = change.position.x - startX
                                    val dy = change.position.y - startY
                                    if (!tracking && (abs(dx) > touchSlop || dy < -touchSlop)) {
                                        tracking = true
                                        isBeingDragged = true
                                    }
                                    if (tracking) {
                                        change.consume()
                                        scope.launch {
                                            if (abs(dx) >= abs(dy)) {
                                                dragX.snapTo(dx)
                                                dragY.snapTo(0f)
                                            } else {
                                                dragY.snapTo(dy.coerceAtMost(0f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        .let { mod ->
                            if (useGlass) mod.liquidGlassSurface(shape = CircleShape, elevation = 12.dp, tintAlpha = 0.62f)
                            else mod
                        }
                        .testTag("slidable_toast_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = if (useGlass) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.inverseOnSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss notification",
                                tint = if (useGlass) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
