package com.example.ui.screens

import android.Manifest
import android.app.StatusBarManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.BorderOuter
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.domain.backup.RelayDoSettingsBackup
import com.example.domain.backup.SettingsBackupCodec
import com.example.integrations.QuickAssignTileService
import com.example.integrations.calendar.CalendarPreferencesStore
import com.example.integrations.calendar.CalendarSyncEngine
import com.example.integrations.calendar.CalendarSyncWorker
import com.example.integrations.calendar.DeviceCalendarInfo
import com.example.notifications.RelayDoLiveSyncService
import com.example.notifications.WorkManagerReminderScheduler
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.RelayCardDivider
import com.example.ui.components.RelayChip
import com.example.ui.components.RelayGroupedRow
import com.example.ui.components.RelayIconBadge
import com.example.ui.components.RelayIconButton
import com.example.ui.components.RelayPopupMenu
import com.example.ui.components.RelayPredictiveBackContainer
import com.example.ui.components.RelaySearchHighlightBox
import com.example.ui.components.RelaySectionEyebrow
import com.example.ui.components.RelaySolidCard
import com.example.ui.components.RelaySwitch
import com.example.ui.components.RelayTonalButton
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.relaySuccessColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private val WORKMANAGER_INTERVAL_OPTIONS = listOf(4, 6, 8, 10, 12)
private const val MAX_BACKUP_BYTES = 512 * 1024

