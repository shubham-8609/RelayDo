package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.RelayTab
import com.example.ui.theme.LocalAppAppearance
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive Touch-Slide Bottom Navigation Bar.
 * Supports:
 * 1. Touch-and-slide across tabs: a live magnifying pill/lens glides under your finger
 *    with haptic ticks and opens whichever tab you release on.
 * 2. Instant tap on any tab.
 * 3. Adapts seamlessly between Floating Liquid Glass, MIUI Flat, and Material 3 Expressive styles.
 */
@Composable
fun TouchSlideBottomNavBar(
    currentTab: RelayTab,
    unreadAlerts: Int,
    onSelectTab: (RelayTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    val useFloatingGlass = appearance.glassyNavBar || appearance.liquidGlassEnabled
    val tabs = RelayTab.entries
    val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragPositionFloat by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var hoveredIndex by remember { mutableIntStateOf(selectedIndex) }

    val targetPillPos = if (isDragging) dragPositionFloat else selectedIndex.toFloat()
    val animatedPillPos by animateFloatAsState(
        targetValue = targetPillPos,
        animationSpec = if (isDragging) {
            spring(dampingRatio = 0.85f, stiffness = 1100f)
        } else {
            spring(dampingRatio = 0.68f, stiffness = 420f)
        },
        label = "slidingTabPillPos"
    )
    val pillLiftScale by animateFloatAsState(
        targetValue = if (isDragging) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
        label = "slidingPillScale"
    )

    val activeVisualIndex = if (isDragging) hoveredIndex else selectedIndex
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.4f

    val innerContent: @Composable () -> Unit = {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(tabs.size, selectedIndex) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        var currentX = startX
                        var moved = false
                        var currentTarget = ((startX / barWidthPx) * tabs.size)
                            .toInt()
                            .coerceIn(0, tabs.size - 1)
                        hoveredIndex = currentTarget
                        dragPositionFloat = ((startX / barWidthPx) * tabs.size - 0.5f)
                            .coerceIn(0f, (tabs.size - 1).toFloat())

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            if (!change.pressed) {
                                // Released finger: open the tab under finger!
                                isDragging = false
                                val releaseTab = tabs[currentTarget]
                                if (releaseTab != currentTab) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(releaseTab)
                                }
                                break
                            }

                            currentX = change.position.x
                            if (!moved && abs(currentX - startX) > 10f) {
                                moved = true
                                isDragging = true
                            }

                            val newIdx = ((currentX / barWidthPx) * tabs.size)
                                .toInt()
                                .coerceIn(0, tabs.size - 1)
                            if (newIdx != currentTarget) {
                                currentTarget = newIdx
                                hoveredIndex = newIdx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            if (moved) {
                                dragPositionFloat = ((currentX / barWidthPx) * tabs.size - 0.5f)
                                    .coerceIn(0f, (tabs.size - 1).toFloat())
                                change.consume()
                            }
                        }
                    }
                }
        ) {
            val slotWidth = maxWidth / tabs.size
            val slotWidthPx = with(density) { slotWidth.toPx() }
            val lensShape = if (appearance.isMiui && !useFloatingGlass) {
                RoundedCornerShape(14.dp)
            } else {
                CircleShape
            }

            // Sliding Liquid Glass / Expressive Active Lens Indicator
            Box(
                modifier = Modifier
                    .offset { IntOffset((animatedPillPos * slotWidthPx).roundToInt(), 0) }
                    .width(slotWidth)
                    .fillMaxHeight()
                    .padding(horizontal = 4.dp, vertical = 3.dp)
                    .scale(pillLiftScale)
                    .clip(lensShape)
                    .then(
                        if (useFloatingGlass) {
                            Modifier
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            if (isDark) Color.White.copy(alpha = if (isDragging) 0.24f else 0.16f)
                                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f),
                                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.28f else 0.18f)
                                        )
                                    )
                                )
                                .border(
                                    width = if (isDragging) 1.25.dp else 0.85.dp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = if (isDark) 0.55f else 0.92f),
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                            Color.White.copy(alpha = if (isDark) 0.22f else 0.65f)
                                        )
                                    ),
                                    shape = lensShape
                                )
                        } else if (appearance.isMiui) {
                            Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                        } else {
                            Modifier.background(MaterialTheme.colorScheme.secondaryContainer)
                        }
                    )
            )

            // Tab Icons + Labels Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val highlighted = activeVisualIndex == idx
                    val tint by animateColorAsState(
                        targetValue = if (highlighted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        label = "tabTint_$idx"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (highlighted && isDragging) 1.14f else if (highlighted) 1.04f else 0.96f,
                        animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
                        label = "tabScale_$idx"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .scale(iconScale)
                            .testTag("nav_bar_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        GlassyTabIcon(
                            tab = tab,
                            selected = highlighted,
                            unreadAlerts = unreadAlerts,
                            tint = tint
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = tint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    if (useFloatingGlass) {
        val outerShape = if (appearance.isMiui && !appearance.liquidGlassEnabled) {
            RoundedCornerShape(24.dp)
        } else {
            CircleShape
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = outerShape,
                        elevation = 18.dp,
                        tintAlpha = if (appearance.liquidGlassEnabled) 0.44f else 0.62f
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("glassy_nav_bar")
            ) {
                innerContent()
            }
        }
    } else {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = if (appearance.isMiui) 0.dp else 3.dp,
            modifier = modifier.fillMaxWidth()
        ) {
            Column {
                if (appearance.isMiui) {
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    innerContent()
                }
            }
        }
    }
}

