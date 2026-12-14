package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.RoundedCorner
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.unit.dp
import com.example.notifications.RelayDoLiveSyncService
import com.example.notifications.WorkManagerReminderScheduler
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.RelayCardDivider
import com.example.ui.components.RelayChip
import com.example.ui.components.RelayGroupedRow
import com.example.ui.components.RelayIconBadge
import com.example.ui.components.RelaySectionEyebrow
import com.example.ui.components.RelaySegmentedBar
import com.example.ui.components.RelaySolidCard
import com.example.ui.components.RelaySwitch
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.CardCornerStyle
import com.example.ui.theme.ColorPreset
import com.example.ui.theme.ColorSpec
import com.example.ui.theme.ColorStyle
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.RelayTypeTokens
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.UiDesignSystem
import kotlin.math.roundToInt

private val WORKMANAGER_INTERVAL_OPTIONS = listOf(4, 6, 8, 10, 12)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    appearance: AppAppearanceState,
    onUpdateAppearance: ((AppAppearanceState) -> AppAppearanceState) -> Unit,
    onToggleUiSystem: () -> Unit,
    onOpenWalkthroughGuide: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val adaptive = LocalAdaptiveLayout.current
    var showStyleMenu by remember { mutableStateOf(false) }
    var showSpecMenu by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Text(
                        text = "Theme & Settings",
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
                    .padding(horizontal = adaptive.horizontalPadding, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live Miniature Phone Preview
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    LivePhoneThemePreview(appearance = appearance)
                }

                // 4-Segment Theme Mode Selector: System / Light / Dark / AMOLED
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
                    ThemeModeSegment(
                        mode = ThemeMode.AMOLED,
                        selected = appearance.themeMode == ThemeMode.AMOLED,
                        icon = Icons.Outlined.Contrast,
                        badgeLabel = "AMOLED",
                        onClick = { onUpdateAppearance { it.copy(themeMode = ThemeMode.AMOLED) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_amoled")
                    )
                }

                // THEME ENGINE SWITCHER (Material 3 Expressive <-> MIUI / HyperOS)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RelaySectionEyebrow("Theme Engine")
                    RelaySolidCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                RelayIconBadge(
                                    icon = Icons.Outlined.PhoneAndroid,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Design System Engine",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (appearance.isMiui) {
                                            "MIUI / HyperOS — crisp continuous cards, toggles, and compact controls."
                                        } else {
                                            "Material 3 Expressive — bold tonal pills, high-contrast cards, and spring motion."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            RelaySegmentedBar(
                                options = UiDesignSystem.entries,
                                selected = appearance.uiDesignSystem,
                                labelOf = { it.label },
                                onSelect = { engine ->
                                    if (engine != appearance.uiDesignSystem) {
                                        onToggleUiSystem()
                                    }
                                },
                                modifier = Modifier.testTag("switch_ui_system_button")
                            )
                        }
                    }
                }

                // COLOURS — 3-Stripe Palette Cards + Full 9-Option Color Style Menu (matching Image 2!)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RelaySectionEyebrow("Colors")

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

                    // Color Style & Color Spec Solid Grouped Card (matching uploaded Image 2!)
                    RelaySolidCard {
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

                            // Sleek rounded Material 3 Color Style Menu matching Image 2 (9 official styles)
                            DropdownMenu(
                                expanded = showStyleMenu,
                                onDismissRequest = { showStyleMenu = false },
                                shape = RoundedCornerShape(22.dp),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shadowElevation = 14.dp,
                                modifier = Modifier
                                    .widthIn(min = 228.dp)
                                    .testTag("color_style_dropdown")
                            ) {
                                ColorStyle.entries.forEach { style ->
                                    val isSelected = appearance.colorStyle == style
                                    DropdownMenuItem(
                                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                        text = {
                                            Text(
                                                text = style.label,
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
                                                    contentDescription = "${style.label} selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            onUpdateAppearance { it.copy(colorStyle = style) }
                                            showStyleMenu = false
                                        },
                                        modifier = Modifier.testTag("color_style_option_${style.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        RelayCardDivider()

                        Box {
                            RelayGroupedRow(
                                icon = Icons.Outlined.Contrast,
                                title = "Color spec",
                                subtitle = appearance.colorSpec.description,
                                iconTint = MaterialTheme.colorScheme.secondary,
                                trailing = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = appearance.colorSpec.label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.UnfoldMore,
                                            contentDescription = "Choose color spec",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onClick = { showSpecMenu = true },
                                modifier = Modifier.testTag("color_spec_row")
                            )

                            DropdownMenu(
                                expanded = showSpecMenu,
                                onDismissRequest = { showSpecMenu = false },
                                shape = RoundedCornerShape(22.dp),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shadowElevation = 14.dp,
                                modifier = Modifier.widthIn(min = 210.dp)
                            ) {
                                ColorSpec.entries.forEach { spec ->
                                    val isSelected = appearance.colorSpec == spec
                                    DropdownMenuItem(
                                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                        text = {
                                            Text(
                                                text = spec.label,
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
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            onUpdateAppearance { it.copy(colorSpec = spec) }
                                            showSpecMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // SIZE -> Chunky Capsule Pill Sliders (matching uploaded Image 2!)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RelaySectionEyebrow("Size")
                    RelaySolidCard {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            RelayChunkyPillSlider(
                                label = "Interface scale",
                                value = appearance.interfaceScale,
                                valueRange = 0.85f..1.15f,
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
                                valueRange = 0.80f..1.20f,
                                stepSize = 0.05f,
                                valueLabel = "${(appearance.textScale * 100).roundToInt()}%",
                                onValueChange = { snapped ->
                                    onUpdateAppearance { it.copy(textScale = snapped) }
                                },
                                modifier = Modifier.testTag("text_size_slider")
                            )
                        }
                    }
                }

                // CARD & LAYOUT STYLING (Clean grouped design controls — every row full-row clickable!)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RelaySectionEyebrow("Cards & Visual Style")
                    RelaySolidCard {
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

                        RelayCardDivider()

                        val toggleCardBorders: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(showCardBorders = enabled) }
                        }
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

                        RelayCardDivider()

                        val toggleImportanceBar: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(showImportanceAccentBar = enabled) }
                        }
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

                        RelayCardDivider()

                        val toggleCompactCards: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(compactTaskCards = enabled) }
                        }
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

                        RelayCardDivider()

                        val toggleUseImages: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(useImagesEnabled = enabled) }
                        }
                        RelayGroupedRow(
                            icon = Icons.Outlined.Image,
                            title = "Use Illustrations",
                            subtitle = if (appearance.useImagesEnabled) {
                                "Theme-adaptive vector art shown on empty screens"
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

                        RelayCardDivider()

                        val toggleHaptics: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(hapticsEnabled = enabled) }
                        }
                        RelayGroupedRow(
                            icon = Icons.Outlined.Vibration,
                            title = "Haptic Touch Feedback",
                            subtitle = "Subtle tactile ticks when sliding navigation tabs or sliders",
                            iconTint = MaterialTheme.colorScheme.tertiary,
                            onClick = { toggleHaptics(!appearance.hapticsEnabled) },
                            trailing = {
                                RelaySwitch(
                                    checked = appearance.hapticsEnabled,
                                    onCheckedChange = toggleHaptics,
                                    modifier = Modifier.testTag("haptics_switch")
                                )
                            }
                        )
                    }
                }

                // LIVE NOTIFICATIONS, WORKMANAGER & SYNC
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RelaySectionEyebrow("Live Notifications & Reminders")
                    RelaySolidCard {
                        val toggleLiveSync: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(liveBackgroundSyncEnabled = enabled) }
                            if (enabled) {
                                RelayDoLiveSyncService.start(context)
                            } else {
                                RelayDoLiveSyncService.stop(context)
                            }
                        }
                        RelayGroupedRow(
                            icon = Icons.Outlined.NotificationsActive,
                            title = "Always-On Instant Sync",
                            subtitle = "Keeps a live connection in the background so task alerts arrive immediately even when locked.",
                            iconTint = Color(0xFF16A34A),
                            onClick = { toggleLiveSync(!appearance.liveBackgroundSyncEnabled) },
                            trailing = {
                                RelaySwitch(
                                    checked = appearance.liveBackgroundSyncEnabled,
                                    onCheckedChange = toggleLiveSync,
                                    modifier = Modifier.testTag("live_bg_sync_switch")
                                )
                            }
                        )

                        RelayCardDivider()

                        // WorkManager Periodic Incomplete Task Reminder (opt-in!)
                        val toggleWorkManager: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(workManagerReminderEnabled = enabled) }
                            WorkManagerReminderScheduler.sync(
                                context = context,
                                enabled = enabled,
                                intervalHours = appearance.workManagerIntervalHours
                            )
                        }
                        RelayGroupedRow(
                            icon = Icons.Outlined.Schedule,
                            title = "Incomplete Task Check-In",
                            subtitle = if (appearance.workManagerReminderEnabled) {
                                "WorkManager checks every ${appearance.workManagerIntervalHours}h and reminds you if any assigned task is still unfinished."
                            } else {
                                "Off — enable to receive periodic WorkManager reminders when tasks stay incomplete."
                            },
                            iconTint = MaterialTheme.colorScheme.tertiary,
                            onClick = { toggleWorkManager(!appearance.workManagerReminderEnabled) },
                            trailing = {
                                RelaySwitch(
                                    checked = appearance.workManagerReminderEnabled,
                                    onCheckedChange = toggleWorkManager,
                                    modifier = Modifier.testTag("workmanager_reminder_switch")
                                )
                            }
                        )

                        AnimatedVisibility(
                            visible = appearance.workManagerReminderEnabled,
                            enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 360f)) + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Check interval",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WORKMANAGER_INTERVAL_OPTIONS.forEach { hours ->
                                        RelayChip(
                                            selected = appearance.workManagerIntervalHours == hours,
                                            onClick = {
                                                onUpdateAppearance { it.copy(workManagerIntervalHours = hours) }
                                                WorkManagerReminderScheduler.sync(
                                                    context = context,
                                                    enabled = true,
                                                    intervalHours = hours
                                                )
                                            },
                                            label = "Every ${hours}h",
                                            modifier = Modifier.testTag("wm_interval_${hours}h")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // NAVIGATION & AGSL LIQUID GLASS
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RelaySectionEyebrow("Navigation & Liquid Glass")
                    RelaySolidCard {
                        val toggleGlassyNav: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(glassyNavBar = enabled) }
                        }
                        RelayGroupedRow(
                            icon = Icons.Outlined.BlurOn,
                            title = "Floating Glassy Nav Bar",
                            subtitle = "Touch-slide liquid lens navigation bar. Slide across tabs and release to open.",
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
                        RelayCardDivider()
                        val toggleLiquidGlass: (Boolean) -> Unit = { enabled ->
                            onUpdateAppearance { it.copy(liquidGlassEnabled = enabled) }
                        }
                        RelayGroupedRow(
                            icon = Icons.Outlined.WaterDrop,
                            title = "Liquid Glass Shader Chrome",
                            subtitle = "Live GPU backdrop-refracting glass with SDF lens optics, chromatic edge dispersion, and Fresnel sheen.",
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
                }

                // HELP & GUIDE (On-demand interactive feature tour)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RelaySectionEyebrow("Help & Guide")
                    RelaySolidCard {
                        RelayGroupedRow(
                            icon = Icons.Outlined.Explore,
                            title = "App Walkthrough Guide",
                            subtitle = "Replay the animated 4-step walkthrough of Inbox, Teams, Lockscreen Alerts, and Touch-Slide Nav.",
                            iconTint = MaterialTheme.colorScheme.primary,
                            onClick = onOpenWalkthroughGuide,
                            modifier = Modifier.testTag("settings_guide_row")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

/**
 * Custom M3 Expressive Chunky Capsule Pill Slider matching uploaded Image 2
 * (wide rounded track with solid filled bar and embedded circular handle dot).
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
    val appearance = LocalAppAppearance.current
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
            if (appearance.hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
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

/**
 * 3-Stripe Horizontal Palette Card (Coral / Bordeaux / Lavender / Wallpaper / Hyper Blue / etc.).
 */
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
private fun LivePhoneThemePreview(appearance: AppAppearanceState) {
    val cardRadius = (appearance.cardCornerRadius * 0.62f).coerceIn(7.dp, 18.dp)
    Surface(
        color = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp,
        modifier = Modifier
            .width(164.dp)
            .height(236.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RelayDo",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = appearance.uiDesignSystem.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(cardRadius))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                                )
                            )
                        )
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(cardRadius),
                    border = if (appearance.showCardBorders) {
                        BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(106.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(3) { idx ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(if (appearance.isMiui) RoundedCornerShape(4.dp) else CircleShape)
                                        .background(
                                            if (idx == 0) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainerHighest
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .height(8.dp)
                                        .fillMaxWidth(if (idx == 1) 0.65f else 0.85f)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f))
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = if (appearance.glassyNavBar) CircleShape else RoundedCornerShape(10.dp),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .size(if (idx == 0) 7.dp else 5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx == 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                )
                        )
                    }
                }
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
