package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.BorderOuter
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DensitySmall
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RoundedCorner
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.RelayCardDivider
import com.example.ui.components.RelayGroupedRow
import com.example.ui.components.RelayIconBadge
import com.example.ui.components.RelayIconButton
import com.example.ui.components.RelayPopupMenu
import com.example.ui.components.RelayPredictiveBackContainer
import com.example.ui.components.RelaySearchHighlightBox
import com.example.ui.components.RelaySectionEyebrow
import com.example.ui.components.RelaySegmentedBar
import com.example.ui.components.RelaySolidCard
import com.example.ui.components.RelaySwitch
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.CardCornerStyle
import com.example.ui.theme.ColorPreset
import com.example.ui.theme.ColorStyle
import com.example.ui.theme.RelayTypeTokens
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemesScreen(
    appearance: AppAppearanceState,
    onUpdateAppearance: ((AppAppearanceState) -> AppAppearanceState) -> Unit,
    initialExpandSection: String? = null,
    initialHighlightOption: String? = null,
    onBack: () -> Unit
) {
    val adaptive = LocalAdaptiveLayout.current
    var showStyleMenu by remember { mutableStateOf(false) }

    var showSizeAndFonts by rememberSaveable(initialExpandSection) { mutableStateOf(initialExpandSection == "size") }
    var showNavigationSection by rememberSaveable(initialExpandSection) { mutableStateOf(initialExpandSection == "navigation") }
    var showVisualStyleSection by rememberSaveable(initialExpandSection) { mutableStateOf(initialExpandSection == "style") }
    var showLiquidSection by rememberSaveable(initialExpandSection) { mutableStateOf(initialExpandSection == "liquid") }
    var highlightedOption by remember(initialExpandSection, initialHighlightOption) {
        mutableStateOf(initialHighlightOption)
    }

    val oledReq = remember { BringIntoViewRequester() }
    val fontScaleReq = remember { BringIntoViewRequester() }
    val systemFontsReq = remember { BringIntoViewRequester() }
    val swipeTabsReq = remember { BringIntoViewRequester() }
    val topBarHistoryReq = remember { BringIntoViewRequester() }
    val colorStyleReq = remember { BringIntoViewRequester() }
    val cardStyleReq = remember { BringIntoViewRequester() }
    val cardBordersReq = remember { BringIntoViewRequester() }
    val importanceBarReq = remember { BringIntoViewRequester() }
    val compactCardsReq = remember { BringIntoViewRequester() }
    val illustrationsReq = remember { BringIntoViewRequester() }
    val floatingNavReq = remember { BringIntoViewRequester() }
    val liquidGlassReq = remember { BringIntoViewRequester() }

    LaunchedEffect(initialExpandSection, initialHighlightOption) {
        val target = initialHighlightOption ?: return@LaunchedEffect
        delay(if (initialExpandSection != null) 280L else 120L)
        when (target) {
            "oled_black" -> oledReq.bringIntoView()
            "font_scale" -> fontScaleReq.bringIntoView()
            "system_fonts" -> systemFontsReq.bringIntoView()
            "swipe_tabs" -> swipeTabsReq.bringIntoView()
            "topbar_history" -> topBarHistoryReq.bringIntoView()
            "color_style" -> colorStyleReq.bringIntoView()
            "card_style" -> cardStyleReq.bringIntoView()
            "card_borders" -> cardBordersReq.bringIntoView()
            "importance_bar" -> importanceBarReq.bringIntoView()
            "compact_cards" -> compactCardsReq.bringIntoView()
            "illustrations" -> illustrationsReq.bringIntoView()
            "floating_nav" -> floatingNavReq.bringIntoView()
            "liquid_glass" -> liquidGlassReq.bringIntoView()
        }
        delay(1650L)
        if (highlightedOption == target) {
            highlightedOption = null
        }
    }

    RelayPredictiveBackContainer(onBack = onBack) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    navigationIcon = {
                        RelayIconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("themes_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    title = {
                        Text(
                            text = "Themes & Appearance",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = adaptive.horizontalPadding, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. PRIMARY OPEN CARD #1 — Appearance & Colors (most frequent controls)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        RelaySectionEyebrow("Theme & Colors")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThemeModeSegment(
                                mode = ThemeMode.AUTO,
                                selected = appearance.themeMode == ThemeMode.AUTO,
                                icon = Icons.Outlined.AutoAwesome,
                                badgeLabel = "System",
                                onClick = { onUpdateAppearance { it.copy(themeMode = ThemeMode.AUTO) } },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_mode_auto")
                            )
                            ThemeModeSegment(
                                mode = ThemeMode.LIGHT,
                                selected = appearance.themeMode == ThemeMode.LIGHT,
                                icon = Icons.Outlined.LightMode,
                                badgeLabel = "Light",
                                onClick = { onUpdateAppearance { it.copy(themeMode = ThemeMode.LIGHT) } },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_mode_light")
                            )
                            ThemeModeSegment(
                                mode = ThemeMode.DARK,
                                selected = appearance.themeMode == ThemeMode.DARK,
                                icon = Icons.Outlined.DarkMode,
                                badgeLabel = "Dark",
                                onClick = { onUpdateAppearance { it.copy(themeMode = ThemeMode.DARK) } },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_mode_dark")
                            )
                            RelaySearchHighlightBox(
                                highlighted = highlightedOption == "oled_black",
                                modifier = Modifier
                                    .weight(1f)
                                    .bringIntoViewRequester(oledReq)
                            ) {
                                ThemeModeSegment(
                                    mode = ThemeMode.AMOLED,
                                    selected = appearance.themeMode == ThemeMode.AMOLED,
                                    icon = Icons.Outlined.Contrast,
                                    badgeLabel = "AMOLED",
                                    onClick = { onUpdateAppearance { it.copy(themeMode = ThemeMode.AMOLED) } },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("theme_mode_amoled")
                                )
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(ColorPreset.entries) { preset ->
                                PaletteStripeCard(
                                    preset = preset,
                                    selected = appearance.colorPreset == preset,
                                    dynamicPrimary = MaterialTheme.colorScheme.primary,
                                    onClick = {
                                        onUpdateAppearance { it.copy(colorPreset = preset) }
                                    }
                                )
                            }
                        }
                    }

                    CollapsibleSettingsCard(
                        icon = Icons.Outlined.FormatSize,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Size & Typography",
                        summary = "${(appearance.interfaceScale * 100).roundToInt()}% UI • ${(appearance.textScale * 100).roundToInt()}% text" +
                            if (appearance.useSystemFonts) " • System font" else "",
                        expanded = showSizeAndFonts,
                        onToggle = { showSizeAndFonts = !showSizeAndFonts },
                        testTag = "section_size_typography"
                    ) {
                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "font_scale",
                            modifier = Modifier.bringIntoViewRequester(fontScaleReq)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                RelayChunkyPillSlider(
                                    label = "Interface scale",
                                    value = appearance.interfaceScale,
                                    valueRange = 0.90f..1.05f,
                                    stepSize = 0.05f,
                                    valueLabel = "${(appearance.interfaceScale * 100).roundToInt()}%",
                                    onValueChange = { snapped ->
                                        onUpdateAppearance { it.copy(interfaceScale = snapped) }
                                    },
                                    modifier = Modifier.testTag("interface_scale_slider")
                                )

                                RelayChunkyPillSlider(
                                    label = "Text size",
                                    value = appearance.textScale,
                                    valueRange = 0.85f..1.20f,
                                    stepSize = 0.05f,
                                    valueLabel = "${(appearance.textScale * 100).roundToInt()}%",
                                    onValueChange = { snapped ->
                                        onUpdateAppearance { it.copy(textScale = snapped) }
                                    },
                                    modifier = Modifier.testTag("text_size_slider")
                                )
                            }
                        }

                        RelayCardDivider()

                        val toggleSystemFonts: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(useSystemFonts = enabled) }
                        }
                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "system_fonts",
                            modifier = Modifier.bringIntoViewRequester(systemFontsReq)
                        ) {
                            RelayGroupedRow(
                                icon = Icons.Outlined.TextFields,
                                title = "Use System Fonts",
                                subtitle = if (appearance.useSystemFonts) {
                                    "Follows your device default system font"
                                } else {
                                    "Uses RelayDo curated sans & mono typography"
                                },
                                iconTint = MaterialTheme.colorScheme.secondary,
                                onClick = { toggleSystemFonts(!appearance.useSystemFonts) },
                                trailing = {
                                    RelaySwitch(
                                        checked = appearance.useSystemFonts,
                                        onCheckedChange = toggleSystemFonts,
                                        modifier = Modifier.testTag("system_fonts_switch")
                                    )
                                }
                            )
                        }
                    }

                    // 5. COLLAPSED BY DEFAULT — Navigation & Gestures
                    CollapsibleSettingsCard(
                        icon = Icons.Outlined.Swipe,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        title = "Navigation & Gestures",
                        summary = (if (appearance.swipeTabsEnabled) "Swipe tabs on" else "Swipe off") +
                            if (appearance.showTopBarHistoryButton) " • History in bar" else " • History hidden",
                        expanded = showNavigationSection,
                        onToggle = { showNavigationSection = !showNavigationSection },
                        testTag = "section_navigation"
                    ) {
                        val toggleSwipeTabs: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(swipeTabsEnabled = enabled) }
                        }
                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "swipe_tabs",
                            modifier = Modifier.bringIntoViewRequester(swipeTabsReq)
                        ) {
                            RelayGroupedRow(
                                icon = Icons.Outlined.Swipe,
                                title = "Swipe Between Tabs",
                                subtitle = if (appearance.swipeTabsEnabled) {
                                    "Slide horizontally on free space or Sent cards to switch tabs"
                                } else {
                                    "Off — switch tabs only from the navigation bar"
                                },
                                iconTint = MaterialTheme.colorScheme.tertiary,
                                onClick = { toggleSwipeTabs(!appearance.swipeTabsEnabled) },
                                trailing = {
                                    RelaySwitch(
                                        checked = appearance.swipeTabsEnabled,
                                        onCheckedChange = toggleSwipeTabs,
                                        modifier = Modifier.testTag("swipe_tabs_switch")
                                    )
                                }
                            )
                        }

                        RelayCardDivider()

                        val toggleTopBarHistory: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(showTopBarHistoryButton = enabled) }
                        }
                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "topbar_history",
                            modifier = Modifier.bringIntoViewRequester(topBarHistoryReq)
                        ) {
                            RelayGroupedRow(
                                icon = Icons.Outlined.History,
                                title = "History Button in Top Bar",
                                subtitle = if (appearance.showTopBarHistoryButton) {
                                    "Shown in toolbar (also accessible inside Profile)"
                                } else {
                                    "Hidden from toolbar — open Task History via Profile"
                                },
                                iconTint = MaterialTheme.colorScheme.secondary,
                                onClick = { toggleTopBarHistory(!appearance.showTopBarHistoryButton) },
                                trailing = {
                                    RelaySwitch(
                                        checked = appearance.showTopBarHistoryButton,
                                        onCheckedChange = toggleTopBarHistory,
                                        modifier = Modifier.testTag("topbar_history_switch")
                                    )
                                }
                            )
                        }
                    }

                    // 6. COLLAPSED BY DEFAULT — Visual Style & Cards (Material 3 Expressive)
                    CollapsibleSettingsCard(
                        icon = Icons.Outlined.Tune,
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        title = "Visual Style & Cards",
                        summary = "${appearance.colorStyle.label} • ${appearance.cardCornerStyle.label}",
                        expanded = showVisualStyleSection,
                        onToggle = { showVisualStyleSection = !showVisualStyleSection },
                        testTag = "section_visual_style"
                    ) {
                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "color_style",
                            modifier = Modifier.bringIntoViewRequester(colorStyleReq)
                        ) {
                            Box {
                                RelayGroupedRow(
                                    icon = Icons.Outlined.Palette,
                                    title = "Color style",
                                    subtitle = appearance.colorStyle.subtitle,
                                    iconTint = MaterialTheme.colorScheme.primary,
                                    trailing = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = appearance.colorStyle.label,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.UnfoldMore,
                                                contentDescription = "Choose color style",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    onClick = { showStyleMenu = true },
                                    modifier = Modifier.testTag("color_style_row")
                                )

                                RelayPopupMenu(
                                    expanded = showStyleMenu,
                                    items = ColorStyle.entries,
                                    selectedItem = appearance.colorStyle,
                                    labelOf = { it.label },
                                    onSelect = { style ->
                                        onUpdateAppearance { it.copy(colorStyle = style) }
                                    },
                                    onDismissRequest = { showStyleMenu = false },
                                    minWidth = 228.dp,
                                    modifier = Modifier.testTag("color_style_dropdown")
                                )
                            }
                        }

                        RelayCardDivider()

                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "card_style",
                            modifier = Modifier.bringIntoViewRequester(cardStyleReq)
                        ) {
                            Column(
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    RelayIconBadge(
                                        icon = Icons.Outlined.RoundedCorner,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = "Card Corner Shape",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Adjust corner curvature across cards and panels",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                RelaySegmentedBar(
                                    options = CardCornerStyle.entries,
                                    selected = appearance.cardCornerStyle,
                                    labelOf = { it.label },
                                    onSelect = { style ->
                                        onUpdateAppearance { it.copy(cardCornerStyle = style) }
                                    },
                                    modifier = Modifier.testTag("card_corner_style_bar")
                                )
                            }
                        }

                        RelayCardDivider()

                        val toggleCardBorders: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(showCardBorders = enabled) }
                        }
                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "card_borders",
                            modifier = Modifier.bringIntoViewRequester(cardBordersReq)
                        ) {
                            RelayGroupedRow(
                                icon = Icons.Outlined.BorderOuter,
                                title = "Crisp Hairline Borders",
                                subtitle = if (appearance.showCardBorders) {
                                    "Subtle 0.8dp hairline borders outline cards"
                                } else {
                                    "Borderless flat tonal cards"
                                },
                                iconTint = MaterialTheme.colorScheme.secondary,
                                onClick = { toggleCardBorders(!appearance.showCardBorders) },
                                trailing = {
                                    RelaySwitch(
                                        checked = appearance.showCardBorders,
                                        onCheckedChange = toggleCardBorders,
                                        modifier = Modifier.testTag("card_borders_switch")
                                    )
                                }
                            )
                        }

                        RelayCardDivider()

                        val toggleImportanceBar: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(showImportanceAccentBar = enabled) }
                        }
                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "importance_bar",
                            modifier = Modifier.bringIntoViewRequester(importanceBarReq)
                        ) {
                            RelayGroupedRow(
                                icon = Icons.Outlined.VerticalSplit,
                                title = "Priority Accent Strip",
                                subtitle = "Color-coded left bar on task cards for instant urgency scanning",
                                iconTint = MaterialTheme.colorScheme.tertiary,
                                onClick = { toggleImportanceBar(!appearance.showImportanceAccentBar) },
                                trailing = {
                                    RelaySwitch(
                                        checked = appearance.showImportanceAccentBar,
                                        onCheckedChange = toggleImportanceBar,
                                        modifier = Modifier.testTag("importance_bar_switch")
                                    )
                                }
                            )
                        }

                        RelayCardDivider()

                        val toggleCompactCards: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(compactTaskCards = enabled) }
                        }
                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "compact_cards",
                            modifier = Modifier.bringIntoViewRequester(compactCardsReq)
                        ) {
                            RelayGroupedRow(
                                icon = Icons.Outlined.DensitySmall,
                                title = "Compact Task Cards",
                                subtitle = if (appearance.compactTaskCards) {
                                    "Tighter spacing to fit more tasks on screen"
                                } else {
                                    "Comfortable breathing room between task cards"
                                },
                                iconTint = MaterialTheme.colorScheme.primary,
                                onClick = { toggleCompactCards(!appearance.compactTaskCards) },
                                trailing = {
                                    RelaySwitch(
                                        checked = appearance.compactTaskCards,
                                        onCheckedChange = toggleCompactCards,
                                        modifier = Modifier.testTag("compact_cards_switch")
                                    )
                                }
                            )
                        }

                        RelayCardDivider()

                        val toggleUseImages: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(useImagesEnabled = enabled) }
                        }
                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "illustrations",
                            modifier = Modifier.bringIntoViewRequester(illustrationsReq)
                        ) {
                            RelayGroupedRow(
                                icon = Icons.Outlined.Image,
                                title = "Use Illustrations",
                                subtitle = if (appearance.useImagesEnabled) {
                                    "Theme-adaptive artwork shown on empty screens"
                                } else {
                                    "Off — empty screens stay minimal without illustrations"
                                },
                                iconTint = MaterialTheme.colorScheme.secondary,
                                onClick = { toggleUseImages(!appearance.useImagesEnabled) },
                                trailing = {
                                    RelaySwitch(
                                        checked = appearance.useImagesEnabled,
                                        onCheckedChange = toggleUseImages,
                                        modifier = Modifier.testTag("use_images_switch")
                                    )
                                }
                            )
                        }
                    }

                    // 7. COLLAPSED BY DEFAULT — Liquid Glass & Advanced Experimental Effects
                    CollapsibleSettingsCard(
                        icon = Icons.Outlined.WaterDrop,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Liquid Glass & Experimental Chrome",
                        summary = when {
                            appearance.liquidGlassEnabled && appearance.glassyNavBar ->
                                "Floating glass pill + ${(appearance.glassIntensity * 100).roundToInt()}% refraction"
                            appearance.glassyNavBar -> "Floating ink capsule nav"
                            else -> "Classic standard solid nav bar"
                        },
                        expanded = showLiquidSection,
                        onToggle = { showLiquidSection = !showLiquidSection },
                        testTag = "section_liquid_glass"
                    ) {
                        val toggleGlassyNav: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(glassyNavBar = enabled) }
                        }
                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "floating_nav",
                            modifier = Modifier.bringIntoViewRequester(floatingNavReq)
                        ) {
                            RelayGroupedRow(
                                icon = Icons.Outlined.BlurOn,
                                title = "Floating Glassy Nav Pill",
                                subtitle = if (appearance.glassyNavBar) {
                                    "Translucent refracting pill — drag across tabs to scrub"
                                } else {
                                    "Standard solid bottom bar without drag scrubbing"
                                },
                                iconTint = MaterialTheme.colorScheme.primary,
                                onClick = { toggleGlassyNav(!appearance.glassyNavBar) },
                                trailing = {
                                    RelaySwitch(
                                        checked = appearance.glassyNavBar,
                                        onCheckedChange = toggleGlassyNav,
                                        modifier = Modifier.testTag("glassy_nav_switch")
                                    )
                                }
                            )
                        }

                        RelayCardDivider()

                        val toggleLiquidGlass: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(liquidGlassEnabled = enabled) }
                        }
                        RelaySearchHighlightBox(
                            highlighted = highlightedOption == "liquid_glass",
                            modifier = Modifier.bringIntoViewRequester(liquidGlassReq)
                        ) {
                            RelayGroupedRow(
                                icon = Icons.Outlined.WaterDrop,
                                title = "Liquid Glass Shader Chrome",
                                subtitle = "Live GPU backdrop-refracting glass with SDF lens optics and Fresnel sheen.",
                                iconTint = MaterialTheme.colorScheme.tertiary,
                                onClick = { toggleLiquidGlass(!appearance.liquidGlassEnabled) },
                                trailing = {
                                    RelaySwitch(
                                        checked = appearance.liquidGlassEnabled,
                                        onCheckedChange = toggleLiquidGlass,
                                        modifier = Modifier.testTag("liquid_glass_switch")
                                    )
                                }
                            )
                        }

                        AnimatedVisibility(
                            visible = appearance.liquidGlassEnabled || appearance.glassyNavBar,
                            enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 360f)) + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp, top = 4.dp)
                            ) {
                                RelayCardDivider(modifier = Modifier.padding(bottom = 12.dp))
                                RelayChunkyPillSlider(
                                    label = "Glass Refraction Depth",
                                    value = appearance.glassIntensity,
                                    valueRange = 0.4f..1.5f,
                                    stepSize = 0.1f,
                                    valueLabel = "${(appearance.glassIntensity * 100).roundToInt()}%",
                                    onValueChange = { snapped ->
                                        onUpdateAppearance { it.copy(glassIntensity = snapped) }
                                    },
                                    modifier = Modifier.testTag("glass_intensity_slider")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun CollapsibleSettingsCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "collapseChevron_$testTag"
    )
    RelaySolidCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RelayIconBadge(icon = icon, tint = iconTint)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(chevronRotation)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                RelayCardDivider()
                content()
            }
        }
    }
}

