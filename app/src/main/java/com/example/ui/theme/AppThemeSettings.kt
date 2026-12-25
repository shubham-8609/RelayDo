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
import com.example.domain.repository.AppearanceStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    AUTO("System"),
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
    val swatchColor: Color,
    val previewMid: Color = Color(0xFF141418),
    val previewLight: Color = Color(0xFFF6F6F9)
) {
    DYNAMIC("Wallpaper", Color(0xFFE06B58), Color(0xFF121216), Color(0xFFF8F4F2)),
    CORAL("Coral", Color(0xFFD65A47), Color(0xFF0E0E10), Color(0xFFFFFFFF)),
    BORDEAUX("Bordeaux", Color(0xFFC9A675), Color(0xFF231311), Color(0xFFF3E7DA)),
    LAVENDER("Lavender", Color(0xFFB49CE0), Color(0xFF110F18), Color(0xFFFFFFFF)),
    ROSE("Rose", Color(0xFFE91E63), Color(0xFF170E14), Color(0xFFFFF3F7)),
    BLUE("Hyper Blue", Color(0xFF277AF7), Color(0xFF0C121D), Color(0xFFF2F7FF)),
    CYAN("Cyan", Color(0xFF00BCD4), Color(0xFF0A161A), Color(0xFFF0FCFF)),
    MINT("Mint", Color(0xFF16A085), Color(0xFF0B1715), Color(0xFFF0FBF8)),
    AMBER("Amber", Color(0xFFF59E0B), Color(0xFF1A140B), Color(0xFFFFFAF0));

    companion object {
        fun fromName(raw: String?): ColorPreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DYNAMIC
    }
}

enum class ColorStyle(val label: String, val subtitle: String) {
    TONAL_SPOT("Tonal spot", "Balanced tonal palette with subtle accent harmony"),
    NEUTRAL("Neutral", "Restrained low-chroma surfaces with clean contrast"),
    VIBRANT("Vibrant", "High-chroma punchy accents across controls"),
    EXPRESSIVE("Expressive", "Bold detached secondary and tertiary hue pairings"),
    RAINBOW("Rainbow", "Playful multi-hue accents spanning the spectrum"),
    FRUIT_SALAD("Fruit salad", "Warm complementary accents with bright contrast"),
    MONOCHROME("Monochrome", "Pure grayscale minimalist elegance"),
    FIDELITY("Fidelity", "Stays tightly faithful to the exact seed hue"),
    CONTENT("Content", "Media-inspired harmonious container accents");

    companion object {
        fun fromName(raw: String?): ColorStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TONAL_SPOT
    }
}

enum class CardCornerStyle(val label: String, val dpBase: Float) {
    SHARP("Crisp", 14f),
    BALANCED("Balanced", 22f),
    ROUNDED("Soft Pill", 28f);

