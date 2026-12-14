package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import android.graphics.Color as AndroidColor

val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

val MiuiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun RelayDoTheme(
    appearance: AppAppearanceState = AppAppearanceState(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (appearance.themeMode) {
        ThemeMode.AUTO -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val isAmoled = appearance.themeMode == ThemeMode.AMOLED
    val context = LocalContext.current

    val targetColorScheme = remember(appearance, isDark, isAmoled, context) {
        val baseScheme = if (
            appearance.colorPreset == ColorPreset.DYNAMIC &&
            appearance.colorStyle == ColorStyle.TONAL_SPOT &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            val seed = if (appearance.colorPreset == ColorPreset.DYNAMIC) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
                } else {
                    IndigoPrimaryLight
                }
            } else {
                appearance.colorPreset.swatchColor
            }
            buildSeedColorScheme(
                seed = seed,
                dark = isDark,
                style = appearance.colorStyle,
                spec = appearance.colorSpec
            )
        }
        applyDesignSystemAndAmoled(
            scheme = baseScheme,
            isDark = isDark,
            isAmoled = isAmoled,
            isMiui = appearance.isMiui,
            isMonochrome = appearance.colorStyle == ColorStyle.MONOCHROME
        )
    }

    // Silky-smooth animated theme cross-fade across palette, dark/light, and Color Style switches
    val animatedScheme = animateColorScheme(targetColorScheme)

    val combinedScale = (appearance.interfaceScale * appearance.textScale).coerceIn(0.76f, 1.32f)
    val scaledTypography = remember(combinedScale) {
        scaleTypography(RelayDoTypography, combinedScale)
    }

    val activeShapes = if (appearance.isMiui) MiuiShapes else ExpressiveShapes

    CompositionLocalProvider(LocalAppAppearance provides appearance) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = scaledTypography,
            shapes = activeShapes,
            content = content
        )
    }
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 320, easing = FastOutSlowInEasing)
    val primary by animateColorAsState(target.primary, spec, label = "cPrimary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "cOnPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "cPrimaryCont")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "cOnPrimaryCont")
    val secondary by animateColorAsState(target.secondary, spec, label = "cSecondary")
    val onSecondary by animateColorAsState(target.onSecondary, spec, label = "cOnSecondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "cSecondaryCont")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, spec, label = "cOnSecondaryCont")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "cTertiary")
    val onTertiary by animateColorAsState(target.onTertiary, spec, label = "cOnTertiary")
    val tertiaryContainer by animateColorAsState(target.tertiaryContainer, spec, label = "cTertiaryCont")
    val onTertiaryContainer by animateColorAsState(target.onTertiaryContainer, spec, label = "cOnTertiaryCont")
    val background by animateColorAsState(target.background, spec, label = "cBg")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "cOnBg")
    val surface by animateColorAsState(target.surface, spec, label = "cSurface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "cOnSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "cSurfVar")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "cOnSurfVar")
    val surfaceContainerLow by animateColorAsState(target.surfaceContainerLow, spec, label = "cSurfLow")
    val surfaceContainer by animateColorAsState(target.surfaceContainer, spec, label = "cSurf")
    val surfaceContainerHigh by animateColorAsState(target.surfaceContainerHigh, spec, label = "cSurfHigh")
    val surfaceContainerHighest by animateColorAsState(target.surfaceContainerHighest, spec, label = "cSurfHighest")
    val outlineVariant by animateColorAsState(target.outlineVariant, spec, label = "cOutlineVar")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outlineVariant = outlineVariant
    )
}

