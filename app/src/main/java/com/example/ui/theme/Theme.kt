package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.materialkolor.dynamiccolor.ColorSpec as MkColorSpec
import com.materialkolor.dynamiccolor.DynamicColor
import com.materialkolor.dynamiccolor.DynamicScheme
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeContent
import com.materialkolor.scheme.SchemeExpressive
import com.materialkolor.scheme.SchemeFidelity
import com.materialkolor.scheme.SchemeFruitSalad
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeRainbow
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant

val LocalIsDarkTheme = compositionLocalOf { false }
val LocalRelayScaledDensity = compositionLocalOf<Density?> { null }

/**
 * Re-applies RelayDo's user-scaled Density (both UI and text fontScale) and readable
 * content tint inside ModalBottomSheets and Dialogs whose platform windows would otherwise
 * reset LocalDensity back to raw DisplayMetrics.
 */
@Composable
fun ProvideRelayScaledDensity(
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit
) {
    val targetDensity = LocalRelayScaledDensity.current ?: LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides targetDensity,
        LocalContentColor provides contentColor
    ) {
        content()
    }
}

/**
 * Semantic theme-aware colors that automatically shift to accessible high-contrast tones
 * in Monochrome style rather than clashing with hardcoded green/amber/red hexes.
 */
@Composable
fun relaySuccessColor(): Color {
    val appearance = LocalAppAppearance.current
    val isDark = LocalIsDarkTheme.current
    return when {
        appearance.colorStyle == ColorStyle.MONOCHROME -> MaterialTheme.colorScheme.primary
        isDark -> Color(0xFF34D399)
        else -> Color(0xFF15803D)
    }
}

@Composable
fun relayWarningColor(): Color {
    val appearance = LocalAppAppearance.current
    val isDark = LocalIsDarkTheme.current
    return when {
        appearance.colorStyle == ColorStyle.MONOCHROME -> MaterialTheme.colorScheme.secondary
        isDark -> Color(0xFFFBBF24)
        else -> Color(0xFFD97706)
    }
}

