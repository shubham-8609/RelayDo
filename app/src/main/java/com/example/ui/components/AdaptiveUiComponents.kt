package com.example.ui.components

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalAppAppearance

/**
 * Material 3 Expressive motion curves and directional transitions.
 */
object RelayMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    fun tabTransition(forward: Boolean): ContentTransform {
        val enterOffset = { fullWidth: Int -> if (forward) fullWidth / 5 else -fullWidth / 5 }
        val exitOffset = { fullWidth: Int -> if (forward) -fullWidth / 6 else fullWidth / 6 }
        return (slideInHorizontally(
            animationSpec = tween(320, easing = EmphasizedDecelerate),
            initialOffsetX = enterOffset
        ) + fadeIn(tween(260, easing = EmphasizedDecelerate))) togetherWith
            (slideOutHorizontally(
                animationSpec = tween(220, easing = EmphasizedAccelerate),
                targetOffsetX = exitOffset
            ) + fadeOut(tween(180, easing = EmphasizedAccelerate)))
    }

    fun screenTransition(enteringOverlay: Boolean): ContentTransform {
        return if (enteringOverlay) {
            (slideInVertically(
                animationSpec = tween(360, easing = EmphasizedDecelerate),
                initialOffsetY = { it / 10 }
            ) + scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(360, easing = EmphasizedDecelerate)
            ) + fadeIn(tween(260))) togetherWith
                (scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(240, easing = EmphasizedAccelerate)
                ) + fadeOut(tween(200)))
        } else {
            (scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(340, easing = EmphasizedDecelerate)
            ) + fadeIn(tween(260))) togetherWith
                (slideOutVertically(
                    animationSpec = tween(260, easing = EmphasizedAccelerate),
                    targetOffsetY = { it / 10 }
                ) + scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(240, easing = EmphasizedAccelerate)
                ) + fadeOut(tween(200)))
        }
    }
}

/**
 * Ambient refractive mesh backdrop rendered behind the app when Liquid Glass is active
 * so translucent capsules, top bars, and navigation bars visibly refract depth & color.
 */
@Composable
fun LiquidGlassBackdrop(
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val secondary = MaterialTheme.colorScheme.secondary
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.4f
    val alphaBase = if (isDark) 0.16f else 0.10f

    Canvas(modifier = modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = alphaBase * 1.25f), Color.Transparent),
                center = Offset(size.width * 0.15f, size.height * 0.12f),
                radius = size.width * 0.75f
            ),
            radius = size.width * 0.75f,
            center = Offset(size.width * 0.15f, size.height * 0.12f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tertiary.copy(alpha = alphaBase), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.38f),
                radius = size.width * 0.65f
            ),
            radius = size.width * 0.65f,
            center = Offset(size.width * 0.88f, size.height * 0.38f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = alphaBase * 1.15f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.92f),
                radius = size.width * 0.78f
            ),
            radius = size.width * 0.78f,
            center = Offset(size.width * 0.5f, size.height * 0.92f)
        )
    }
}

/**
 * Refractive Liquid Glass surface modifier (matching the uploaded Liquid Glass reference):
 * Smoked/frosted translucent fill + 3D specular diagonal rim catchlight + inner glossy sheen.
 */
fun Modifier.liquidGlassSurface(
    shape: Shape,
    elevation: Dp = 14.dp,
    tintAlpha: Float = 0.42f
): Modifier = composed {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.4f

    val bodyTop = if (isDark) {
        Color(0xFF1A2229).copy(alpha = (tintAlpha + 0.14f).coerceAtMost(0.78f))
    } else {
        Color.White.copy(alpha = (tintAlpha + 0.32f).coerceAtMost(0.84f))
    }
    val bodyBottom = if (isDark) {
        Color(0xFF0A0F14).copy(alpha = (tintAlpha + 0.24f).coerceAtMost(0.86f))
    } else {
        scheme.surfaceContainerLow.copy(alpha = (tintAlpha + 0.26f).coerceAtMost(0.82f))
    }

    val specularTopLeft = if (isDark) Color.White.copy(alpha = 0.44f) else Color.White.copy(alpha = 0.96f)
    val specularMid = if (isDark) scheme.primary.copy(alpha = 0.22f) else scheme.primary.copy(alpha = 0.16f)
    val specularBottomRight = if (isDark) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.65f)

    this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = scheme.primary.copy(alpha = if (isDark) 0.30f else 0.16f),
            spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.18f)
        )
        .clip(shape)
        .background(Brush.verticalGradient(listOf(bodyTop, bodyBottom)))
        .drawBehind {
            // Subtle glossy top-edge liquid reflection band
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.14f else 0.45f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height * 0.48f
                )
            )
            // Soft caustic accent bleed
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        scheme.primary.copy(alpha = if (isDark) 0.14f else 0.08f),
                        Color.Transparent,
                        scheme.tertiary.copy(alpha = if (isDark) 0.11f else 0.06f)
                    )
                )
            )
        }
        .border(
            width = 1.15.dp,
            brush = Brush.linearGradient(
                colors = listOf(specularTopLeft, specularMid, specularBottomRight)
            ),
            shape = shape
        )
}