private fun applyDesignSystemAndAmoled(
    scheme: ColorScheme,
    isDark: Boolean,
    isAmoled: Boolean,
    isMiui: Boolean,
    isMonochrome: Boolean
): ColorScheme {
    // Enforce crisp solid card elevation hierarchy across both engines
    var updated = if (isDark) {
        scheme.copy(
            background = Color(0xFF070709),
            surface = Color(0xFF070709),
            surfaceContainerLowest = Color(0xFF0E0E11),
            surfaceContainerLow = Color(0xFF151519),
            surfaceContainer = Color(0xFF1C1C21),
            surfaceContainerHigh = Color(0xFF24242B),
            surfaceContainerHighest = Color(0xFF2E2E36),
            outlineVariant = Color(0xFF2A2A32)
        )
    } else {
        scheme.copy(
            background = Color(0xFFF3F4F8),
            surface = Color(0xFFF3F4F8),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFFFFFF),
            surfaceContainer = Color(0xFFF7F7FA),
            surfaceContainerHigh = Color(0xFFECEEF4),
            surfaceContainerHighest = Color(0xFFE2E5EE),
            outlineVariant = Color(0xFFE1E3EC)
        )
    }

    if (isMiui && !isMonochrome) {
        val hyperBlue = Color(0xFF277AF7)
        val activeMiuiPrimary = if (scheme.primary == IndigoPrimaryDark || scheme.primary == IndigoPrimaryLight) {
            hyperBlue
        } else {
            lerp(scheme.primary, hyperBlue, 0.45f)
        }
        updated = if (isDark) {
            updated.copy(
                primary = activeMiuiPrimary,
                onPrimary = Color.White,
                primaryContainer = Color(0xFF162742),
                onPrimaryContainer = Color(0xFF88BAFF),
                background = Color(0xFF000000),
                onBackground = Color(0xFFF5F5F7),
                surface = Color(0xFF000000),
                onSurface = Color(0xFFF5F5F7),
                surfaceContainerLow = Color(0xFF18181B),
                surfaceContainer = Color(0xFF1F1F23),
                surfaceContainerHigh = Color(0xFF28282E),
                surfaceContainerHighest = Color(0xFF34343C),
                surfaceVariant = Color(0xFF202025),
                onSurfaceVariant = Color(0xFF9E9EA8),
                outlineVariant = Color(0xFF2A2A31)
            )
        } else {
            updated.copy(
                primary = activeMiuiPrimary,
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE7F0FF),
                onPrimaryContainer = Color(0xFF0D5BD9),
                background = Color(0xFFF5F6F9),
                onBackground = Color(0xFF16161A),
                surface = Color(0xFFF5F6F9),
                onSurface = Color(0xFF16161A),
                surfaceContainerLow = Color(0xFFFFFFFF),
                surfaceContainer = Color(0xFFFFFFFF),
                surfaceContainerHigh = Color(0xFFEFEFF4),
                surfaceContainerHighest = Color(0xFFE3E5EC),
                surfaceVariant = Color(0xFFEEEEF3),
                onSurfaceVariant = Color(0xFF64646E),
                outlineVariant = Color(0xFFE4E5EC)
            )
        }
    }

    if (isAmoled && isDark) {
        updated = updated.copy(
            background = Color(0xFF000000),
            surface = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF121214),
            surfaceContainer = Color(0xFF18181C),
            surfaceContainerHigh = Color(0xFF212127),
            surfaceContainerHighest = Color(0xFF2B2B32),
            outlineVariant = Color(0xFF25252C)
        )
    }

    return updated
}