    companion object {
        fun fromName(raw: String?): CardCornerStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

@Immutable
data class AppAppearanceState(
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val colorPreset: ColorPreset = ColorPreset.DYNAMIC,
    val colorStyle: ColorStyle = ColorStyle.TONAL_SPOT,
    val interfaceScale: Float = 1.0f,
    val textScale: Float = 1.0f,
    val cardCornerStyle: CardCornerStyle = CardCornerStyle.BALANCED,
    val showCardBorders: Boolean = true,
    val showImportanceAccentBar: Boolean = true,
    val compactTaskCards: Boolean = false,
    val glassyNavBar: Boolean = true,
    val liquidGlassEnabled: Boolean = true,
    val glassIntensity: Float = 1.0f,
    val showTopBarHistoryButton: Boolean = true,
    val useSystemFonts: Boolean = false,
    val swipeTabsEnabled: Boolean = true,
    val liveBackgroundSyncEnabled: Boolean = true,
    val useImagesEnabled: Boolean = true,
    val workManagerReminderEnabled: Boolean = false,
    val workManagerIntervalHours: Int = 6,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartHour: Int = 22,
    val quietHoursEndHour: Int = 7,
    val preDueReminderMinutes: Int = 0
) {
    fun isWithinQuietHours(hourOfDay: Int): Boolean {
        if (!quietHoursEnabled || quietHoursStartHour == quietHoursEndHour) return false
        return if (quietHoursStartHour < quietHoursEndHour) {
            hourOfDay in quietHoursStartHour until quietHoursEndHour
        } else {
            hourOfDay >= quietHoursStartHour || hourOfDay < quietHoursEndHour
        }
    }
    val cardCornerRadius: Dp
        get() = when (cardCornerStyle) {
            CardCornerStyle.SHARP -> 14.dp
            CardCornerStyle.BALANCED -> 22.dp
            CardCornerStyle.ROUNDED -> 28.dp
        }

    val heroCornerRadius: Dp
        get() = when (cardCornerStyle) {
            CardCornerStyle.SHARP -> 18.dp
            CardCornerStyle.BALANCED -> 24.dp
            CardCornerStyle.ROUNDED -> 30.dp
        }

    val buttonShape: Shape
        get() = CircleShape

    val chipShape: Shape
        get() = CircleShape

    val sheetCornerRadius: Dp
        get() = 28.dp
}

val LocalAppAppearance = staticCompositionLocalOf { AppAppearanceState() }

class ThemePreferencesStore(context: Context) : AppearanceStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    override val state: StateFlow<AppAppearanceState> = _state.asStateFlow()

    private fun load(): AppAppearanceState = AppAppearanceState(
        themeMode = ThemeMode.fromName(prefs.getString(KEY_THEME_MODE, null)),
        colorPreset = ColorPreset.fromName(prefs.getString(KEY_COLOR_PRESET, null)),
        colorStyle = ColorStyle.fromName(prefs.getString(KEY_COLOR_STYLE, null)),
        interfaceScale = prefs.getFloat(KEY_INTERFACE_SCALE, 1.0f).coerceIn(0.90f, 1.05f),
        textScale = prefs.getFloat(KEY_TEXT_SCALE, 1.0f).coerceIn(0.85f, 1.20f),
        cardCornerStyle = CardCornerStyle.fromName(prefs.getString(KEY_CARD_CORNER_STYLE, null)),
        showCardBorders = prefs.getBoolean(KEY_SHOW_CARD_BORDERS, true),
        showImportanceAccentBar = prefs.getBoolean(KEY_SHOW_IMPORTANCE_BAR, true),
        compactTaskCards = prefs.getBoolean(KEY_COMPACT_TASK_CARDS, false),
        glassyNavBar = prefs.getBoolean(KEY_GLASSY_NAV, true),
        liquidGlassEnabled = prefs.getBoolean(KEY_LIQUID_GLASS, true),
        glassIntensity = prefs.getFloat(KEY_GLASS_INTENSITY, 1.0f).coerceIn(0.4f, 1.5f),
        showTopBarHistoryButton = prefs.getBoolean(KEY_SHOW_TOPBAR_HISTORY, true),
        useSystemFonts = prefs.getBoolean(KEY_USE_SYSTEM_FONTS, false),
        swipeTabsEnabled = prefs.getBoolean(KEY_SWIPE_TABS_ENABLED, true),
        liveBackgroundSyncEnabled = prefs.getBoolean(KEY_LIVE_BG_SYNC, true),
        useImagesEnabled = prefs.getBoolean(KEY_USE_IMAGES, true),
        workManagerReminderEnabled = prefs.getBoolean(KEY_WM_REMINDER_ENABLED, false),
        workManagerIntervalHours = prefs.getInt(KEY_WM_INTERVAL_HOURS, 6).coerceIn(1, 24),
        quietHoursEnabled = prefs.getBoolean(KEY_QUIET_HOURS_ENABLED, false),
        quietHoursStartHour = prefs.getInt(KEY_QUIET_HOURS_START, 22).coerceIn(0, 23),
        quietHoursEndHour = prefs.getInt(KEY_QUIET_HOURS_END, 7).coerceIn(0, 23),
        preDueReminderMinutes = prefs.getInt(KEY_PRE_DUE_REMINDER_MIN, 0).coerceIn(0, 120)
    )

    override fun update(transform: (AppAppearanceState) -> AppAppearanceState) {
        val next = transform(_state.value).let {
            it.copy(
                interfaceScale = it.interfaceScale.coerceIn(0.90f, 1.05f),
                textScale = it.textScale.coerceIn(0.85f, 1.20f),
                glassIntensity = it.glassIntensity.coerceIn(0.4f, 1.5f),
                workManagerIntervalHours = it.workManagerIntervalHours.coerceIn(1, 24),
                quietHoursStartHour = it.quietHoursStartHour.coerceIn(0, 23),
                quietHoursEndHour = it.quietHoursEndHour.coerceIn(0, 23),
                preDueReminderMinutes = it.preDueReminderMinutes.coerceIn(0, 120)
            )
        }
        _state.value = next
        prefs.edit()
            .putString(KEY_THEME_MODE, next.themeMode.name)
            .putString(KEY_COLOR_PRESET, next.colorPreset.name)
            .putString(KEY_COLOR_STYLE, next.colorStyle.name)
            .putFloat(KEY_INTERFACE_SCALE, next.interfaceScale)
            .putFloat(KEY_TEXT_SCALE, next.textScale)
            .putString(KEY_CARD_CORNER_STYLE, next.cardCornerStyle.name)
            .putBoolean(KEY_SHOW_CARD_BORDERS, next.showCardBorders)
            .putBoolean(KEY_SHOW_IMPORTANCE_BAR, next.showImportanceAccentBar)
            .putBoolean(KEY_COMPACT_TASK_CARDS, next.compactTaskCards)
            .putBoolean(KEY_GLASSY_NAV, next.glassyNavBar)
            .putBoolean(KEY_LIQUID_GLASS, next.liquidGlassEnabled)
            .putFloat(KEY_GLASS_INTENSITY, next.glassIntensity)
            .putBoolean(KEY_SHOW_TOPBAR_HISTORY, next.showTopBarHistoryButton)
            .putBoolean(KEY_USE_SYSTEM_FONTS, next.useSystemFonts)
            .putBoolean(KEY_SWIPE_TABS_ENABLED, next.swipeTabsEnabled)
            .putBoolean(KEY_LIVE_BG_SYNC, next.liveBackgroundSyncEnabled)
            .putBoolean(KEY_USE_IMAGES, next.useImagesEnabled)
            .putBoolean(KEY_WM_REMINDER_ENABLED, next.workManagerReminderEnabled)
            .putInt(KEY_WM_INTERVAL_HOURS, next.workManagerIntervalHours)
            .putBoolean(KEY_QUIET_HOURS_ENABLED, next.quietHoursEnabled)
            .putInt(KEY_QUIET_HOURS_START, next.quietHoursStartHour)
            .putInt(KEY_QUIET_HOURS_END, next.quietHoursEndHour)
            .putInt(KEY_PRE_DUE_REMINDER_MIN, next.preDueReminderMinutes)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "relaydo_appearance_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_COLOR_PRESET = "color_preset"
        private const val KEY_COLOR_STYLE = "color_style"
        private const val KEY_INTERFACE_SCALE = "interface_scale"
        private const val KEY_TEXT_SCALE = "text_scale"
        private const val KEY_CARD_CORNER_STYLE = "card_corner_style"
        private const val KEY_SHOW_CARD_BORDERS = "show_card_borders"
        private const val KEY_SHOW_IMPORTANCE_BAR = "show_importance_bar"
        private const val KEY_COMPACT_TASK_CARDS = "compact_task_cards"
        private const val KEY_GLASSY_NAV = "glassy_nav"
        private const val KEY_LIQUID_GLASS = "liquid_glass"
        private const val KEY_GLASS_INTENSITY = "glass_intensity"
        private const val KEY_SHOW_TOPBAR_HISTORY = "show_topbar_history"
        private const val KEY_USE_SYSTEM_FONTS = "use_system_fonts"
        private const val KEY_SWIPE_TABS_ENABLED = "swipe_tabs_enabled"
        private const val KEY_LIVE_BG_SYNC = "live_bg_sync"
        private const val KEY_USE_IMAGES = "use_images"
        private const val KEY_WM_REMINDER_ENABLED = "wm_reminder_enabled"
        private const val KEY_WM_INTERVAL_HOURS = "wm_interval_hours"
        private const val KEY_QUIET_HOURS_ENABLED = "quiet_hours_enabled"
        private const val KEY_QUIET_HOURS_START = "quiet_hours_start_hour"
        private const val KEY_QUIET_HOURS_END = "quiet_hours_end_hour"
        private const val KEY_PRE_DUE_REMINDER_MIN = "pre_due_reminder_min"
    }
}