/**
 * Authentic MIUI / HyperOS chunky toggle switch (matching reference screenshot `image_8c631c3c.png`)
 * when MIUI UI is active; standard Material 3 Switch otherwise.
 */
@Composable
fun RelaySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val appearance = LocalAppAppearance.current
    if (!appearance.isMiui) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = modifier
        )
        return
    }

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.4f
    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> MaterialTheme.colorScheme.primary
            isDark -> Color(0xFF3A3A40)
            else -> Color(0xFFD9DAE0)
        },
        animationSpec = tween(220),
        label = "miuiSwitchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "miuiSwitchThumb"
    )

    Box(
        modifier = modifier
            .size(width = 52.dp, height = 30.dp)
            .clip(CircleShape)
            .background(trackColor.copy(alpha = if (enabled) 1f else 0.45f))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/**
 * Authentic MIUI / HyperOS circular selection check (vibrant blue circle with white check / flat dark circle)
 * vs Material 3 Expressive bouncy check circle.
 */
@Composable
fun RelayCheckCircle(
    checked: Boolean,
    onClick: (() -> Unit)? = null,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.4f
    val scale by animateFloatAsState(
        targetValue = if (checked) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "checkCircleScale"
    )

    if (appearance.isMiui) {
        val circleBg by animateColorAsState(
            targetValue = if (checked) MaterialTheme.colorScheme.primary
            else if (isDark) Color(0xFF47474D) else Color(0xFFD0D2DA),
            label = "miuiCheckBg"
        )
        Box(
            modifier = modifier
                .size(48.dp)
                .clickable(enabled = onClick != null) { onClick?.invoke() },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .scale(scale)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(circleBg),
                contentAlignment = Alignment.Center
            ) {
                if (checked) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = contentDescription,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    } else {
        Box(
            modifier = modifier
                .scale(scale)
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (checked) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.primaryContainer
                )
                .clickable(enabled = onClick != null) { onClick?.invoke() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.CheckCircle,
                contentDescription = contentDescription,
                tint = if (checked) MaterialTheme.colorScheme.onSecondary
                else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * Adaptive primary button: switches smoothly between MIUI HyperOS solid button,
 * Liquid Glass button, and Material 3 Expressive pill button with spring press physics.
 */
@Composable
fun RelayPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    content: @Composable RowScope.() -> Unit
) {
    val appearance = LocalAppAppearance.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 600f),
        label = "btnPressScale"
    )
    val shape = if (appearance.isMiui) RoundedCornerShape(16.dp) else CircleShape

    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        interactionSource = interactionSource,
        colors = colors ?: ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        elevation = if (appearance.isMiui) ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp) else ButtonDefaults.buttonElevation(),
        modifier = modifier.scale(scale),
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 600f),
        label = "tonalBtnScale"
    )
    val shape = if (appearance.isMiui) RoundedCornerShape(16.dp) else CircleShape

    if (appearance.liquidGlassEnabled && !appearance.isMiui && colors == null) {
        Box(
            modifier = modifier
                .scale(scale)
                .liquidGlassSurface(shape = shape, elevation = 6.dp, tintAlpha = 0.36f)
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick
                )
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content
            )
        }
    } else {
        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            interactionSource = interactionSource,
            colors = colors ?: if (appearance.isMiui) {
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            } else {
                ButtonDefaults.filledTonalButtonColors()
            },
            modifier = modifier.scale(scale),
            content = content
        )
    }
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
    val shape = if (appearance.isMiui) RoundedCornerShape(16.dp) else CircleShape
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        border = BorderStroke(
            width = if (appearance.isMiui) 0.9.dp else 1.dp,
            color = if (enabled) contentColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier,
        content = content
    )
}