private fun buildSeedColorScheme(
    seed: Color,
    dark: Boolean,
    style: ColorStyle,
    spec: ColorSpec
): ColorScheme {
    // Pure Monochrome grayscale style
    if (style == ColorStyle.MONOCHROME) {
        return if (dark) {
            darkColorScheme(
                primary = Color(0xFFF2F2F5),
                onPrimary = Color(0xFF111114),
                primaryContainer = Color(0xFF2B2B30),
                onPrimaryContainer = Color(0xFFF2F2F5),
                secondary = Color(0xFFC4C4CC),
                onSecondary = Color(0xFF16161A),
                secondaryContainer = Color(0xFF242429),
                onSecondaryContainer = Color(0xFFE5E5EB),
                tertiary = Color(0xFF9C9CA6),
                onTertiary = Color(0xFF141418),
                tertiaryContainer = Color(0xFF202026),
                onTertiaryContainer = Color(0xFFDCDCE2)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF1C1C21),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFE5E5EC),
                onPrimaryContainer = Color(0xFF141418),
                secondary = Color(0xFF52525C),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFECECF2),
                onSecondaryContainer = Color(0xFF202026),
                tertiary = Color(0xFF72727E),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFFF0F0F5),
                onTertiaryContainer = Color(0xFF2C2C34)
            )
        }
    }

    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(seed.toArgb(), hsv)
    val baseHue = hsv[0]
    val baseSat = hsv[1]

    val is2025Eligible = style in setOf(
        ColorStyle.TONAL_SPOT,
        ColorStyle.NEUTRAL,
        ColorStyle.VIBRANT,
        ColorStyle.EXPRESSIVE
    )
    val specBoost = if (spec == ColorSpec.SPEC_2025 && is2025Eligible) 1.07f else 0.96f

    val satMultiplier = when (style) {
        ColorStyle.TONAL_SPOT -> 0.86f
        ColorStyle.NEUTRAL -> 0.30f
        ColorStyle.VIBRANT -> 1.18f
        ColorStyle.EXPRESSIVE -> 1.08f
        ColorStyle.RAINBOW -> 1.12f
        ColorStyle.FRUIT_SALAD -> 1.10f
        ColorStyle.FIDELITY -> (baseSat.coerceIn(0.45f, 1.0f) * 1.25f)
        ColorStyle.CONTENT -> 0.78f
        ColorStyle.MONOCHROME -> 0.0f
    } * specBoost

    val primaryHueShift = when (style) {
        ColorStyle.EXPRESSIVE -> 12f
        ColorStyle.FRUIT_SALAD -> -28f
        else -> 0f
    }
    val secondaryHueShift = when (style) {
        ColorStyle.EXPRESSIVE -> 68f
        ColorStyle.VIBRANT -> 24f
        ColorStyle.RAINBOW -> 120f
        ColorStyle.FRUIT_SALAD -> 52f
        ColorStyle.FIDELITY -> 8f
        ColorStyle.CONTENT -> 18f
        else -> 14f
    }
    val tertiaryHueShift = when (style) {
        ColorStyle.EXPRESSIVE -> 142f
        ColorStyle.VIBRANT -> 64f
        ColorStyle.RAINBOW -> 240f
        ColorStyle.FRUIT_SALAD -> 185f
        ColorStyle.FIDELITY -> 32f
        ColorStyle.CONTENT -> 54f
        else -> 42f
    }

    val pHue = ((baseHue + primaryHueShift) % 360f + 360f) % 360f
    val sHue = ((baseHue + secondaryHueShift) % 360f + 360f) % 360f
    val tHue = ((baseHue + tertiaryHueShift) % 360f + 360f) % 360f

    val primary = if (dark) {
        hsvColor(pHue, (0.60f * satMultiplier).coerceIn(0.16f, 0.90f), 0.94f)
    } else {
        hsvColor(pHue, (0.76f * satMultiplier).coerceIn(0.22f, 0.96f), 0.72f)
    }
    val onPrimary = if (primary.luminance() > 0.45f) Color(0xFF16131D) else Color(0xFFFFFFFF)

    val primaryContainer = if (dark) {
        hsvColor(pHue, (0.58f * satMultiplier).coerceIn(0.16f, 0.84f), 0.28f)
    } else {
        hsvColor(pHue, (0.24f * satMultiplier).coerceIn(0.08f, 0.38f), 0.95f)
    }
    val onPrimaryContainer = if (dark) {
        hsvColor(pHue, 0.16f, 0.98f)
    } else {
        hsvColor(pHue, 0.80f, 0.22f)
    }

    val secondary = if (dark) {
        hsvColor(sHue, (0.48f * satMultiplier).coerceIn(0.12f, 0.78f), 0.88f)
    } else {
        hsvColor(sHue, (0.56f * satMultiplier).coerceIn(0.16f, 0.82f), 0.56f)
    }
    val onSecondary = if (secondary.luminance() > 0.45f) Color(0xFF141819) else Color(0xFFFFFFFF)

    val secondaryContainer = if (dark) {
        hsvColor(sHue, (0.46f * satMultiplier).coerceIn(0.14f, 0.68f), 0.24f)
    } else {
        hsvColor(sHue, (0.22f * satMultiplier).coerceIn(0.06f, 0.34f), 0.93f)
    }
    val onSecondaryContainer = if (dark) {
        hsvColor(sHue, 0.14f, 0.95f)
    } else {
        hsvColor(sHue, 0.68f, 0.20f)
    }

    val tertiary = if (dark) {
        hsvColor(tHue, (0.60f * satMultiplier).coerceIn(0.18f, 0.88f), 0.92f)
    } else {
        hsvColor(tHue, (0.70f * satMultiplier).coerceIn(0.22f, 0.90f), 0.62f)
    }
    val onTertiary = if (tertiary.luminance() > 0.45f) Color(0xFF1D1316) else Color(0xFFFFFFFF)

    val tertiaryContainer = if (dark) {
        hsvColor(tHue, (0.56f * satMultiplier).coerceIn(0.16f, 0.80f), 0.26f)
    } else {
        hsvColor(tHue, (0.24f * satMultiplier).coerceIn(0.08f, 0.36f), 0.95f)
    }
    val onTertiaryContainer = if (dark) {
        hsvColor(tHue, 0.14f, 0.96f)
    } else {
        hsvColor(tHue, 0.76f, 0.22f)
    }

    return if (dark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer
        )
    }
}

private fun hsvColor(hue: Float, saturation: Float, value: Float): Color {
    return Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value)))
}

private fun scaleTypography(base: Typography, scale: Float): Typography {
    if (scale == 1.0f) return base
    fun TextStyle.scaled(): TextStyle = copy(
        fontSize = if (fontSize != TextUnit.Unspecified) fontSize * scale else fontSize,
        lineHeight = if (lineHeight != TextUnit.Unspecified) lineHeight * scale else lineHeight
    )
    return Typography(
        displayLarge = base.displayLarge.scaled(),
        displayMedium = base.displayMedium.scaled(),
        displaySmall = base.displaySmall.scaled(),
        headlineLarge = base.headlineLarge.scaled(),
        headlineMedium = base.headlineMedium.scaled(),
        headlineSmall = base.headlineSmall.scaled(),
        titleLarge = base.titleLarge.scaled(),
        titleMedium = base.titleMedium.scaled(),
        titleSmall = base.titleSmall.scaled(),
        bodyLarge = base.bodyLarge.scaled(),
        bodyMedium = base.bodyMedium.scaled(),
        bodySmall = base.bodySmall.scaled(),
        labelLarge = base.labelLarge.scaled(),
        labelMedium = base.labelMedium.scaled(),
        labelSmall = base.labelSmall.scaled()
    )
}