@Composable
private fun GlassyTabIcon(
    tab: RelayTab,
    selected: Boolean,
    unreadAlerts: Int,
    tint: Color
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == RelayTab.ACTIVITY && unreadAlerts > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ) {
                    Text(if (unreadAlerts > 9) "9+" else unreadAlerts.toString())
                }
            }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    } else {
        Icon(
            imageVector = icon,
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * Modern slidable/swipeable floating toast banner.
 * Swipe left or right to dismiss immediately, or wait for auto-dismiss.
 */
data class RelayToastMessage(
    val id: Long = System.currentTimeMillis(),
    val text: String
)

@Composable
fun SlidableToastHost(
    toast: RelayToastMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    var dragOffsetX by remember(toast?.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(toast?.id) {
        if (toast != null) {
            delay(3600L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically(
            initialOffsetY = { it / 2 },
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
        ) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        modifier = modifier
    ) {
        val active = toast ?: return@AnimatedVisibility
        val lower = active.text.lowercase()
        val (icon, accentColor, containerColor) = when {
            "fail" in lower || "error" in lower || "could not" in lower || "unable" in lower -> Triple(
                Icons.Rounded.WarningAmber,
                MaterialTheme.colorScheme.error,
                MaterialTheme.colorScheme.errorContainer
            )
            "delete" in lower || "revoked" in lower || "cleared" in lower -> Triple(
                Icons.Rounded.DeleteOutline,
                MaterialTheme.colorScheme.tertiary,
                MaterialTheme.colorScheme.surfaceContainerHighest
            )
            "nudge" in lower || "notification" in lower -> Triple(
                Icons.Rounded.NotificationsActive,
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.primaryContainer
            )
            "completed" in lower || "assigned" in lower || "joined" in lower || "created" in lower || "approved" in lower -> Triple(
                Icons.Rounded.CheckCircle,
                MaterialTheme.colorScheme.secondary,
                MaterialTheme.colorScheme.secondaryContainer
            )
            else -> Triple(
                Icons.Rounded.Info,
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.surfaceContainerHighest
            )
        }
        val onContainer = MaterialTheme.colorScheme.onSurface
        val shape = if (appearance.isMiui) RoundedCornerShape(18.dp) else RoundedCornerShape(24.dp)

        val toastModifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    dragOffsetX += delta
                },
                onDragStopped = {
                    if (abs(dragOffsetX) > 140f) {
                        onDismiss()
                    } else {
                        dragOffsetX = 0f
                    }
                }
            )
            .testTag("slidable_toast_banner")

        val rowContent: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = active.text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = onContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Swipe to dismiss",
                        style = MaterialTheme.typography.labelSmall,
                        color = onContainer.copy(alpha = 0.62f)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss toast",
                        tint = onContainer.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (appearance.liquidGlassEnabled && !appearance.isMiui) {
            Box(
                modifier = toastModifier.liquidGlassSurface(
                    shape = shape,
                    elevation = 14.dp,
                    tintAlpha = 0.62f
                )
            ) {
                rowContent()
            }
        } else {
            Surface(
                color = containerColor,
                shape = shape,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                modifier = toastModifier
            ) {
                rowContent()
            }
        }
    }
}