/**
 * Adaptive Text Field: Authentic MIUI pill/soft-rounded filled borderless input (like screenshot search bar)
 * vs Material 3 Expressive OutlinedTextField.
 */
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
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    val appearance = LocalAppAppearance.current
    if (appearance.isMiui) {
        val shape = if (singleLine) RoundedCornerShape(22.dp) else RoundedCornerShape(18.dp)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = if (placeholder.isNotBlank()) {
                { Text(placeholder) }
            } else null,
            leadingIcon = leadingIcon,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            shape = shape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Transparent
            ),
            modifier = modifier
        )
    } else {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = if (placeholder.isNotBlank()) {
                { Text(placeholder) }
            } else null,
            leadingIcon = leadingIcon,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            shape = RoundedCornerShape(20.dp),
            modifier = modifier
        )
    }
}

/**
 * Adaptive Filter Chip: Authentic MIUI soft blue translucent pill ("Module recommended" style)
 * vs Material 3 Expressive FilterChip.
 */
@Composable
fun RelayChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    if (appearance.isMiui) {
        val bg by animateColorAsState(
            targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLow,
            label = "miuiChipBg"
        )
        val fg by animateColorAsState(
            targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            label = "miuiChipFg"
        )
        Surface(
            color = bg,
            shape = CircleShape,
            border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null,
            modifier = modifier
                .clip(CircleShape)
                .clickable(onClick = onClick)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = fg,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }
    } else {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(label) },
            shape = CircleShape,
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = modifier
        )
    }
}

/**
 * Adaptive FAB: Crisp circular HyperOS Blue FAB (matching bottom-right of `image_8c631c3c.png`) in MIUI mode,
 * refractive Liquid Glass floating capsule when Liquid Glass is active, or Expressive ExtendedFAB.
 */
@Composable
fun RelayFab(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 550f),
        label = "fabScale"
    )

    when {
        appearance.isMiui -> {
            // Iconic circular HyperOS / MIUI floating action button
            Box(
                modifier = modifier
                    .scale(scale)
                    .size(58.dp)
                    .shadow(10.dp, CircleShape, spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = text,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        appearance.liquidGlassEnabled -> {
            Row(
                modifier = modifier
                    .scale(scale)
                    .liquidGlassSurface(shape = CircleShape, elevation = 16.dp, tintAlpha = 0.48f)
                    .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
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
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        else -> {
            ExtendedFloatingActionButton(
                onClick = onClick,
                shape = RoundedCornerShape(22.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(icon, contentDescription = null) },
                text = { Text(text) },
                modifier = modifier.scale(scale)
            )
        }
    }
}

/**
 * Modern Material 3 Expressive / MIUI adaptive confirmation dialog
 * (used for discarding unsaved Assign Task drafts and destructive prompts).
 */
@Composable
fun RelayConfirmDialog(
    icon: ImageVector,
    title: String,
    body: String,
    confirmLabel: String,
    dismissLabel: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    val shape = RoundedCornerShape(if (appearance.isMiui) 24.dp else 32.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val boxModifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .let { base ->
                if (appearance.liquidGlassEnabled && !appearance.isMiui) {
                    base.liquidGlassSurface(shape = shape, elevation = 20.dp, tintAlpha = 0.72f)
                } else {
                    base
                        .shadow(16.dp, shape)
                        .clip(shape)
                        .background(
                            if (appearance.isMiui) MaterialTheme.colorScheme.surfaceContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                }
            }

        Column(
            modifier = boxModifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(if (appearance.isMiui) 16.dp else 20.dp))
                    .background(
                        if (isDestructive) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isDestructive) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }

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

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RelayTonalButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(dismissLabel)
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
                        .height(48.dp)
                ) {
                    Text(confirmLabel)
                }
            }
        }
    }
}