private fun buildMaterialColorScheme(
    seedColor: Color,
    isDark: Boolean,
    isAmoled: Boolean,
    style: ColorStyle,
    spec: ColorSpec
): ColorScheme {
    val hct = Hct.fromInt(seedColor.toArgb())
    val specVersion = when (spec) {
        ColorSpec.SPEC_2025 -> MkColorSpec.SpecVersion.SPEC_2025
        ColorSpec.CLASSIC -> MkColorSpec.SpecVersion.SPEC_2021
    }
    val platform = DynamicScheme.Platform.PHONE
    val scheme: DynamicScheme = when (style) {
        ColorStyle.TONAL_SPOT -> SchemeTonalSpot(hct, isDark, 0.0, specVersion, platform)
        ColorStyle.NEUTRAL -> SchemeNeutral(hct, isDark, 0.0, specVersion, platform)
        ColorStyle.VIBRANT -> SchemeVibrant(hct, isDark, 0.0, specVersion, platform)
        ColorStyle.EXPRESSIVE -> SchemeExpressive(hct, isDark, 0.0, specVersion, platform)
        ColorStyle.RAINBOW -> SchemeRainbow(hct, isDark, 0.0, specVersion, platform)
        ColorStyle.FRUIT_SALAD -> SchemeFruitSalad(hct, isDark, 0.0, specVersion, platform)
        ColorStyle.MONOCHROME -> SchemeMonochrome(hct, isDark, 0.0, specVersion, platform)
        ColorStyle.FIDELITY -> SchemeFidelity(hct, isDark, 0.0, specVersion, platform)
        ColorStyle.CONTENT -> SchemeContent(hct, isDark, 0.0, specVersion, platform)
    }

    val mdc = MaterialDynamicColors()
    fun c(dc: DynamicColor) = Color(scheme.getArgb(dc))

    val base = ColorScheme(
        primary = c(mdc.primary),
        onPrimary = c(mdc.onPrimary),
        primaryContainer = c(mdc.primaryContainer),
        onPrimaryContainer = c(mdc.onPrimaryContainer),
        inversePrimary = c(mdc.inversePrimary),
        secondary = c(mdc.secondary),
        onSecondary = c(mdc.onSecondary),
        secondaryContainer = c(mdc.secondaryContainer),
        onSecondaryContainer = c(mdc.onSecondaryContainer),
        tertiary = c(mdc.tertiary),
        onTertiary = c(mdc.onTertiary),
        tertiaryContainer = c(mdc.tertiaryContainer),
        onTertiaryContainer = c(mdc.onTertiaryContainer),
        background = c(mdc.background),
        onBackground = c(mdc.onBackground),
        surface = c(mdc.surface),
        onSurface = c(mdc.onSurface),
        surfaceVariant = c(mdc.surfaceVariant),
        onSurfaceVariant = c(mdc.onSurfaceVariant),
        surfaceTint = c(mdc.surfaceTint),
        inverseSurface = c(mdc.inverseSurface),
        inverseOnSurface = c(mdc.inverseOnSurface),
        error = c(mdc.error),
        onError = c(mdc.onError),
        errorContainer = c(mdc.errorContainer),
        onErrorContainer = c(mdc.onErrorContainer),
        outline = c(mdc.outline),
        outlineVariant = c(mdc.outlineVariant),
        scrim = c(mdc.scrim),
        surfaceBright = c(mdc.surfaceBright),
        surfaceDim = c(mdc.surfaceDim),
        surfaceContainer = c(mdc.surfaceContainer),
        surfaceContainerHigh = c(mdc.surfaceContainerHigh),
        surfaceContainerHighest = c(mdc.surfaceContainerHighest),
        surfaceContainerLow = c(mdc.surfaceContainerLow),
        surfaceContainerLowest = c(mdc.surfaceContainerLowest),
        primaryFixed = c(mdc.primaryFixed),
        primaryFixedDim = c(mdc.primaryFixedDim),
        onPrimaryFixed = c(mdc.onPrimaryFixed),
        onPrimaryFixedVariant = c(mdc.onPrimaryFixedVariant),
        secondaryFixed = c(mdc.secondaryFixed),
        secondaryFixedDim = c(mdc.secondaryFixedDim),
        onSecondaryFixed = c(mdc.onSecondaryFixed),
        onSecondaryFixedVariant = c(mdc.onSecondaryFixedVariant),
        tertiaryFixed = c(mdc.tertiaryFixed),
        tertiaryFixedDim = c(mdc.tertiaryFixedDim),
        onTertiaryFixed = c(mdc.onTertiaryFixed),
        onTertiaryFixedVariant = c(mdc.onTertiaryFixedVariant)
    )

    return if (isDark && isAmoled) {
        base.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0C0E12),
            surfaceContainer = Color(0xFF13161C),
            surfaceContainerHigh = Color(0xFF1B1F27),
            surfaceContainerHighest = Color(0xFF232833),
            surfaceVariant = Color(0xFF171A21),
            outlineVariant = Color(0xFF282D37)
        )
    } else {
        base
    }
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val spec = spring<Color>(stiffness = Spring.StiffnessMediumLow)
    return target.copy(
        primary = animateColorAsState(target.primary, spec, label = "p").value,
        onPrimary = animateColorAsState(target.onPrimary, spec, label = "op").value,
        primaryContainer = animateColorAsState(target.primaryContainer, spec, label = "pc").value,
        onPrimaryContainer = animateColorAsState(target.onPrimaryContainer, spec, label = "opc").value,
        inversePrimary = animateColorAsState(target.inversePrimary, spec, label = "ip").value,
        secondary = animateColorAsState(target.secondary, spec, label = "s").value,
        onSecondary = animateColorAsState(target.onSecondary, spec, label = "os").value,
        secondaryContainer = animateColorAsState(target.secondaryContainer, spec, label = "sc").value,
        onSecondaryContainer = animateColorAsState(target.onSecondaryContainer, spec, label = "osc").value,
        tertiary = animateColorAsState(target.tertiary, spec, label = "t").value,
        onTertiary = animateColorAsState(target.onTertiary, spec, label = "ot").value,
        tertiaryContainer = animateColorAsState(target.tertiaryContainer, spec, label = "tc").value,
        onTertiaryContainer = animateColorAsState(target.onTertiaryContainer, spec, label = "otc").value,
        background = animateColorAsState(target.background, spec, label = "bg").value,
        onBackground = animateColorAsState(target.onBackground, spec, label = "obg").value,
        surface = animateColorAsState(target.surface, spec, label = "sf").value,
        onSurface = animateColorAsState(target.onSurface, spec, label = "osf").value,
        surfaceVariant = animateColorAsState(target.surfaceVariant, spec, label = "sfv").value,
        onSurfaceVariant = animateColorAsState(target.onSurfaceVariant, spec, label = "osfv").value,
        surfaceContainerLowest = animateColorAsState(target.surfaceContainerLowest, spec, label = "sclw").value,
        surfaceContainerLow = animateColorAsState(target.surfaceContainerLow, spec, label = "scl").value,
        surfaceContainer = animateColorAsState(target.surfaceContainer, spec, label = "scn").value,
        surfaceContainerHigh = animateColorAsState(target.surfaceContainerHigh, spec, label = "sch").value,
        surfaceContainerHighest = animateColorAsState(target.surfaceContainerHighest, spec, label = "schh").value,
        inverseSurface = animateColorAsState(target.inverseSurface, spec, label = "isf").value,
        inverseOnSurface = animateColorAsState(target.inverseOnSurface, spec, label = "iosf").value,
        error = animateColorAsState(target.error, spec, label = "err").value,
        onError = animateColorAsState(target.onError, spec, label = "oerr").value,
        errorContainer = animateColorAsState(target.errorContainer, spec, label = "errc").value,
        onErrorContainer = animateColorAsState(target.onErrorContainer, spec, label = "oerrc").value,
        outline = animateColorAsState(target.outline, spec, label = "out").value,
        outlineVariant = animateColorAsState(target.outlineVariant, spec, label = "outv").value,
        scrim = animateColorAsState(target.scrim, spec, label = "scrim").value
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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

    val targetColorScheme = remember(
        appearance.colorPreset,
        appearance.colorStyle,
        appearance.colorSpec,
        appearance.themeMode,
        isDark,
        context
    ) {
        if (appearance.colorPreset == ColorPreset.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val dynamicBase = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (appearance.colorStyle == ColorStyle.TONAL_SPOT &&
                appearance.colorSpec == ColorSpec.CLASSIC &&
                !isAmoled
            ) {
                dynamicBase
            } else {
                buildMaterialColorScheme(
                    seedColor = dynamicBase.primary,
                    isDark = isDark,
                    isAmoled = isAmoled,
                    style = appearance.colorStyle,
                    spec = appearance.colorSpec
                )
            }
        } else {
            val seed = if (appearance.colorPreset == ColorPreset.DYNAMIC) {
                if (isDark) IndigoPrimaryDark else IndigoPrimaryLight
            } else {
                appearance.colorPreset.swatchColor
            }
            buildMaterialColorScheme(
                seedColor = seed,
                isDark = isDark,
                isAmoled = isAmoled,
                style = appearance.colorStyle,
                spec = appearance.colorSpec
            )
        }
    }

    val animatedScheme = animateColorScheme(targetColorScheme)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    val cornerDp = appearance.cardCornerStyle.dpBase
    val activeShapes = remember(cornerDp) {
        Shapes(
            extraSmall = RoundedCornerShape((cornerDp * 0.42f).dp),
            small = RoundedCornerShape((cornerDp * 0.62f).dp),
            medium = RoundedCornerShape((cornerDp * 0.88f).dp),
            large = RoundedCornerShape(cornerDp.dp),
            extraLarge = RoundedCornerShape((cornerDp * 1.24f).dp)
        )
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, appearance.interfaceScale, appearance.textScale) {
        Density(
            density = (baseDensity.density * appearance.interfaceScale).coerceIn(0.75f * baseDensity.density, 1.35f * baseDensity.density),
            fontScale = (baseDensity.fontScale * appearance.textScale).coerceIn(0.75f * baseDensity.fontScale, 1.50f * baseDensity.fontScale)
        )
    }

    val activeTypography = remember(appearance.useSystemFonts) {
        buildRelayTypography(useSystemFonts = appearance.useSystemFonts)
    }

    CompositionLocalProvider(
        LocalAppAppearance provides appearance,
        LocalIsDarkTheme provides isDark,
        LocalRelayScaledDensity provides scaledDensity,
        LocalDensity provides scaledDensity,
        LocalContentColor provides animatedScheme.onBackground
    ) {
        MaterialExpressiveTheme(
            colorScheme = animatedScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = activeShapes,
            typography = activeTypography
        ) {
            CompositionLocalProvider(LocalContentColor provides animatedScheme.onBackground) {
                content()
            }
        }
    }
}