@Immutable
private data class SettingsSearchEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val section: String,
    val keywords: String,
    val icon: ImageVector,
    val onOpen: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    appearance: AppAppearanceState,
    onUpdateAppearance: ((AppAppearanceState) -> AppAppearanceState) -> Unit,
    calendarStore: CalendarPreferencesStore? = null,
    onCalendarMessage: (String) -> Unit = {},
    onOpenThemes: (String?, String?) -> Unit,
    onOpenAbout: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val adaptive = LocalAdaptiveLayout.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    val resolvedCalendarStore = remember(calendarStore, context) {
        calendarStore ?: CalendarPreferencesStore(context)
    }
    val calendarSettings by resolvedCalendarStore.settings.collectAsStateWithLifecycle()
    var availableCalendars by remember { mutableStateOf<List<DeviceCalendarInfo>>(emptyList()) }
    var showCalendarPicker by remember { mutableStateOf(false) }

    val refreshCalendarsAndSelectDefault: () -> Unit = {
        val cals = CalendarSyncEngine.listWritableCalendars(context)
        availableCalendars = cals
        val currentId = resolvedCalendarStore.settings.value.selectedCalendarId
        val chosen = cals.firstOrNull { it.id == currentId } ?: cals.firstOrNull()
        if (chosen != null) {
            resolvedCalendarStore.update {
                it.copy(
                    enabled = true,
                    selectedCalendarId = chosen.id,
                    selectedCalendarName = chosen.displayName
                )
            }
            CalendarSyncWorker.schedule(context, true)
            onCalendarMessage("Syncing tasks with \"${chosen.displayName}\"")
        } else {
            resolvedCalendarStore.update { it.copy(enabled = false) }
            onCalendarMessage("No writable Google Calendar found on this device.")
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val readOk = grants[Manifest.permission.READ_CALENDAR] == true
        val writeOk = grants[Manifest.permission.WRITE_CALENDAR] == true
        if (readOk && writeOk) {
            refreshCalendarsAndSelectDefault()
        } else {
            resolvedCalendarStore.update { it.copy(enabled = false) }
            onCalendarMessage("Calendar permission denied — sync stays off.")
        }
    }

    LaunchedEffect(calendarSettings.enabled) {
        if (calendarSettings.enabled && CalendarSyncEngine.hasCalendarPermission(context)) {
            availableCalendars = CalendarSyncEngine.listWritableCalendars(context)
        }
    }

    val toggleCalendarSync: (Boolean) -> Unit = { enable ->
        if (!enable) {
            resolvedCalendarStore.update { it.copy(enabled = false) }
            CalendarSyncWorker.schedule(context, false)
            onCalendarMessage("Google Calendar sync paused.")
        } else if (CalendarSyncEngine.hasCalendarPermission(context)) {
            refreshCalendarsAndSelectDefault()
        } else {
            calendarPermissionLauncher.launch(
                arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
            )
        }
    }

    val pinQuickSettingsTile: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && QuickAssignTileService.canRequestPinTile()) {
            QuickAssignTileService.requestAddTile(context) { result ->
                when (result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                        onCalendarMessage("Added \"Relay Task\" to Quick Settings!")
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                        onCalendarMessage("\"Relay Task\" tile is already in Quick Settings.")
                    else ->
                        onCalendarMessage("Edit your Quick Settings shade to drag in \"Relay Task\".")
                }
            }
        } else {
            onCalendarMessage("Pull down Quick Settings, tap Edit, and drag \"Relay Task\" into your tiles.")
        }
    }

    val exportSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val payload = SettingsBackupCodec.encode(
                appearance = appearance,
                calendar = resolvedCalendarStore.settings.value
            )
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(payload.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Could not open destination file for writing.")
                }
            }
            if (result.isSuccess) {
                onCalendarMessage("Settings exported as JSON.")
            } else {
                onCalendarMessage("Export failed: ${result.exceptionOrNull()?.localizedMessage ?: "unknown error"}")
            }
        }
    }

    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArrayOutputStream()
                        val chunk = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val read = input.read(chunk)
                            if (read == -1) break
                            total += read
                            require(total <= MAX_BACKUP_BYTES) { "Backup file is too large (max 512 KB)." }
                            buffer.write(chunk, 0, read)
                        }
                        buffer.toString(Charsets.UTF_8.name())
                    } ?: error("Could not open selected backup file.")
                }
            }
            val rawJson = readResult.getOrElse { err ->
                onCalendarMessage("Import failed: ${err.localizedMessage ?: "unreadable file"}")
                return@launch
            }
            val decoded = SettingsBackupCodec.decode(
                rawJson = rawJson,
                fallbackAppearance = appearance,
                fallbackCalendar = resolvedCalendarStore.settings.value
            ).getOrElse { err ->
                onCalendarMessage("Invalid backup: ${err.localizedMessage ?: "malformed JSON"}")
                return@launch
            }
            onUpdateAppearance { decoded.appearance }
            resolvedCalendarStore.update { decoded.calendar }
            if (decoded.appearance.liveBackgroundSyncEnabled) {
                RelayDoLiveSyncService.start(context)
            } else {
                RelayDoLiveSyncService.stop(context)
            }
            WorkManagerReminderScheduler.sync(
                context = context,
                enabled = decoded.appearance.workManagerReminderEnabled,
                intervalHours = decoded.appearance.workManagerIntervalHours
            )
            onCalendarMessage("Settings imported successfully.")
        }
    }

    var isSearching by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var highlightedOption by remember { mutableStateOf<String?>(null) }

    val themesRowReq = remember { BringIntoViewRequester() }
    val liveSyncReq = remember { BringIntoViewRequester() }
    val batteryReq = remember { BringIntoViewRequester() }
    val workManagerReq = remember { BringIntoViewRequester() }
    val calendarSyncReq = remember { BringIntoViewRequester() }
    val calendarConflictsReq = remember { BringIntoViewRequester() }
    val qsTileReq = remember { BringIntoViewRequester() }
    val shareRelayReq = remember { BringIntoViewRequester() }
    val backupExportReq = remember { BringIntoViewRequester() }
    val backupImportReq = remember { BringIntoViewRequester() }
    val aboutReq = remember { BringIntoViewRequester() }

    LaunchedEffect(highlightedOption, isSearching) {
        val target = highlightedOption ?: return@LaunchedEffect
        if (isSearching) return@LaunchedEffect
        // Let the Settings body fade back in before scrolling the exact option row into view
        delay(140L)
        when (target) {
            "themes" -> themesRowReq.bringIntoView()
            "live_sync" -> liveSyncReq.bringIntoView()
            "battery" -> batteryReq.bringIntoView()
            "workmanager" -> workManagerReq.bringIntoView()
            "calendar_sync" -> calendarSyncReq.bringIntoView()
            "calendar_conflicts" -> calendarConflictsReq.bringIntoView()
            "qs_tile" -> qsTileReq.bringIntoView()
            "share_relay" -> shareRelayReq.bringIntoView()
            "backup_export" -> backupExportReq.bringIntoView()
            "backup_import" -> backupImportReq.bringIntoView()
            "about" -> aboutReq.bringIntoView()
        }
        delay(1650L)
        if (highlightedOption == target) {
            highlightedOption = null
        }
    }

    val closeSearch: () -> Unit = {
        isSearching = false
        searchQuery = ""
        selectedCategory = "All"
        focusManager.clearFocus()
        keyboard?.hide()
    }

    LaunchedEffect(isSearching) {
        if (isSearching) {
            // Let the right-anchored pill finish expanding before raising the IME so frames stay silky
            delay(130L)
            runCatching { searchFocusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    val searchExpand by animateFloatAsState(
        targetValue = if (isSearching) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = 440f
        ),
        label = "settingsSearchExpand"
    )

    var isIgnoringBatteryOpt by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                (context.getSystemService(PowerManager::class.java))
                    ?.isIgnoringBatteryOptimizations(context.packageName) == true
            } else true
        )
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                isIgnoringBatteryOpt = (context.getSystemService(PowerManager::class.java))
                    ?.isIgnoringBatteryOptimizations(context.packageName) == true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openBatterySettings: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }.onFailure {
                runCatching {
                    val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(fallback)
                }
            }
        }
    }

    val toggleLiveSync: (Boolean) -> Unit = { enabled ->
        onUpdateAppearance { it.copy(liveBackgroundSyncEnabled = enabled) }
        if (enabled) RelayDoLiveSyncService.start(context) else RelayDoLiveSyncService.stop(context)
    }

    val toggleWorkManager: (Boolean) -> Unit = { enabled ->
        onUpdateAppearance { it.copy(workManagerReminderEnabled = enabled) }
        WorkManagerReminderScheduler.sync(
            context = context,
            enabled = enabled,
            intervalHours = appearance.workManagerIntervalHours
        )
    }

    // Comprehensive searchable catalog across Settings, Themes & Appearance, Backup, and About
    val searchCatalog = remember(appearance, calendarSettings, isIgnoringBatteryOpt) {
        listOf(
            SettingsSearchEntry(
                id = "themes",
                title = "Themes & Appearance",
                subtitle = "${appearance.themeMode.label} • ${appearance.colorPreset.label}",
                section = "Appearance",
                keywords = "theme color dark light auto preset palette wallpaper dynamic monet material",
                icon = Icons.Outlined.Palette,
                onOpen = { closeSearch(); onOpenThemes(null, null) }
            ),
            SettingsSearchEntry(
                id = "oled_black",
                title = "Pure Black (AMOLED)",
                subtitle = "Deep black background in dark mode",
                section = "Themes",
                keywords = "amoled oled pure black battery dark mode",
                icon = Icons.Outlined.DarkMode,
                onOpen = { closeSearch(); onOpenThemes(null, "oled_black") }
            ),
            SettingsSearchEntry(
                id = "liquid_glass",
                title = "Liquid Glass Effect",
                subtitle = if (appearance.liquidGlassEnabled) "Enabled • Lens refraction & specular rim" else "Disabled • Solid frosted finish",
                section = "Themes",
                keywords = "liquid glass blur refraction translucent frosted intensity depth",
                icon = Icons.Outlined.WaterDrop,
                onOpen = { closeSearch(); onOpenThemes("liquid", "liquid_glass") }
            ),
            SettingsSearchEntry(
                id = "font_scale",
                title = "Text Size & Interface Scale",
                subtitle = "Scale ${(appearance.interfaceScale * 100).toInt()}% • Text ${(appearance.textScale * 100).toInt()}%",
                section = "Themes",
                keywords = "font size text scale zoom interface dpi compact larger smaller",
                icon = Icons.Outlined.FormatSize,
                onOpen = { closeSearch(); onOpenThemes("size", "font_scale") }
            ),
            SettingsSearchEntry(
                id = "system_fonts",
                title = "Use System Fonts",
                subtitle = if (appearance.useSystemFonts) "Using device font" else "Using RelayDo typography",
                section = "Themes",
                keywords = "font typeface system roboto mi sans custom typography",
                icon = Icons.Outlined.TextFields,
                onOpen = { closeSearch(); onOpenThemes("size", "system_fonts") }
            ),
            SettingsSearchEntry(
                id = "floating_nav",
                title = "Floating Glassy Nav Pill",
                subtitle = if (appearance.glassyNavBar) "Floating capsule enabled" else "Solid docked bar",
                section = "Themes",
                keywords = "navigation bar bottom pill capsule solid bar dock scrub",
                icon = Icons.Outlined.BlurOn,
                onOpen = { closeSearch(); onOpenThemes("liquid", "floating_nav") }
            ),
            SettingsSearchEntry(
                id = "swipe_tabs",
                title = "Swipe to Switch Tabs",
                subtitle = if (appearance.swipeTabsEnabled) "Enabled" else "Disabled",
                section = "Themes",
                keywords = "swipe horizontal pager tabs gesture slide",
                icon = Icons.Outlined.Swipe,
                onOpen = { closeSearch(); onOpenThemes("navigation", "swipe_tabs") }
            ),
            SettingsSearchEntry(
                id = "topbar_history",
                title = "History Button in Top Bar",
                subtitle = if (appearance.showTopBarHistoryButton) "Shown" else "Hidden",
                section = "Themes",
                keywords = "history icon toolbar top bar hide remove button",
                icon = Icons.Outlined.History,
                onOpen = { closeSearch(); onOpenThemes("navigation", "topbar_history") }
            ),
            SettingsSearchEntry(
                id = "card_style",
                title = "Card Borders & Corners",
                subtitle = "Style ${appearance.cardCornerStyle.label}",
                section = "Themes",
                keywords = "cards borders corners rounded squircle accent bar importance",
                icon = Icons.Outlined.BorderOuter,
                onOpen = { closeSearch(); onOpenThemes("style", "card_style") }
            ),
            SettingsSearchEntry(
                id = "illustrations",
                title = "Empty State Illustrations",
                subtitle = if (appearance.useImagesEnabled) "Animated illustrations on" else "Minimal text mode",
                section = "Themes",
                keywords = "illustration images animation empty state art vector",
                icon = Icons.Outlined.Image,
                onOpen = { closeSearch(); onOpenThemes("style", "illustrations") }
            ),
            SettingsSearchEntry(
                id = "live_sync",
                title = "Always-On Instant Sync",
                subtitle = if (appearance.liveBackgroundSyncEnabled) "Enabled • Real-time alerts active" else "Paused",
                section = "Notifications",
                keywords = "live sync notifications alerts instant background push lockscreen",
                icon = Icons.Outlined.NotificationsActive,
                onOpen = { closeSearch(); highlightedOption = "live_sync" }
            ),
            SettingsSearchEntry(
                id = "battery",
                title = "Unrestricted Background Battery",
                subtitle = if (isIgnoringBatteryOpt) "Allowed" else "Tap to exempt RelayDo",
                section = "Notifications",
                keywords = "battery optimization restriction doze background kill oem",
                icon = Icons.Outlined.BatteryChargingFull,
                onOpen = { closeSearch(); highlightedOption = "battery" }
            ),
            SettingsSearchEntry(
                id = "workmanager",
                title = "Incomplete Task Check-In",
                subtitle = if (appearance.workManagerReminderEnabled) "Every ${appearance.workManagerIntervalHours}h" else "Off",
                section = "Notifications",
                keywords = "workmanager reminder periodic check interval incomplete overdue",
                icon = Icons.Outlined.Schedule,
                onOpen = { closeSearch(); highlightedOption = "workmanager" }
            ),
            SettingsSearchEntry(
                id = "calendar_sync",
                title = "Google Calendar Sync",
                subtitle = if (calendarSettings.enabled) "Connected • ${calendarSettings.selectedCalendarName.ifBlank { "Active" }}" else "Off • 30 min pre-due reminders",
                section = "Integrations",
                keywords = "google calendar sync two way events reminder 30 min before conflict reschedule",
                icon = Icons.Outlined.CalendarMonth,
                onOpen = { closeSearch(); highlightedOption = "calendar_sync" }
            ),
            SettingsSearchEntry(
                id = "calendar_conflicts",
                title = "Scheduling Conflict Warnings",
                subtitle = if (calendarSettings.conflictCheckEnabled) "On • Flags overlapping meetings" else "Off",
                section = "Integrations",
                keywords = "conflict busy free slot schedule warning meeting assign",
                icon = Icons.Outlined.EventBusy,
                onOpen = {
                    closeSearch()
                    highlightedOption = if (calendarSettings.enabled) "calendar_conflicts" else "calendar_sync"
                }
            ),
            SettingsSearchEntry(
                id = "qs_tile",
                title = "Quick Settings Tile",
                subtitle = "One-tap \"Relay Task\" tile in notification shade",
                section = "Integrations",
                keywords = "quick settings tile shade shortcut assign notification bar",
                icon = Icons.Outlined.Widgets,
                onOpen = { closeSearch(); highlightedOption = "qs_tile" }
            ),
            SettingsSearchEntry(
                id = "share_relay",
                title = "Share-Sheet \"Relay This\"",
                subtitle = "Share text, URLs, chats & screenshots from any app",
                section = "Integrations",
                keywords = "share sheet relay this whatsapp telegram screenshot ocr url",
                icon = Icons.Outlined.Share,
                onOpen = { closeSearch(); highlightedOption = "share_relay" }
            ),
            SettingsSearchEntry(
                id = "backup_export",
                title = "Export Settings (JSON)",
                subtitle = "Save theme, layout & sync preferences to a JSON file",
                section = "Backup",
                keywords = "export backup json save settings file share config",
                icon = Icons.Outlined.FileUpload,
                onOpen = { closeSearch(); highlightedOption = "backup_export" }
            ),
            SettingsSearchEntry(
                id = "backup_import",
                title = "Import Settings (JSON)",
                subtitle = "Restore saved preferences from a JSON backup",
                section = "Backup",
                keywords = "import restore load backup json settings file config",
                icon = Icons.Outlined.FileDownload,
                onOpen = { closeSearch(); highlightedOption = "backup_import" }
            ),
            SettingsSearchEntry(
                id = "about",
                title = "About RelayDo",
                subtitle = "v${BuildConfig.VERSION_NAME} • Privacy Policy, Terms & Developer",
                section = "About",
                keywords = "about version developer privacy policy terms license support telegram github email shubham",
                icon = Icons.Outlined.Info,
                onOpen = { closeSearch(); highlightedOption = "about" }
            )
        )
    }

    val searchCategories = remember { listOf("All", "Themes", "Notifications", "Integrations", "Backup", "About") }

    val filteredResults by remember(searchQuery, selectedCategory, searchCatalog) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            val byCategory = if (selectedCategory == "All") {
                searchCatalog
            } else {
                searchCatalog.filter {
                    it.section.equals(selectedCategory, ignoreCase = true) ||
                        (selectedCategory == "Themes" && it.section == "Appearance")
                }
            }
            if (q.isEmpty()) {
                if (selectedCategory == "All") emptyList() else byCategory
            } else {
                val terms = q.split(' ').filter { it.isNotBlank() }
                byCategory.filter { entry ->
                    val haystack = "${entry.title} ${entry.subtitle} ${entry.section} ${entry.keywords}".lowercase()
                    terms.all { haystack.contains(it) }
                }
            }
        }
    }

    BackHandler(enabled = isSearching) {
        closeSearch()
    }

    RelayPredictiveBackContainer(enabled = !isSearching, onBack = onBack) {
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
                            onClick = { if (isSearching) closeSearch() else onBack() },
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = if (isSearching) "Close search" else "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    title = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            // Title smoothly glides left & fades as the search pill blooms open
                            if (searchExpand < 0.99f) {
                                Text(
                                    text = "Settings",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier.graphicsLayer {
                                        val p = searchExpand.coerceIn(0f, 1f)
                                        alpha = (1f - p * 1.55f).coerceIn(0f, 1f)
                                        translationX = -p * 26.dp.toPx()
                                    }
                                )
                            }

                            // GPU-composited right-anchored expanding pill blooming from the search icon
                            if (isSearching || searchExpand > 0.01f) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CircleShape,
                                    border = BorderStroke(
                                        0.75.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f * searchExpand.coerceIn(0f, 1f))
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            val p = searchExpand.coerceIn(0f, 1f)
                                            transformOrigin = TransformOrigin(1f, 0.5f)
                                            scaleX = 0.22f + 0.78f * p
                                            scaleY = 0.88f + 0.12f * p
                                            alpha = (p * 1.35f).coerceIn(0f, 1f)
                                            translationX = (1f - p) * 18.dp.toPx()
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp)
                                            .graphicsLayer {
                                                // Counter-fade contents slightly so text never looks squished during bloom
                                                alpha = ((searchExpand - 0.35f) / 0.65f).coerceIn(0f, 1f)
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    text = "Search settings…",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                            BasicTextField(
                                                value = searchQuery,
                                                onValueChange = { searchQuery = it },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                                    color = MaterialTheme.colorScheme.onSurface
                                                ),
                                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                                keyboardActions = KeyboardActions(
                                                    onSearch = {
                                                        focusManager.clearFocus()
                                                        keyboard?.hide()
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .focusRequester(searchFocusRequester)
                                                    .testTag("settings_search_input")
                                            )
                                        }
                                        AnimatedVisibility(
                                            visible = searchQuery.isNotEmpty(),
                                            enter = fadeIn(tween(120)),
                                            exit = fadeOut(tween(100))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear search",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .clickable { searchQuery = "" }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        if (searchExpand < 0.92f) {
                            RelayIconButton(
                                onClick = { isSearching = true },
                                modifier = Modifier
                                    .graphicsLayer {
                                        val p = searchExpand.coerceIn(0f, 1f)
                                        alpha = (1f - p * 1.75f).coerceIn(0f, 1f)
                                        val s = 1f - 0.35f * p
                                        scaleX = s
                                        scaleY = s
                                        rotationZ = p * 75f
                                    }
                                    .testTag("settings_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Search settings",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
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
                AnimatedContent(
                    targetState = isSearching,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "settingsBodySearchSwitch"
                ) { searching ->
                    if (searching) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 640.dp)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = adaptive.horizontalPadding, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Telegram-style scrollable category filter strip right below search bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        val p = searchExpand.coerceIn(0f, 1f)
                                        translationY = -(1f - p) * 14.dp.toPx()
                                        alpha = (p * 1.25f).coerceIn(0f, 1f)
                                    }
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                searchCategories.forEach { cat ->
                                    RelayChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        label = cat
                                    )
                                }
                            }

                            if (searchQuery.isBlank() && selectedCategory == "All") {
                                RelaySectionEyebrow("All Options")
                                RelaySolidCard {
                                    searchCatalog.take(8).forEachIndexed { idx, item ->
                                        if (idx > 0) RelayCardDivider()
                                        RelayGroupedRow(
                                            icon = item.icon,
                                            title = item.title,
                                            subtitle = "${item.section} • ${item.subtitle}",
                                            iconTint = MaterialTheme.colorScheme.primary,
                                            onClick = item.onOpen
                                        )
                                    }
                                }
                            } else if (filteredResults.isEmpty()) {
                                RelaySolidCard {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Text(
                                            text = "No settings found for \"$searchQuery\"",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Try searching \"glass\", \"font\", \"oled\", \"sync\", or \"privacy\".",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        RelayTonalButton(onClick = {
                                            searchQuery = ""
                                            selectedCategory = "All"
                                        }) {
                                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                                            Spacer(Modifier.size(6.dp))
                                            Text("Clear Search")
                                        }
                                    }
                                }
                            } else {
                                RelaySectionEyebrow("${filteredResults.size} Result${if (filteredResults.size == 1) "" else "s"}")
                                RelaySolidCard {
                                    filteredResults.forEachIndexed { idx, item ->
                                        if (idx > 0) RelayCardDivider()
                                        RelayGroupedRow(
                                            icon = item.icon,
                                            title = item.title,
                                            subtitle = "${item.section} • ${item.subtitle}",
                                            iconTint = MaterialTheme.colorScheme.primary,
                                            onClick = item.onOpen,
                                            modifier = Modifier.testTag("settings_search_result_${item.id}")
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 640.dp)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = adaptive.horizontalPadding, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // 1. Dedicated Themes & Appearance Entry Card
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                RelaySectionEyebrow("Appearance")
                                RelaySolidCard(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                ) {
                                    RelaySearchHighlightBox(
                                        highlighted = highlightedOption == "themes",
                                        modifier = Modifier.bringIntoViewRequester(themesRowReq)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenThemes(null, null) }
                                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                                .testTag("open_themes_button"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            RelayIconBadge(
                                                icon = Icons.Outlined.Palette,
                                                tint = MaterialTheme.colorScheme.primary,
                                                size = 42.dp,
                                                iconSize = 22.dp,
                                                circle = true
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = "Themes & Appearance",
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${appearance.themeMode.label} • ${appearance.colorPreset.label}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                                    listOf(
                                                        MaterialTheme.colorScheme.primary,
                                                        MaterialTheme.colorScheme.secondary,
                                                        MaterialTheme.colorScheme.tertiary
                                                    ).forEach { dotColor ->
                                                        Box(
                                                            modifier = Modifier
                                                                .size(14.dp)
                                                                .clip(CircleShape)
                                                                .background(dotColor)
                                                                .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                                        )
                                                    }
                                                }
                                                Icon(
                                                    imageVector = Icons.Rounded.ChevronRight,
                                                    contentDescription = "Open Themes",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Live Notifications & Sync Reliability
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                RelaySectionEyebrow("Live Notifications & Reminders")
                                RelaySolidCard(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant
                                ) {
                                    RelaySearchHighlightBox(
                                        highlighted = highlightedOption == "live_sync",
                                        modifier = Modifier.bringIntoViewRequester(liveSyncReq)
                                    ) {
                                        RelayGroupedRow(
                                            icon = Icons.Outlined.NotificationsActive,
                                            title = "Always-On Instant Sync",
                                            subtitle = "Keeps a live connection in the background so task alerts arrive immediately even when locked.",
                                            iconTint = relaySuccessColor(),
                                            onClick = { toggleLiveSync(!appearance.liveBackgroundSyncEnabled) },
                                            trailing = {
                                                RelaySwitch(
                                                    checked = appearance.liveBackgroundSyncEnabled,
                                                    onCheckedChange = toggleLiveSync,
                                                    modifier = Modifier.testTag("live_bg_sync_switch")
                                                )
                                            }
                                        )
                                    }

                                    RelayCardDivider()

                                    RelaySearchHighlightBox(
                                        highlighted = highlightedOption == "battery",
                                        modifier = Modifier.bringIntoViewRequester(batteryReq)
                                    ) {
                                        RelayGroupedRow(
                                            icon = Icons.Outlined.BatteryChargingFull,
                                            title = "Unrestricted Background Battery",
                                            subtitle = if (isIgnoringBatteryOpt) {
                                                "Allowed — Android won't throttle background reminders or overdue alarms"
                                            } else {
                                                "Recommended — tap to exempt RelayDo from OEM battery restrictions"
                                            },
                                            iconTint = if (isIgnoringBatteryOpt) relaySuccessColor() else MaterialTheme.colorScheme.error,
                                            onClick = openBatterySettings,
                                            modifier = Modifier.testTag("battery_optimization_row")
                                        )
                                    }

                                    RelayCardDivider()

                                    RelaySearchHighlightBox(
                                        highlighted = highlightedOption == "workmanager",
                                        modifier = Modifier.bringIntoViewRequester(workManagerReq)
                                    ) {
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
                                    }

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

                                    RelayCardDivider()

                                    // Local Pre-Due Reminder (no Google Calendar required)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Pre-Due Reminder",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (appearance.preDueReminderMinutes > 0) {
                                                "Alerts you ${appearance.preDueReminderMinutes} min before task deadlines (no Calendar required)."
                                            } else {
                                                "Off — get an optional local nudge before a task becomes due."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(0 to "Off", 15 to "15m before", 30 to "30m before", 60 to "1h before").forEach { (mins, label) ->
                                                RelayChip(
                                                    selected = appearance.preDueReminderMinutes == mins,
                                                    onClick = { onUpdateAppearance { it.copy(preDueReminderMinutes = mins) } },
                                                    label = label
                                                )
                                            }
                                        }
                                    }

                                    RelayCardDivider()

                                    // Quiet Hours / DND
                                    RelayGroupedRow(
                                        icon = Icons.Outlined.DarkMode,
                                        title = "Quiet Hours (Do Not Disturb)",
                                        subtitle = if (appearance.quietHoursEnabled) {
                                            "Silences non-urgent alerts from %02d:00 to %02d:00.".format(
                                                appearance.quietHoursStartHour,
                                                appearance.quietHoursEndHour
                                            )
                                        } else {
                                            "Off — urgent and normal alerts ring at any hour."
                                        },
                                        iconTint = MaterialTheme.colorScheme.secondary,
                                        onClick = { onUpdateAppearance { it.copy(quietHoursEnabled = !it.quietHoursEnabled) } },
                                        trailing = {
                                            RelaySwitch(
                                                checked = appearance.quietHoursEnabled,
                                                onCheckedChange = { enabled ->
                                                    onUpdateAppearance { it.copy(quietHoursEnabled = enabled) }
                                                },
                                                modifier = Modifier.testTag("quiet_hours_switch")
                                            )
                                        }
                                    )

                                    AnimatedVisibility(
                                        visible = appearance.quietHoursEnabled,
                                        enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 360f)) + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        FlowRow(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(
                                                Triple(22, 7, "10 PM – 7 AM"),
                                                Triple(23, 7, "11 PM – 7 AM"),
                                                Triple(0, 8, "12 AM – 8 AM")
                                            ).forEach { (startH, endH, label) ->
                                                RelayChip(
                                                    selected = appearance.quietHoursStartHour == startH && appearance.quietHoursEndHour == endH,
                                                    onClick = {
                                                        onUpdateAppearance {
                                                            it.copy(
                                                                quietHoursStartHour = startH,
                                                                quietHoursEndHour = endH
                                                            )
                                                        }
                                                    },
                                                    label = label
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. App Connections & Integrations
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                RelaySectionEyebrow("Integrations")
                                RelaySolidCard(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant
                                ) {
                                    RelaySearchHighlightBox(
                                        highlighted = highlightedOption == "calendar_sync",
                                        modifier = Modifier.bringIntoViewRequester(calendarSyncReq)
                                    ) {
                                        RelayGroupedRow(
                                            icon = Icons.Outlined.CalendarMonth,
                                            title = "Google Calendar Two-Way Sync",
                                            subtitle = if (calendarSettings.enabled) {
                                                "Synced to ${calendarSettings.selectedCalendarName.ifBlank { "Primary Calendar" }} • Blocks 30 min before due time & alerts at start"
                                            } else {
                                                "Blocks 30 min before due time & alerts at start (on-device Google Calendar)"
                                            },
                                            iconTint = MaterialTheme.colorScheme.primary,
                                            onClick = { toggleCalendarSync(!calendarSettings.enabled) },
                                            trailing = {
                                                RelaySwitch(
                                                    checked = calendarSettings.enabled,
                                                    onCheckedChange = toggleCalendarSync,
                                                    modifier = Modifier.testTag("calendar_sync_switch")
                                                )
                                            }
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = calendarSettings.enabled,
                                        enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 360f)) + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            RelayCardDivider()
                                            Box {
                                                RelayGroupedRow(
                                                    icon = Icons.Outlined.CalendarMonth,
                                                    title = "Target Calendar",
                                                    subtitle = calendarSettings.selectedCalendarName.ifBlank { "Tap to pick a calendar" },
                                                    iconTint = MaterialTheme.colorScheme.secondary,
                                                    onClick = {
                                                        if (CalendarSyncEngine.hasReadPermission(context)) {
                                                            availableCalendars = CalendarSyncEngine.listWritableCalendars(context)
                                                            showCalendarPicker = true
                                                        } else {
                                                            toggleCalendarSync(true)
                                                        }
                                                    },
                                                    trailing = {
                                                        Icon(
                                                            Icons.Rounded.ChevronRight,
                                                            contentDescription = "Choose calendar",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                )
                                                RelayPopupMenu(
                                                    expanded = showCalendarPicker,
                                                    items = availableCalendars,
                                                    selectedItem = availableCalendars.firstOrNull { it.id == calendarSettings.selectedCalendarId },
                                                    labelOf = { cal ->
                                                        if (cal.accountName.isNotBlank()) "${cal.displayName} (${cal.accountName})"
                                                        else cal.displayName
                                                    },
                                                    onSelect = { cal ->
                                                        resolvedCalendarStore.update {
                                                            it.copy(
                                                                selectedCalendarId = cal.id,
                                                                selectedCalendarName = cal.displayName
                                                            )
                                                        }
                                                        onCalendarMessage("Switched calendar to \"${cal.displayName}\"")
                                                    },
                                                    onDismissRequest = { showCalendarPicker = false }
                                                )
                                            }
                                            RelayCardDivider()
                                            RelaySearchHighlightBox(
                                                highlighted = highlightedOption == "calendar_conflicts",
                                                modifier = Modifier.bringIntoViewRequester(calendarConflictsReq)
                                            ) {
                                                RelayGroupedRow(
                                                    icon = Icons.Outlined.EventBusy,
                                                    title = "Flag Scheduling Conflicts",
                                                    subtitle = "Warn on overlapping meetings and suggest next free slot when assigning",
                                                    iconTint = MaterialTheme.colorScheme.tertiary,
                                                    onClick = {
                                                        resolvedCalendarStore.update { it.copy(conflictCheckEnabled = !it.conflictCheckEnabled) }
                                                    },
                                                    trailing = {
                                                        RelaySwitch(
                                                            checked = calendarSettings.conflictCheckEnabled,
                                                            onCheckedChange = { enabled ->
                                                                resolvedCalendarStore.update { it.copy(conflictCheckEnabled = enabled) }
                                                            }
                                                        )
                                                    }
                                                )
                                            }
                                            RelayCardDivider()
                                            RelayGroupedRow(
                                                icon = Icons.Outlined.Schedule,
                                                title = "Keep Completed with ✓ Prefix",
                                                subtitle = if (calendarSettings.keepCompletedWithCheckmark) {
                                                    "Finished tasks stay on your calendar with reminder removed"
                                                } else {
                                                    "Finished tasks are deleted from your calendar"
                                                },
                                                iconTint = relaySuccessColor(),
                                                onClick = {
                                                    resolvedCalendarStore.update {
                                                        it.copy(keepCompletedWithCheckmark = !it.keepCompletedWithCheckmark)
                                                    }
                                                },
                                                trailing = {
                                                    RelaySwitch(
                                                        checked = calendarSettings.keepCompletedWithCheckmark,
                                                        onCheckedChange = { keep ->
                                                            resolvedCalendarStore.update { it.copy(keepCompletedWithCheckmark = keep) }
                                                        }
                                                    )
                                                }
                                            )
                                            RelayCardDivider()
                                            RelayGroupedRow(
                                                icon = Icons.Outlined.NotificationsActive,
                                                title = "Also Sync Sent Tasks",
                                                subtitle = "Add tasks you assigned to others onto your calendar too",
                                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                onClick = {
                                                    resolvedCalendarStore.update { it.copy(syncSentTasksToo = !it.syncSentTasksToo) }
                                                },
                                                trailing = {
                                                    RelaySwitch(
                                                        checked = calendarSettings.syncSentTasksToo,
                                                        onCheckedChange = { include ->
                                                            resolvedCalendarStore.update { it.copy(syncSentTasksToo = include) }
                                                        }
                                                    )
                                                }
                                            )
                                        }
                                    }

                                    RelayCardDivider()

                                    RelaySearchHighlightBox(
                                        highlighted = highlightedOption == "qs_tile",
                                        modifier = Modifier.bringIntoViewRequester(qsTileReq)
                                    ) {
                                        RelayGroupedRow(
                                            icon = Icons.Outlined.Widgets,
                                            title = "Add Quick Settings Tile",
                                            subtitle = "Pin \"Relay Task\" to your notification shade for 1-tap task assignment",
                                            iconTint = MaterialTheme.colorScheme.secondary,
                                            onClick = pinQuickSettingsTile,
                                            modifier = Modifier.testTag("add_qs_tile_row")
                                        )
                                    }

                                    RelayCardDivider()

                                    RelaySearchHighlightBox(
                                        highlighted = highlightedOption == "share_relay",
                                        modifier = Modifier.bringIntoViewRequester(shareRelayReq)
                                    ) {
                                        RelayGroupedRow(
                                            icon = Icons.Outlined.Share,
                                            title = "Share-Sheet \"Relay This\"",
                                            subtitle = "Share text, URLs, WhatsApp/Telegram messages, or screenshots to RelayDo from any app",
                                            iconTint = MaterialTheme.colorScheme.tertiary,
                                            onClick = {
                                                onCalendarMessage("Ready! In any app tap Share → \"Relay This\" (with offline screenshot OCR).")
                                            }
                                        )
                                    }
                                }
                            }

                            // 4. Backup & Data (Settings JSON import / export)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                RelaySectionEyebrow("Backup & Data")
                                RelaySolidCard(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant
                                ) {
                                    RelaySearchHighlightBox(
                                        highlighted = highlightedOption == "backup_export",
                                        modifier = Modifier.bringIntoViewRequester(backupExportReq)
                                    ) {
                                        RelayGroupedRow(
                                            icon = Icons.Outlined.FileUpload,
                                            title = "Export Settings (JSON)",
                                            subtitle = "Save theme, layout & reminder preferences to a portable JSON file",
                                            iconTint = MaterialTheme.colorScheme.primary,
                                            onClick = {
                                                exportSettingsLauncher.launch(RelayDoSettingsBackup.DEFAULT_FILE_NAME)
                                            },
                                            modifier = Modifier.testTag("export_settings_row")
                                        )
                                    }

                                    RelayCardDivider()

                                    RelaySearchHighlightBox(
                                        highlighted = highlightedOption == "backup_import",
                                        modifier = Modifier.bringIntoViewRequester(backupImportReq)
                                    ) {
                                        RelayGroupedRow(
                                            icon = Icons.Outlined.FileDownload,
                                            title = "Import Settings (JSON)",
                                            subtitle = "Restore preferences from a RelayDo JSON backup (keeps device calendar selection)",
                                            iconTint = MaterialTheme.colorScheme.secondary,
                                            onClick = {
                                                importSettingsLauncher.launch(arrayOf("application/json", "text/plain"))
                                            },
                                            modifier = Modifier.testTag("import_settings_row")
                                        )
                                    }
                                }
                            }

                            // 5. About & Legal
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                RelaySectionEyebrow("About")
                                RelaySolidCard(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant
                                ) {
                                    RelaySearchHighlightBox(
                                        highlighted = highlightedOption == "about",
                                        modifier = Modifier.bringIntoViewRequester(aboutReq)
                                    ) {
                                        RelayGroupedRow(
                                            icon = Icons.Outlined.Info,
                                            title = "About RelayDo",
                                            subtitle = "v${BuildConfig.VERSION_NAME} • Privacy Policy, Terms & Developer",
                                            iconTint = MaterialTheme.colorScheme.secondary,
                                            onClick = onOpenAbout,
                                            trailing = {
                                                Icon(
                                                    imageVector = Icons.Rounded.ChevronRight,
                                                    contentDescription = "Open About",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            },
                                            modifier = Modifier.testTag("settings_about_row")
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
    }
}
