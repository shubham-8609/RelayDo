package com.example.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ProvideRelayScaledDensity
import com.example.ui.theme.RelayTypeTokens
import kotlinx.coroutines.CancellationException

object RelayMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    fun tabTransition(forward: Boolean): ContentTransform {
        val enterOffset = { fullWidth: Int -> if (forward) fullWidth / 7 else -fullWidth / 7 }
        val exitOffset = { fullWidth: Int -> if (forward) -fullWidth / 8 else fullWidth / 8 }
        return (slideInHorizontally(
            animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
            initialOffsetX = enterOffset
        ) + fadeIn(tween(240, easing = EmphasizedDecelerate))) togetherWith
            (slideOutHorizontally(
                animationSpec = tween(200, easing = StandardEasing),
                targetOffsetX = exitOffset
            ) + fadeOut(tween(160, easing = EmphasizedAccelerate)))
    }

    fun screenTransition(enteringOverlay: Boolean): ContentTransform {
        return if (enteringOverlay) {
            (slideInVertically(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f),
                initialOffsetY = { it / 14 }
            ) + scaleIn(
                initialScale = 0.965f,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f)
            ) + fadeIn(tween(260, easing = EmphasizedDecelerate))) togetherWith
                (scaleOut(
                    targetScale = 0.975f,
                    animationSpec = tween(220, easing = StandardEasing)
                ) + fadeOut(tween(180, easing = EmphasizedAccelerate)))
        } else {
            (scaleIn(
                initialScale = 0.975f,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f)
            ) + fadeIn(tween(260, easing = EmphasizedDecelerate))) togetherWith
                (slideOutVertically(
                    animationSpec = tween(240, easing = EmphasizedAccelerate),
                    targetOffsetY = { it / 14 }
                ) + scaleOut(
                    targetScale = 0.965f,
                    animationSpec = tween(220, easing = EmphasizedAccelerate)
                ) + fadeOut(tween(180, easing = EmphasizedAccelerate)))
        }
    }
}

@Composable
fun RelaySectionEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Text(
        text = text.uppercase(),
        style = RelayTypeTokens.SectionEyebrow,
        color = color,
        modifier = modifier.padding(start = 6.dp, bottom = 2.dp)
    )
}

/**
 * Unified Material 3 Expressive solid card.
 */
