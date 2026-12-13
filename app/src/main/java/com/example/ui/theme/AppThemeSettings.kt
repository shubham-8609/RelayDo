package com.example.ui.theme

import android.content.Context
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    AUTO("Auto"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED");

    companion object {
        fun fromName(raw: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class ColorPreset(
    val label: String,
    val swatchColor: Color
) {
    DYNAMIC("Wallpaper", Color(0xFFF3B7BA)),
    CORAL("Coral", Color(0xFFF44336)),
    ROSE("Rose", Color(0xFFE91E63)),
    PURPLE("Orchid", Color(0xFF9C27B0)),
    VIOLET("Violet", Color(0xFF673AB7)),
    INDIGO("Indigo", Color(0xFF3F51B5)),
    BLUE("Hyper Blue", Color(0xFF277AF7)),
    CYAN("Cyan", Color(0xFF00BCD4)),
    MINT("Mint", Color(0xFF009688)),
    AMBER("Amber", Color(0xFFFF9800));

    companion object {
        fun fromName(raw: String?): ColorPreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DYNAMIC
    }
}

enum class ColorStyle(val label: String, val subtitle: String) {
    TONAL_SPOT("Tonal spot", "Balanced pastel surfaces with vibrant accents"),
    VIBRANT("Vibrant", "High-chroma playful containers and buttons"),
    EXPRESSIVE("Expressive", "Bold secondary/tertiary hue shifts"),
    NEUTRAL("Neutral", "Calm monochrome canvas with crisp highlights");

    companion object {
        fun fromName(raw: String?): ColorStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TONAL_SPOT
    }
}

enum class ColorSpec(val label: String, val description: String) {
    SPEC_2025("Spec 2025", "2025 applies to Tonal spot, Neutral, Vibrant and Expressive"),
    CLASSIC("Classic", "Standard Material 3 tonal contrast curves");

    companion object {
        fun fromName(raw: String?): ColorSpec =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SPEC_2025
    }
}

enum class UiDesignSystem(val label: String, val shortLabel: String) {
    MATERIAL_3_EXPRESSIVE("Material 3 Expressive", "M3 Expressive"),
    MIUI("MIUI / HyperOS", "MIUI");

    companion object {
        fun fromName(raw: String?): UiDesignSystem =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MATERIAL_3_EXPRESSIVE
    }
}

@Immutable
data class AppAppearanceState(
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val colorPreset: ColorPreset = ColorPreset.DYNAMIC,
    val colorStyle: ColorStyle = ColorStyle.TONAL_SPOT,
    val colorSpec: ColorSpec = ColorSpec.SPEC_2025,
    val interfaceScale: Float = 1.0f,
    val uiDesignSystem: UiDesignSystem = UiDesignSystem.MATERIAL_3_EXPRESSIVE,
    val glassyNavBar: Boolean = true,
    val liquidGlassEnabled: Boolean = true
) {
    val isMiui: Boolean
        get() = uiDesignSystem == UiDesignSystem.MIUI

    val cardCornerRadius: Dp
        get() = if (isMiui) 18.dp else 28.dp

    val heroCornerRadius: Dp
        get() = if (isMiui) 20.dp else 32.dp

    val buttonShape: Shape
        get() = if (isMiui) RoundedCornerShape(16.dp) else CircleShape

    val chipShape: Shape
        get() = if (isMiui) CircleShape else CircleShape

    val sheetCornerRadius: Dp
        get() = if (isMiui) 24.dp else 32.dp
}

val LocalAppAppearance = staticCompositionLocalOf { AppAppearanceState() }

class ThemePreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppAppearanceState> = _state.asStateFlow()

    private fun load(): AppAppearanceState = AppAppearanceState(
        themeMode = ThemeMode.fromName(prefs.getString(KEY_THEME_MODE, null)),
        colorPreset = ColorPreset.fromName(prefs.getString(KEY_COLOR_PRESET, null)),
        colorStyle = ColorStyle.fromName(prefs.getString(KEY_COLOR_STYLE, null)),
        colorSpec = ColorSpec.fromName(prefs.getString(KEY_COLOR_SPEC, null)),
        interfaceScale = prefs.getFloat(KEY_INTERFACE_SCALE, 1.0f).coerceIn(0.85f, 1.15f),
        uiDesignSystem = UiDesignSystem.fromName(prefs.getString(KEY_UI_SYSTEM, null)),
        glassyNavBar = prefs.getBoolean(KEY_GLASSY_NAV, true),
        liquidGlassEnabled = prefs.getBoolean(KEY_LIQUID_GLASS, true)
    )

    fun update(transform: (AppAppearanceState) -> AppAppearanceState) {
        val next = transform(_state.value).let {
            it.copy(interfaceScale = it.interfaceScale.coerceIn(0.85f, 1.15f))
        }
        _state.value = next
        prefs.edit()
            .putString(KEY_THEME_MODE, next.themeMode.name)
            .putString(KEY_COLOR_PRESET, next.colorPreset.name)
            .putString(KEY_COLOR_STYLE, next.colorStyle.name)
            .putString(KEY_COLOR_SPEC, next.colorSpec.name)
            .putFloat(KEY_INTERFACE_SCALE, next.interfaceScale)
            .putString(KEY_UI_SYSTEM, next.uiDesignSystem.name)
            .putBoolean(KEY_GLASSY_NAV, next.glassyNavBar)
            .putBoolean(KEY_LIQUID_GLASS, next.liquidGlassEnabled)
            .apply()
    }

    fun toggleUiDesignSystem() {
        update { current ->
            val nextSystem = if (current.uiDesignSystem == UiDesignSystem.MATERIAL_3_EXPRESSIVE) {
                UiDesignSystem.MIUI
            } else {
                UiDesignSystem.MATERIAL_3_EXPRESSIVE
            }
            current.copy(uiDesignSystem = nextSystem)
        }
    }

    companion object {
        private const val PREFS_NAME = "relaydo_appearance_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_COLOR_PRESET = "color_preset"
        private const val KEY_COLOR_STYLE = "color_style"
        private const val KEY_COLOR_SPEC = "color_spec"
        private const val KEY_INTERFACE_SCALE = "interface_scale"
        private const val KEY_UI_SYSTEM = "ui_system"
        private const val KEY_GLASSY_NAV = "glassy_nav"
        private const val KEY_LIQUID_GLASS = "liquid_glass"
    }
}