/**
 * Custom M3 Expressive Chunky Capsule Pill Slider.
 */
@Composable
private fun RelayChunkyPillSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    stepSize: Float,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.01f)
    val rawFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 480f),
        label = "pillSliderFrac_$label"
    )

    fun updateFromX(x: Float) {
        val frac = (x / trackWidthPx).coerceIn(0f, 1f)
        val raw = valueRange.start + frac * span
        val snapped = ((raw / stepSize).roundToInt() * stepSize)
            .coerceIn(valueRange.start, valueRange.endInclusive)
        if (kotlin.math.abs(snapped - value) >= stepSize * 0.5f) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onValueChange(snapped)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(valueRange, stepSize, value) {
                    detectTapGestures { offset -> updateFromX(offset.x) }
                }
                .pointerInput(valueRange, stepSize, value) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        updateFromX(change.position.x)
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val minPillWidth = 30.dp
            val fillWidth = minPillWidth + (maxWidth - minPillWidth) * animatedFraction

            Box(
                modifier = Modifier
                    .width(fillWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    .padding(end = 4.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun PaletteStripeCard(
    preset: ColorPreset,
    selected: Boolean,
    dynamicPrimary: Color,
    onClick: () -> Unit
) {
    val accentColor = if (preset == ColorPreset.DYNAMIC) dynamicPrimary else preset.swatchColor
    val shape = RoundedCornerShape(18.dp)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        border = BorderStroke(
            width = if (selected) 2.dp else 0.8.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .width(114.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("color_swatch_${preset.name.lowercase()}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(accentColor)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(preset.previewMid)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(preset.previewLight)
                    )
                }
                if (selected) {
                    val checkFg = if (accentColor.luminance() > 0.45f) Color(0xFF141418) else Color.White
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                            .border(1.5.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "${preset.label} selected",
                            tint = checkFg,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = preset.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ThemeModeSegment(
    mode: ThemeMode,
    selected: Boolean,
    icon: ImageVector,
    badgeLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "modeSegmentBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "modeSegmentFg"
    )
    val shape = RoundedCornerShape(16.dp)

    Surface(
        color = bgColor,
        shape = shape,
        border = if (!selected) BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = mode.label,
                tint = contentColor,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = badgeLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