@Composable
fun RelaySolidCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    cornerRadius: Dp? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val appearance = LocalAppAppearance.current
    val resolvedRadius = cornerRadius ?: appearance.cardCornerRadius
    val showBorder = appearance.showCardBorders || borderColor != MaterialTheme.colorScheme.outlineVariant
    val animatedBg by animateColorAsState(targetValue = containerColor, label = "solidCardBg")
    val shape = RoundedCornerShape(resolvedRadius)

    Surface(
        color = animatedBg,
        shape = shape,
        border = if (showBorder) BorderStroke(0.8.dp, borderColor) else null,
        tonalElevation = if (appearance.showCardBorders) 0.dp else 1.5.dp,
        shadowElevation = 0.dp,
        modifier = if (onClick != null) {
            modifier
                .clip(shape)
                .clickable(onClick = onClick)
        } else modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun RelayIconBadge(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = tint.copy(alpha = 0.14f),
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    circle: Boolean = false
) {
    val shape = if (circle) CircleShape else RoundedCornerShape(13.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun RelayGroupedRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconContainer: Color = iconTint.copy(alpha = 0.14f),
    showChevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        RelayIconBadge(
            icon = icon,
            tint = iconTint,
            containerColor = iconContainer
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (subtitleColor != MaterialTheme.colorScheme.onSurfaceVariant) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = subtitleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun RelayCardDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        thickness = 0.65.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f),
        modifier = modifier.padding(horizontal = 16.dp)
    )
}

@Composable
fun <T> RelaySegmentedBar(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accentOf: (@Composable (T) -> Color)? = null
) {
    val appearance = LocalAppAppearance.current
    val haptics = LocalHapticFeedback.current
    val outerShape = RoundedCornerShape(16.dp)
    val itemShape = RoundedCornerShape(13.dp)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = outerShape,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val activeColor = accentOf?.invoke(option) ?: MaterialTheme.colorScheme.primary
                val bg by animateColorAsState(
                    targetValue = if (isSelected) activeColor else Color.Transparent,
                    label = "segBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) {
                        if (activeColor.luminance() > 0.45f) Color(0xFF141418) else Color.White
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "segFg"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(itemShape)
                        .background(bg)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(option)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelOf(option),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun LiquidGlassBackdrop(
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val secondary = MaterialTheme.colorScheme.secondary
    val isDark = LocalIsDarkTheme.current
    val alphaBase = if (isDark) 0.14f else 0.08f

    val cachedDrawModifier = remember(primary, tertiary, secondary, alphaBase) {
        Modifier.drawWithCache {
            val radiusPrimary = size.width * 0.72f
            val centerPrimary = Offset(size.width * 0.15f, size.height * 0.12f)
            val brushPrimary = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = alphaBase * 1.2f), Color.Transparent),
                center = centerPrimary,
                radius = radiusPrimary
            )

            val radiusTertiary = size.width * 0.62f
            val centerTertiary = Offset(size.width * 0.88f, size.height * 0.38f)
            val brushTertiary = Brush.radialGradient(
                colors = listOf(tertiary.copy(alpha = alphaBase), Color.Transparent),
                center = centerTertiary,
                radius = radiusTertiary
            )

            val radiusSecondary = size.width * 0.74f
            val centerSecondary = Offset(size.width * 0.5f, size.height * 0.92f)
            val brushSecondary = Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = alphaBase * 1.1f), Color.Transparent),
                center = centerSecondary,
                radius = radiusSecondary
            )

            onDrawBehind {
                drawCircle(brush = brushPrimary, radius = radiusPrimary, center = centerPrimary)
                drawCircle(brush = brushTertiary, radius = radiusTertiary, center = centerTertiary)
                drawCircle(brush = brushSecondary, radius = radiusSecondary, center = centerSecondary)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().then(cachedDrawModifier))
}

@Composable
fun RelaySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val appearance = LocalAppAppearance.current
    val haptics = LocalHapticFeedback.current
    val wrappedChange: (Boolean) -> Unit = { next ->
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onCheckedChange(next)
    }

    Switch(
        checked = checked,
        onCheckedChange = wrappedChange,
        enabled = enabled,
        modifier = modifier
    )
}

@Composable
fun RelayCheckCircle(
    checked: Boolean,
    onClick: (() -> Unit)? = null,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    val haptics = LocalHapticFeedback.current
    val scaleState = animateFloatAsState(
        targetValue = if (checked) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "checkCircleScale"
    )

    val clickAction: (() -> Unit)? = onClick?.let { cb ->
        {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            cb()
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .size(48.dp)
            .clip(CircleShape)
            .background(
                if (checked) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.primaryContainer
            )
            .then(if (clickAction != null) Modifier.clickable(onClick = clickAction) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.CheckCircle,
            contentDescription = contentDescription,
            tint = if (checked) MaterialTheme.colorScheme.onSecondary
            else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun RelayPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    content: @Composable RowScope.() -> Unit
) {
    val appearance = LocalAppAppearance.current
    val haptics = LocalHapticFeedback.current
    val wrappedClick = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 600f),
        label = "btnPressScale"
    )

    Button(
        onClick = wrappedClick,
        enabled = enabled,
        shape = CircleShape,
        interactionSource = interactionSource,
        colors = colors ?: ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
        modifier = modifier.graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
        },
        content = content
    )
}

@Composable
fun RelayTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    content: @Composable RowScope.() -> Unit
) {
    val appearance = LocalAppAppearance.current
    val haptics = LocalHapticFeedback.current
    val wrappedClick = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 600f),
        label = "tonalBtnScale"
    )

    FilledTonalButton(
        onClick = wrappedClick,
        enabled = enabled,
        shape = CircleShape,
        interactionSource = interactionSource,
        colors = colors ?: ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier.graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
        },
        content = content
    )
}

