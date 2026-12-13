package com.example.ui.theme

import android.os.Build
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
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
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

    val colorScheme = remember(appearance, isDark, isAmoled, context) {
        val baseScheme = if (appearance.colorPreset == ColorPreset.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            val seed = if (appearance.colorPreset == ColorPreset.DYNAMIC) {
                IndigoPrimaryLight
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
            isMiui = appearance.isMiui
        )
    }

    val scaledTypography = remember(appearance.interfaceScale) {
        scaleTypography(RelayDoTypography, appearance.interfaceScale)
    }

    val activeShapes = if (appearance.isMiui) MiuiShapes else ExpressiveShapes

    CompositionLocalProvider(LocalAppAppearance provides appearance) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = scaledTypography,
            shapes = activeShapes,
            content = content
        )
    }
}

private fun applyDesignSystemAndAmoled(
    scheme: ColorScheme,
    isDark: Boolean,
    isAmoled: Boolean,
    isMiui: Boolean
): ColorScheme {
    var updated = scheme

    if (isMiui) {
        val hyperBlue = Color(0xFF277AF7)
        val activeMiuiPrimary = if (scheme.primary == IndigoPrimaryDark || scheme.primary == IndigoPrimaryLight) {
            hyperBlue
        } else {
            lerp(scheme.primary, hyperBlue, 0.55f)
        }
        updated = if (isDark) {
            updated.copy(
                primary = activeMiuiPrimary,
                onPrimary = Color.White,
                primaryContainer = activeMiuiPrimary.copy(alpha = 0.22f),
                onPrimaryContainer = Color(0xFF7CB2FF),
                background = Color(0xFF000000),
                onBackground = Color(0xFFF5F5F7),
                surface = Color(0xFF000000),
                onSurface = Color(0xFFF5F5F7),
                surfaceContainerLow = Color(0xFF1F1F1F),
                surfaceContainer = Color(0xFF222224),
                surfaceContainerHigh = Color(0xFF2B2B2F),
                surfaceContainerHighest = Color(0xFF3A3A40),
                surfaceVariant = Color(0xFF242428),
                onSurfaceVariant = Color(0xFF9E9EA6),
                outlineVariant = Color(0xFF2C2C32)
            )
        } else {
            updated.copy(
                primary = activeMiuiPrimary,
                onPrimary = Color.White,
                primaryContainer = activeMiuiPrimary.copy(alpha = 0.14f),
                onPrimaryContainer = Color(0xFF0D5BD9),
                background = Color(0xFFF7F7F7),
                onBackground = Color(0xFF18181A),
                surface = Color(0xFFF7F7F7),
                onSurface = Color(0xFF18181A),
                surfaceContainerLow = Color(0xFFFFFFFF),
                surfaceContainer = Color(0xFFFFFFFF),
                surfaceContainerHigh = Color(0xFFEFEFF2),
                surfaceContainerHighest = Color(0xFFE3E4E8),
                surfaceVariant = Color(0xFFEEEEF2),
                onSurfaceVariant = Color(0xFF686870),
                outlineVariant = Color(0xFFE6E6EC)
            )
        }
    }

    if (isAmoled && isDark) {
        updated = updated.copy(
            background = Color(0xFF000000),
            surface = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF0C0C0E),
            surfaceContainer = Color(0xFF141417),
            surfaceContainerHigh = Color(0xFF1D1D22),
            surfaceContainerHighest = Color(0xFF26262C),
            outlineVariant = Color(0xFF2A2A32)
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
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(seed.toArgb(), hsv)
    val baseHue = hsv[0]

    val satMultiplier = when (style) {
        ColorStyle.TONAL_SPOT -> 0.85f
        ColorStyle.VIBRANT -> 1.15f
        ColorStyle.EXPRESSIVE -> 1.05f
        ColorStyle.NEUTRAL -> 0.32f
    } * if (spec == ColorSpec.SPEC_2025) 1.06f else 0.94f

    val secondaryHueShift = when (style) {
        ColorStyle.EXPRESSIVE -> 55f
        ColorStyle.VIBRANT -> 24f
        else -> 14f
    }
    val tertiaryHueShift = when (style) {
        ColorStyle.EXPRESSIVE -> 135f
        ColorStyle.VIBRANT -> 64f
        else -> 42f
    }

    val pHue = baseHue
    val sHue = (baseHue + secondaryHueShift) % 360f
    val tHue = (baseHue + tertiaryHueShift) % 360f

    val surfaceTintAlpha = when (style) {
        ColorStyle.NEUTRAL -> 0.02f
        ColorStyle.VIBRANT -> 0.09f
        ColorStyle.EXPRESSIVE -> 0.11f
        ColorStyle.TONAL_SPOT -> 0.06f
    } * if (spec == ColorSpec.SPEC_2025) 1.15f else 0.9f

    val primary = if (dark) {
        hsvColor(pHue, (0.58f * satMultiplier).coerceIn(0.18f, 0.88f), 0.95f)
    } else {
        hsvColor(pHue, (0.76f * satMultiplier).coerceIn(0.24f, 0.95f), 0.72f)
    }
    val onPrimary = if (primary.luminance() > 0.45f) Color(0xFF16131D) else Color(0xFFFFFFFF)

    val primaryContainer = if (dark) {
        hsvColor(pHue, (0.62f * satMultiplier).coerceIn(0.18f, 0.85f), 0.36f)
    } else {
        hsvColor(pHue, (0.28f * satMultiplier).coerceIn(0.08f, 0.42f), 0.96f)
    }
    val onPrimaryContainer = if (dark) {
        hsvColor(pHue, 0.16f, 0.98f)
    } else {
        hsvColor(pHue, 0.80f, 0.22f)
    }

    val secondary = if (dark) {
        hsvColor(sHue, (0.42f * satMultiplier).coerceIn(0.12f, 0.72f), 0.86f)
    } else {
        hsvColor(sHue, (0.52f * satMultiplier).coerceIn(0.16f, 0.78f), 0.56f)
    }
    val onSecondary = if (secondary.luminance() > 0.45f) Color(0xFF141819) else Color(0xFFFFFFFF)

    val secondaryContainer = if (dark) {
        hsvColor(sHue, (0.44f * satMultiplier).coerceIn(0.14f, 0.65f), 0.28f)
    } else {
        hsvColor(sHue, (0.22f * satMultiplier).coerceIn(0.06f, 0.34f), 0.93f)
    }
    val onSecondaryContainer = if (dark) {
        hsvColor(sHue, 0.14f, 0.95f)
    } else {
        hsvColor(sHue, 0.68f, 0.20f)
    }

    val tertiary = if (dark) {
        hsvColor(tHue, (0.58f * satMultiplier).coerceIn(0.18f, 0.85f), 0.90f)
    } else {
        hsvColor(tHue, (0.68f * satMultiplier).coerceIn(0.22f, 0.88f), 0.64f)
    }
    val onTertiary = if (tertiary.luminance() > 0.45f) Color(0xFF1D1316) else Color(0xFFFFFFFF)

    val tertiaryContainer = if (dark) {
        hsvColor(tHue, (0.55f * satMultiplier).coerceIn(0.16f, 0.78f), 0.30f)
    } else {
        hsvColor(tHue, (0.24f * satMultiplier).coerceIn(0.08f, 0.36f), 0.95f)
    }
    val onTertiaryContainer = if (dark) {
        hsvColor(tHue, 0.14f, 0.96f)
    } else {
        hsvColor(tHue, 0.76f, 0.22f)
    }

    return if (dark) {
        val baseBg = lerp(Color(0xFF111114), seed, surfaceTintAlpha)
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
            onTertiaryContainer = onTertiaryContainer,
            background = baseBg,
            onBackground = Color(0xFFF2EFF6),
            surface = baseBg,
            onSurface = Color(0xFFF2EFF6),
            surfaceVariant = lerp(Color(0xFF28262E), seed, surfaceTintAlpha * 1.4f),
            onSurfaceVariant = Color(0xFFC9C4D3),
            surfaceContainerLow = lerp(Color(0xFF18171C), seed, surfaceTintAlpha * 1.15f),
            surfaceContainer = lerp(Color(0xFF201E25), seed, surfaceTintAlpha * 1.3f),
            surfaceContainerHigh = lerp(Color(0xFF2A2830), seed, surfaceTintAlpha * 1.45f),
            surfaceContainerHighest = lerp(Color(0xFF35323C), seed, surfaceTintAlpha * 1.6f),
            outlineVariant = lerp(Color(0xFF433F4D), seed, surfaceTintAlpha)
        )
    } else {
        val baseBg = lerp(Color(0xFFFDFCFE), seed, surfaceTintAlpha * 0.45f)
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
            onTertiaryContainer = onTertiaryContainer,
            background = baseBg,
            onBackground = Color(0xFF191722),
            surface = baseBg,
            onSurface = Color(0xFF191722),
            surfaceVariant = lerp(Color(0xFFEBE7F3), seed, surfaceTintAlpha * 0.9f),
            onSurfaceVariant = Color(0xFF494557),
            surfaceContainerLow = lerp(Color(0xFFF6F4FA), seed, surfaceTintAlpha * 0.65f),
            surfaceContainer = lerp(Color(0xFFF0EDF6), seed, surfaceTintAlpha * 0.8f),
            surfaceContainerHigh = lerp(Color(0xFFE8E4F1), seed, surfaceTintAlpha * 0.95f),
            surfaceContainerHighest = lerp(Color(0xFFDFDAE9), seed, surfaceTintAlpha * 1.1f),
            outlineVariant = lerp(Color(0xFFCBC5D9), seed, surfaceTintAlpha)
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
