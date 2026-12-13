package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.example.ui.components.RelayPrimaryButton
import com.example.ui.components.RelaySwitch
import com.example.ui.components.liquidGlassSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.ColorPreset
import com.example.ui.theme.ColorSpec
import com.example.ui.theme.ColorStyle
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.UiDesignSystem
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    appearance: AppAppearanceState,
    onUpdateAppearance: ((AppAppearanceState) -> AppAppearanceState) -> Unit,
    onToggleUiSystem: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var showStyleMenu by remember { mutableStateOf(false) }
    var showSpecMenu by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(appearance.cardCornerRadius)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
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
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Live Miniature Phone Preview Mockup (inspired by screenshot)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    LivePhoneThemePreview(appearance = appearance)
                }

                // 4-Segment Theme Mode Selector: Auto / Light / Dark / AMOLED
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeModeSegment(
                        mode = ThemeMode.AUTO,
                        selected = appearance.themeMode == ThemeMode.AUTO,
                        icon = Icons.Rounded.AutoAwesome,
                        badgeLetter = "A",
                        onClick = { onUpdateAppearance { it.copy(themeMode = ThemeMode.AUTO) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_auto")
                    )
                    ThemeModeSegment(
                        mode = ThemeMode.LIGHT,
                        selected = appearance.themeMode == ThemeMode.LIGHT,
                        icon = Icons.Rounded.LightMode,
                        onClick = { onUpdateAppearance { it.copy(themeMode = ThemeMode.LIGHT) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_light")
                    )
                    ThemeModeSegment(
                        mode = ThemeMode.DARK,
                        selected = appearance.themeMode == ThemeMode.DARK,
                        icon = Icons.Rounded.DarkMode,
                        onClick = { onUpdateAppearance { it.copy(themeMode = ThemeMode.DARK) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_dark")
                    )
                    ThemeModeSegment(
                        mode = ThemeMode.AMOLED,
                        selected = appearance.themeMode == ThemeMode.AMOLED,
                        icon = Icons.Rounded.Contrast,
                        onClick = { onUpdateAppearance { it.copy(themeMode = ThemeMode.AMOLED) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_amoled")
                    )
                }

                // Colors Section
                SectionHeader("Colors")

                // Circular Color Swatches Carousel
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = cardShape,
                    border = if (appearance.isMiui) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(ColorPreset.entries) { preset ->
                            val isSelected = appearance.colorPreset == preset
                            val swatchBg = if (preset == ColorPreset.DYNAMIC) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                preset.swatchColor
                            }
                            val checkColor = if (swatchBg.luminance() > 0.45f) Color(0xFF1A1622) else Color.White

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else Modifier
                                    )
                                    .padding(if (isSelected) 4.dp else 0.dp)
                                    .clip(CircleShape)
                                    .background(swatchBg)
                                    .clickable {
                                        onUpdateAppearance { it.copy(colorPreset = preset) }
                                    }
                                    .testTag("color_swatch_${preset.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "${preset.label} selected",
                                        tint = checkColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Color Style & Color Spec Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = cardShape,
                    border = if (appearance.isMiui) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        // Color style row
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showStyleMenu = true }
                                    .padding(horizontal = 16.dp, vertical = 16.dp)
                                    .testTag("color_style_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SettingsIconBadge(Icons.Rounded.Palette)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Color style",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = appearance.colorStyle.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.UnfoldMore,
                                        contentDescription = "Choose color style",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showStyleMenu,
                                onDismissRequest = { showStyleMenu = false }
                            ) {
                                ColorStyle.entries.forEach { style ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(style.label, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    style.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        trailingIcon = if (appearance.colorStyle == style) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null) }
                                        } else null,
                                        onClick = {
                                            onUpdateAppearance { it.copy(colorStyle = style) }
                                            showStyleMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        // Color spec row
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showSpecMenu = true }
                                    .padding(horizontal = 16.dp, vertical = 16.dp)
                                    .testTag("color_spec_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SettingsIconBadge(Icons.Rounded.Contrast)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Color spec",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = appearance.colorSpec.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = appearance.colorSpec.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.UnfoldMore,
                                        contentDescription = "Choose color spec",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showSpecMenu,
                                onDismissRequest = { showSpecMenu = false }
                            ) {
                                ColorSpec.entries.forEach { spec ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(spec.label, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    spec.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        trailingIcon = if (appearance.colorSpec == spec) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null) }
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

                // Size -> Interface Scale
                SectionHeader("Size")

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = cardShape,
                    border = if (appearance.isMiui) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Interface scale",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${(appearance.interfaceScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = appearance.interfaceScale,
                            onValueChange = { raw ->
                                val snapped = (raw * 20f).roundToInt() / 20f
                                onUpdateAppearance { it.copy(interfaceScale = snapped) }
                            },
                            valueRange = 0.85f..1.15f,
                            steps = 5,
                            modifier = Modifier.testTag("interface_scale_slider")
                        )
                    }
                }

                // One-Click UI System Switch (Material 3 Expressive <-> MIUI)
                SectionHeader("UI System")

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = cardShape,
                    border = if (appearance.isMiui) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SettingsIconBadge(Icons.Rounded.PhoneAndroid)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Design Language",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (appearance.isMiui) {
                                        "Active: MIUI / HyperOS — crisp continuous cards, hairline borders, and clean flat surfaces."
                                    } else {
                                        "Active: Material 3 Expressive — bold tonal pills, organic shapes, and vibrant containers."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Instant One-Click System Switch Button
                        RelayPrimaryButton(
                            onClick = onToggleUiSystem,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("switch_ui_system_button")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (appearance.isMiui) {
                                    "Switch to Material 3 Expressive"
                                } else {
                                    "Switch Entire UI to MIUI"
                                }
                            )
                        }
                    }
                }

                // Liquid Glass & Touch-Slide Navigation Bar Section
                SectionHeader("Glass & Navigation")

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = cardShape,
                    border = if (appearance.isMiui) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SettingsIconBadge(Icons.Rounded.WaterDrop)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Liquid Glass Effect",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Translucent refractive glass capsules with specular rim highlights across top bar, FAB, cards, and nav.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            RelaySwitch(
                                checked = appearance.liquidGlassEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateAppearance { it.copy(liquidGlassEnabled = enabled) }
                                },
                                modifier = Modifier.testTag("liquid_glass_switch")
                            )
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SettingsIconBadge(Icons.Rounded.BlurOn)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Floating Glassy Nav Bar",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Slide your finger across tabs and release to open. Works in both M3 and MIUI modes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            RelaySwitch(
                                checked = appearance.glassyNavBar,
                                onCheckedChange = { enabled ->
                                    onUpdateAppearance { it.copy(glassyNavBar = enabled) }
                                },
                                modifier = Modifier.testTag("glassy_nav_switch")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun LivePhoneThemePreview(appearance: AppAppearanceState) {
    val cardRadius = if (appearance.isMiui) 10.dp else 14.dp
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp,
        modifier = Modifier
            .width(172.dp)
            .height(276.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Status bar indicator pill + app title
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

                // Accent Hero Card Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(cardRadius))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f)
                                )
                            )
                        )
                )

                // Body Task List Preview Container
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(cardRadius),
                    border = if (appearance.isMiui) BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp)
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
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f))
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Navigation Dots / Glassy Pill Preview
            if (appearance.glassyNavBar) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                    shape = CircleShape,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)),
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
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .size(if (idx == 0) 7.dp else 6.dp)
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
    badgeLetter: String? = null,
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
    val shape = if (selected) CircleShape else RoundedCornerShape(14.dp)

    Surface(
        color = bgColor,
        shape = shape,
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (badgeLetter != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = mode.label,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = badgeLetter,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = contentColor
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = mode.label,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun SettingsIconBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(20.dp)
        )
    }
}