@Composable
fun RelayOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable RowScope.() -> Unit
) {
    val appearance = LocalAppAppearance.current
    val haptics = LocalHapticFeedback.current
    val wrappedClick = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }
    OutlinedButton(
        onClick = wrappedClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) contentColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier,
        content = content
    )
}

/**
 * Unified Material 3 IconButton.
 */
@Composable
fun RelayIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        content = content
    )
}

/**
 * Unified Material 3 indeterminate progress loader.
 */
@Composable
fun RelayLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 20.dp,
    strokeWidth: Dp = 2.2.dp
) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        color = color,
        strokeWidth = strokeWidth
    )
}

/**
 * Unified Material 3 Checkbox.
 */
@Composable
fun RelayCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Checkbox(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier
    )
}

/**
 * Unified Material 3 popup menu (used for dropdown selectors and 3-dots menus).
 */
@Composable
fun <T> RelayPopupMenu(
    expanded: Boolean,
    items: List<T>,
    selectedItem: T?,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 210.dp
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 14.dp,
        modifier = modifier.widthIn(min = minWidth)
    ) {
        items.forEach { item ->
            val isSelected = item == selectedItem
            val label = labelOf(item)
            DropdownMenuItem(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                text = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
                },
                trailingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "$label selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                } else null,
                onClick = {
                    onSelect(item)
                    onDismissRequest()
                }
            )
        }
    }
}

@Composable
fun RelayPredictiveBackContainer(
    enabled: Boolean = true,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var backProgress by remember { mutableFloatStateOf(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    PredictiveBackHandler(enabled = enabled) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                backProgress = backEvent.progress.coerceIn(0f, 1f)
                backSwipeEdge = backEvent.swipeEdge
            }
            backProgress = 0f
            onBack()
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = backProgress,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessHigh),
        label = "predictiveBackProgress"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                if (animatedProgress > 0.001f) {
                    val scale = 1f - 0.075f * animatedProgress
                    val shiftPx = 18.dp.toPx() * animatedProgress *
                        if (backSwipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                    scaleX = scale
                    scaleY = scale
                    translationX = shiftPx
                }
            }
            .let { mod ->
                if (animatedProgress > 0.01f) {
                    mod.clip(RoundedCornerShape((24f * animatedProgress).dp))
                } else mod
            }
    ) {
        content()
    }
}

@Composable
fun RelayTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = if (placeholder.isNotBlank()) {
            { Text(placeholder) }
        } else null,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    )
}

@Composable
fun RelayChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    accentColor: Color? = null
) {
    val shape = CircleShape
    val activeBg = accentColor ?: MaterialTheme.colorScheme.primary
    val activeFg = if (accentColor != null) {
        if (accentColor.luminance() > 0.45f) Color(0xFF141418) else Color.White
    } else {
        MaterialTheme.colorScheme.onPrimary
    }
    val bg by animateColorAsState(
        targetValue = if (selected) activeBg
        else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "chipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) activeFg
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "chipFg"
    )

    Surface(
        color = bg,
        shape = shape,
        border = if (!selected) BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun RelayFab(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 550f),
        label = "fabScale"
    )

    val wrappedClick = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }

    if (appearance.liquidGlassEnabled) {
        Row(
            modifier = modifier
                .graphicsLayer {
                    val s = scaleState.value
                    scaleX = s
                    scaleY = s
                }
                .liquidGlassSurface(shape = CircleShape, elevation = 14.dp, tintAlpha = 0.54f)
                .clickable(interactionSource = interactionSource, indication = LocalIndication.current, onClick = wrappedClick)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    } else {
        ExtendedFloatingActionButton(
            onClick = wrappedClick,
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            icon = { Icon(icon, contentDescription = null) },
            text = { Text(text, maxLines = 1, softWrap = false) },
            modifier = modifier.graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
        )
    }
}

@Composable
fun RelayConfirmDialog(
    icon: ImageVector,
    title: String,
    body: String,
    confirmLabel: String,
    dismissLabel: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val shape = RoundedCornerShape(28.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ProvideRelayScaledDensity {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = shape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 20.dp,
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RelayIconBadge(
                    icon = icon,
                    tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    containerColor = if (isDestructive) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    size = 54.dp,
                    iconSize = 26.dp
                )

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (extraContent != null) {
                    extraContent()
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RelayTonalButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(dismissLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    RelayPrimaryButton(
                        onClick = onConfirm,
                        colors = if (isDestructive) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(confirmLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        }
    }
}

@Composable
fun rememberRelayShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "relayShimmer")
    val translate by transition.animateFloat(
        initialValue = -320f,
        targetValue = 980f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translate, 0f),
        end = Offset(translate + 280f, 140f)
    )
}

@Composable
fun RelaySkeletonTaskFeed(
    showCompactHeader: Boolean = true,
    count: Int = 4,
    modifier: Modifier = Modifier
) {
    val shimmer = rememberRelayShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showCompactHeader) {
            RelaySolidCard(cornerRadius = LocalAppAppearance.current.heroCornerRadius) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.52f)
                            .height(18.dp)
                            .clip(CircleShape)
                            .background(shimmer)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(shimmer)
                            )
                        }
                    }
                }
            }
        }

        repeat(count) {
            RelaySolidCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(20.dp)
                                .clip(CircleShape)
                                .background(shimmer)
                        )
                        Box(
                            modifier = Modifier
                                .width(78.dp)
                                .height(20.dp)
                                .clip(CircleShape)
                                .background(shimmer)
                        )
                        Spacer(Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(20.dp)
                                .clip(CircleShape)
                                .background(shimmer)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.78f)
                                    .height(16.dp)
                                    .clip(CircleShape)
                                    .background(shimmer)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.48f)
                                    .height(12.dp)
                                    .clip(CircleShape)
                                    .background(shimmer)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(shimmer)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(24.dp)
                            .clip(CircleShape)
                            .background(shimmer)
                    )
                }
            }
        }
    }
}

@Composable
fun RelaySkeletonListFeed(
    count: Int = 4,
    modifier: Modifier = Modifier
) {
    val shimmer = rememberRelayShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(count) {
            RelaySolidCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(shimmer)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.62f)
                                .height(15.dp)
                                .clip(CircleShape)
                                .background(shimmer)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(shimmer)
                        )
                    }
                }
            }
        }
    }
}

/**
 * WhatsApp-style expandable description block:
 * Collapses long multi-line task descriptions cleanly and shows a tappable "Read more" / "Show less"
 * link inline directly beneath the truncated text only when it actually overflows.
 */
@Composable
fun ExpandableDescriptionText(
    text: String,
    style: TextStyle,
    color: Color,
    collapsedMaxLines: Int = 2,
    modifier: Modifier = Modifier
) {
    var expanded by remember(text) { mutableStateOf(false) }
    var hasOverflow by remember(text) { mutableStateOf(false) }

    Column(
        modifier = modifier.animateContentSize(animationSpec = tween(180)),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedMaxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layoutResult ->
                if (!expanded) {
                    hasOverflow = layoutResult.hasVisualOverflow
                }
            }
        )
        if (hasOverflow || expanded) {
            Text(
                text = if (expanded) "Show less" else "Read more",
                style = style.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 1.dp, horizontal = 2.dp)
            )
        }
    }
}

/**
 * Smooth row-scoped highlight pulse for Settings search navigation.
 * Highlights ONLY the matching option row inside a card (never the entire card).
 */
@Composable
fun RelaySearchHighlightBox(
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(if (highlighted) 220 else 680),
        label = "searchRowHighlightBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(if (highlighted) 220 else 680),
        label = "searchRowHighlightBorder"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(
                width = 1.25.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        content()
    }
}
