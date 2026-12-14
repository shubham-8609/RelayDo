# RelayDo — Comprehensive App & Architecture Guide

> **RelayDo** is an online collaborative task & to-do Android application built with **Kotlin**, **Jetpack Compose**, and **Firebase**. It lets users form **Duos** (2 members) or **Squads** (up to 12 members), invite teammates via clickable HTTPS share links (`https://relaydo.app/join/<CODE>`), delegate tasks with importance levels, categories, schedules, and custom persistent overdue nudges, and receive real-time lockscreen notifications with exact completion timestamps.

---

## 1. Core Features Overview

| Capability | Description |
| :--- | :--- |
| **Authentication** | Google Sign-In powered by **Jetpack Credential Manager** (`GetGoogleIdOption` / `GetSignInWithGoogleOption`) synced to Firebase Auth and `/users/{uid}`. |
| **Duos & Squads + Clickable Invite Links** | Create a **Duo** (2 members) or **Squad** (up to 12 members) with clean team setup (no redundant accent picker). Share clickable HTTPS invite links (`https://relaydo.app/join/<CODE>`) that auto-open RelayDo directly into the Join Team sheet (while retaining backward compatibility for `relaydo://join/<CODE>` and raw 6-character codes). Revoke active links, regenerate fresh codes, or delete a team (owner only) with confirmation prompts. |
| **Smart Task Delegation & Assigner-Delete Alerts** | Assign tasks to another member of an active team (solo teams without another teammate are blocked at both UI and Firestore rule layers). Configure **Title**, **Notes**, **Importance** (`Urgent`, `High`, `Medium`, `Low`), **Category** (`Productivity`, `Chores`, `Errands`, `Fitness`, `Study`, `Personal`), **Cadence** (`Once`, `Daily`, `Weekly`), **Due Date & Time**, **Immediate vs Quiet Delivery**, **Allow Refuse / Suggest New Time**, and **Custom Persistent Overdue Reminders** (1–1440 min intervals + custom nudge note). When an assigner deletes a task assigned to another active teammate, an atomic Firestore batch simultaneously deletes the task and notifies the assignee (`TASK_DELETED`). |
| **Left-Team Task Lifecycle** | If a user leaves a team (or a team is deleted), tasks from that team are automatically marked **Left Team**, excluded from overdue alarms and WorkManager reminders, have active actions (Complete, Respond, Nudge, Reassign) disabled, and can be safely deleted by the user (verified by Firestore Security Rules). |
| **Real-Time & Lockscreen Alerts** | **Always-On Live Sync** (`RelayDoLiveSyncService`, `foregroundServiceType="dataSync"`) keeps Firestore listeners active so assigned tasks, completions, refusals, nudges, and assigner deletions ring even when the phone is locked. Each notification displays an **importance-specific status bar icon** (`ic_notif_urgent`, `ic_notif_high`, `ic_notif_medium`, `ic_notif_low`). |
| **Persistent Overdue & WorkManager Check-Ins** | Custom repeating overdue alarms (`OverdueReminderScheduler` + `AlarmManager`) fire on the assigner's schedule until completed. An opt-in **Incomplete Task Check-In** (`PendingTaskReminderWorker` via `WorkManager`, configurable for 4h / 6h / 8h / 10h / 12h intervals in Settings) reminds users if tasks remain unfinished. |
| **Compact Home, Single-Time Cards & Live Toolbar Status** | Sleek compact Inbox summary card, clean task cards displaying a single relative due countdown (`"Overdue by 1m"`, `"Due in 2h 15m"`, `"Completed"`) while full exact timestamps live in the Task Detail sheet, right-aligned **Filter** button opening a combined Status + Category `ModalBottomSheet`, and a live top-toolbar status subtitle (e.g., `"2 active • 1 overdue"` or `"3 active • 2 assigned"`). |
| **Full History, Activity Log & Unavailable-Task Dialog** | Dedicated **History** screen tracking every task (assigned by whom, to whom, when assigned, refused or completed timestamps) and **Live Activity** tab with swipe-to-delete alerts and mark-all-read. Tapping an activity event for a deleted or unavailable task opens an informative confirmation dialog with a one-tap **Remove Alert** action instead of failing silently. |
| **Dual Design System Engine & Deep Visual Customization** | Switch the entire app in one click between **Material 3 Expressive** and **MIUI / HyperOS** engines. Customize **System / Light / Dark / AMOLED** modes, 3-stripe color presets (including Wallpaper Dynamic Color), all **9 Material Color Styles**, **Color Spec** (`Spec 2025` / `Spec 2021`), **Card Corner Shape** (`Sharp`, `Balanced`, `Rounded`), **Crisp Hairline Borders**, **Priority Accent Strip**, **Compact Task Cards**, **Use Illustrations**, **Haptic Touch Feedback**, **Interface Scale**, **Text Size**, **Touch-Slide Floating Nav Bar**, and real **Live Backdrop-Refracting AGSL Liquid Glass** with polynomial smooth-min (`smin`) droplet blending and adjustable **Glass Refraction Depth**. |
| **Responsive Adaptive Layouts, 3-Slide Landing & On-Demand Guide** | Automatically adapts across **Compact** (`< 600dp`), **Medium** (`600..839dp`), and **Expanded** (`>= 840dp`) window width classes via `LocalAdaptiveLayout` (Material 3 `TooltipBox` compact icon buttons on phones vs full labels on tablets, `NavigationRail` on wide screens, fluid `FlowRow` & `heightIn` sizing). Includes an interactive **3-slide theme-illustrated pre-login `HorizontalPager`** and an **on-demand 4-step animated floating walkthrough guide** accessible anytime from Profile or Settings. |

---

## 2. Software Architecture

RelayDo follows **Clean Architecture** combined with **MVVM (Model-View-ViewModel)** and **Unidirectional Data Flow (UDF)**. Every layer has a strict single responsibility so modifying UI, changing business rules, or swapping infrastructure does not ripple across the codebase.

```
┌─────────────────────────────────────────────────────────────────────────┐
│                        PRESENTATION LAYER (ui/)                         │
│  Screens & Sheets (Jetpack Compose)  ──▶  observes StateFlow<UiState>   │
│  • InboxScreen, SentScreen, GroupsScreen, ActivityScreen, HistoryScreen │
│  • AssignTaskScreen, SettingsScreen, AuthScreen                         │
│  • Design System (ui/theme/) & Adaptive Primitives (ui/components/)     │
│  • AnimatedContent Shimmer Skeletons + Live GraphicsLayer Liquid Glass  │
│                                  │                                      │
│                    user intents  ▼  immutable state + workspaceSummary  │
│                       RelayDoViewModel (ui/viewmodel/)                  │
│          Depends ONLY on Domain Interfaces & Domain Policies            │
└──────────────────────────────────┬──────────────────────────────────────┘
                                   │
┌──────────────────────────────────▼──────────────────────────────────────┐
│                          DOMAIN LAYER (domain/)                         │
│  • domain/policy/TaskAccessPolicy.kt  (pure stateless business rules)   │
│  • domain/repository/TaskBoardRepository.kt  (repository contract)      │
└──────────────────────────────────┬──────────────────────────────────────┘
                                   │ implemented by
┌──────────────────────────────────▼──────────────────────────────────────┐
│                           DATA LAYER (data/)                            │
│  • data/firebase/RelayDoRepository.kt (Firestore named DB + batches)    │
│  • data/firebase/AuthHelper.kt        (Credential Manager + Auth)       │
│  • data/model/Models.kt               (Immutable models & formatters)   │
└──────────────────────────────────┬──────────────────────────────────────┘
                                   │ wired together by
┌──────────────────────────────────▼──────────────────────────────────────┐
│                 MANUAL DI & BACKGROUND LAYER (di/, notifications/)      │
│  • di/AppContainer.kt (singleton graph & ViewModelProvider.Factory)     │
│  • notifications/RelayDoLiveSyncService.kt (always-on Foreground Sync)  │
│  • notifications/OverdueReminderScheduler.kt (AlarmManager + Broadcast) │
│  • notifications/PendingTaskReminderWorker.kt (WorkManager check-ins)   │
│  • notifications/RelayDoNotificationManager.kt (channels & icons)       │
└─────────────────────────────────────────────────────────────────────────┘
```

### Architectural Principles Enforced

1. **Unidirectional Data Flow (UDF) & Glitch-Free Eager Pre-Warming**:
   - Firestore snapshot listeners emit immutable lists through Kotlin `Flow`.
   - `RelayDoViewModel` eagerly starts all primary tab streams (`inboxTasksState`, `sentTasksState`, `groupsState`, `activityState`) using `SharingStarted.Eagerly` so switching tabs never triggers cold loading flashes or layout jumps.
   - A derived `workspaceSummary: StateFlow<RelayWorkspaceSummary>` is pre-computed off-main-composition via `combine(...)` + `stateIn(...)`, driving the live top-toolbar status subtitle without recalculating filters during every Compose frame.
   - Initial cold fetches cross-fade smoothly from GPU-animated shimmer placeholders (`RelaySkeletonTaskFeed`, `RelaySkeletonListFeed`) into real lists via `AnimatedContent`.
2. **Dependency Inversion Principle (DIP)**:
   - `RelayDoViewModel` depends on `TaskBoardRepository` (in `domain/repository/`), **not** directly on `RelayDoRepository`.
   - `AppContainer` (`di/AppContainer.kt`) provides the concrete `RelayDoRepository` at runtime and creates user-scoped `ViewModelProvider.Factory` instances. Swapping in a fake repository for unit tests or migrating to a different backend requires changing only `AppContainer`.
3. **Centralized Pure Domain Policies (`TaskAccessPolicy`)**:
   - All authorization and filtering rules live in `domain/policy/TaskAccessPolicy.kt`:
     - `isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded)`
     - `canCompleteTask(task, currentUserId, isLeftTeam)`
     - `canRespondToTask(task, currentUserId, isLeftTeam)`
     - `canManageSentTask(task, currentUserId, isLeftTeam)`
     - `canDeleteTask(task, currentUserId, isLeftTeam)`
     - `canAssignInGroup(group, currentUserId)`
     - `filterInboxTasks(...)` & `filterSentTasks(...)`
   - Inbox, Sent, Detail Sheet, ViewModel overdue sync, and WorkManager all call the same policy functions—preventing drift between screens and background jobs.
4. **Configuration-Safe UI State**:
   - All user form drafts (`AssignTaskScreen`, `RefuseOrRescheduleSheet`, `ReassignTaskSheet`, filter selections) use `rememberSaveable` so screen rotations never discard typed input.
5. **Zero-Trust Backend Parity**:
   - Client-side guards (`TaskAccessPolicy`) are mirrored 1-to-1 in `/firestore.rules` and verified by automated emulator tests in `/firestore.test.js`.

---

## 3. Technologies Used & How Each Subsystem Works

### 3.1 Firebase Firestore (Named Database) & Security Rules
- **Database Instance**: Connects to the dedicated named Firestore database defined in `res/values/firebase_applet_config.xml` (`R.string.firestore_database_id`), never the default database.
- **Collections**:
  - `users/{uid}`: User display name, email, photo URL, timestamps.
  - `groups/{groupId}`: Team metadata (`name`, `type` = `DUO` or `SQUAD`, `maxMembers`, `ownerId`, `memberUids`, `memberNames`, `inviteCode`, `inviteRevoked`, `accentIndex`).
  - `invites/{inviteCode}`: Direct-lookup invite documents (`allow list: if false` prevents scraping; `allow get` requires the exact 6-char code).
  - `tasks/{taskId}`: Shared task documents with strict state transitions (`PENDING` → `RESCHEDULE_PROPOSED` / `COMPLETED` / `REFUSED`), terminal immutability once `COMPLETED`, and deletion allowed for assigners, completed/refused assignees, **or assignees who have left the task's team**.
  - `activity/{eventId}`: Real-time notification feed scoped strictly to `recipientUid == request.auth.uid`. Valid event types: `TASK_ASSIGNED`, `TASK_COMPLETED`, `TASK_REFUSED`, `RESCHEDULE_PROPOSED`, `RESCHEDULE_APPROVED`, `TASK_NUDGED`, `TASK_REASSIGNED`, `TASK_DELETED`, `GROUP_JOINED`.
- **Atomic Writes**: Multi-document actions (e.g., creating a task + dispatching its activity event, assigner deleting a task + notifying the assignee via `TASK_DELETED`, creating a group + invite code, revoking/regenerating invites) execute inside Firestore Write Batches (`db.runBatch { ... }.await()`).

### 3.2 Authentication (`AuthHelper.kt`)
- Uses **Jetpack Credential Manager** (`androidx.credentials`) with `GetGoogleIdOption` (silent auto sign-in) and `GetSignInWithGoogleOption` (explicit button flow) to exchange a Google ID token for a Firebase Auth credential.
- Gracefully resolves `default_web_client_id` dynamically at runtime via `resources.getIdentifier(...)` with safe fallback handling.

### 3.3 Clickable HTTPS Invite Deep Links (`AndroidManifest.xml`, `MainActivity.kt`, `Models.kt`)
- `TaskGroup.inviteLink()` formats every share link as `https://relaydo.app/join/<CODE>`, placed on its own line in share intents so messaging apps (WhatsApp, Telegram, SMS, Email) automatically highlight it as a clickable link.
- `AndroidManifest.xml` registers `ACTION_VIEW` intent filters for `https://relaydo.app/join`, `http://relaydo.app/join`, and legacy `relaydo://join`.
- `MainActivity.handleIncomingIntent(...)` and `RelayFormatters.extractInviteCode(...)` parse web URLs, custom-scheme URLs, or bare 6-character codes and route directly into `JoinGroupSheet`.

### 3.4 Real-Time & Background Notification Architecture
RelayDo uses a **3-tier delivery pipeline** so notifications arrive reliably whether the app is open, backgrounded, or the device is locked:
1. **Always-On Live Sync (`RelayDoLiveSyncService.kt`)**:
   - A `dataSync` Foreground Service maintaining real-time Firestore `addSnapshotListener` streams on `activity` and `tasks` (when enabled in Settings).
   - Newly arriving unread events immediately trigger `RelayDoNotificationManager.dispatchActivityEvent(...)`, including `TASK_DELETED` assigner-deletion notices, while respecting `notifyImmediately` (quiet tasks stay silent in the feed).
   - Automatically restarts on device reboot via `BootRescheduleReceiver` (`RECEIVE_BOOT_COMPLETED`).
2. **Custom Persistent Overdue Reminders (`OverdueReminderScheduler.kt` & `OverdueAlarmReceiver.kt`)**:
   - Assigners configure per-task repeating intervals (`1..1440` minutes) and custom overdue notes.
   - `RelayDoViewModel` combines `inboxTasksState` with `groupsState`, strips out left-team tasks, and syncs active deadlines into `OverdueReminderScheduler` (backed by `AlarmManager` + `SharedPreferences` snapshot).
   - Completing, refusing, deleting a task, or leaving its team immediately cancels its scheduled alarms.
3. **Opt-In WorkManager Incomplete Task Check-In (`PendingTaskReminderWorker.kt`)**:
   - Scheduled via `WorkManager.enqueueUniquePeriodicWork(...)` **only** when the user enables **Incomplete Task Check-In** in Settings (configurable to every 4h, 6h, 8h, 10h, or 12h).
   - Queries active teams and pending tasks (excluding left-team tasks), falling back to the cached local snapshot when offline, and posts a single consolidated summary alert badged with the highest pending task importance icon.
4. **Importance-Specific Status Bar Icons**:
   - Vector drawables in `res/drawable/` (`ic_notif_urgent.xml`, `ic_notif_high.xml`, `ic_notif_medium.xml`, `ic_notif_low.xml`) visually distinguish urgent tasks right in the Android status bar and notification shade.

### 3.5 Unified Design System, Dual Theme Engine & Typography
- **Unified Solid-Card Principle (`AdaptiveUiComponents.kt`)**:
  - Consistent opaque grouped cards (`RelaySolidCard`), user-configurable corner geometry (`CardCornerStyle`: `SHARP`, `BALANCED`, `ROUNDED`), optional hairline borders (`showCardBorders`), optional priority left accent strip (`showImportanceAccentBar`), optional compact task cards (`compactTaskCards`), Swiss-tracked section eyebrows (`RelaySectionEyebrow`), tinted icon badges (`RelayIconBadge`), full-row clickable grouped rows (`RelayGroupedRow`), segmented bars (`RelaySegmentedBar`), GPU shimmer skeletons (`RelaySkeletonTaskFeed`, `RelaySkeletonListFeed`), and confirmation dialogs (`RelayConfirmDialog`).
- **Dual Theme Engine (`Theme.kt`, `AppThemeSettings.kt`)**:
  - `UiDesignSystem.MATERIAL3_EXPRESSIVE`: Generous pill radii, expressive spring motion, bold tonal surfaces.
  - `UiDesignSystem.MIUI`: Crisp continuous cards, compact switches, editorial headers, and tight HyperOS geometry.
  - Switching engines updates `LocalAppAppearance` app-wide instantly with animated `ColorScheme` cross-fades (`animateColorAsState`).
- **Color Engine (`Theme.kt`)**:
  - Supports **4 Theme Modes** (`AUTO`, `LIGHT`, `DARK`, `AMOLED` pure `#000000`), **3-Stripe Color Presets** (including Android 12+ `DYNAMIC` wallpaper colors), **9 Material Color Styles** (`TONAL_SPOT`, `NEUTRAL`, `VIBRANT`, `EXPRESSIVE`, `RAINBOW`, `FRUIT_SALAD`, `MONOCHROME`, `FIDELITY`, `CONTENT`), and **Color Spec** (`SPEC_2025` / `SPEC_2021`).
  - Supports live **Interface Scale** (`85%–115%`), **Text Size** (`80%–120%`), **Glass Refraction Depth** (`40%–140%`), and global **Haptic Touch Feedback** toggle via `RelayChunkyPillSlider` and `LocalDensity`.
- **Typography (`Type.kt`)**:
  - Bundles local `.ttf` Google Fonts in `res/font/`: **Space Grotesk** (display & headlines), **Inter** (UI & body copy), and **JetBrains Mono** (tabular numerals `tnum` for countdowns, timestamps, invite codes, and metrics via `RelayTypeTokens`).

### 3.6 Live Backdrop-Refracting AGSL Liquid Glass, Adaptive Layout & Compose Performance
- **`LiquidGlassShader.kt`**:
  - Implements a real backdrop-capture pipeline combining techniques from `Kyant0/AndroidLiquidGlass`, `Abdullajon1881/LiquidGlass`, and `PrismalAGSL`:
    1. `RelayDoApp` creates a `LiquidBackdropState` (`rememberLiquidBackdropState()` backed by Compose's `rememberGraphicsLayer()`), provides it via `LocalLiquidBackdrop`, and records scrolling screen content with `Modifier.captureLiquidBackdrop(backdropState)`.
    2. Floating glass chrome (`TouchSlideBottomNavBar`, `SlidableToastHost`, floating FAB/headers) applies `Modifier.liquidGlassShaderSurface(...)`, which draws the captured backdrop through a cached Android 13+ (API 33+) `RenderEffect` (`CachedBlurEffectHolder` + `createRuntimeShaderEffect` running `LIQUID_BACKDROP_REFRACTION_AGSL`).
    3. Both AGSL shaders compute **polynomial smooth-min (`smin`) SDF droplet-to-capsule union**, Snell-style refractive offsets, per-channel RGB chromatic dispersion, luminance-preserving vibrancy boost, and Fresnel rim specular highlights—reading animated touch-slide parameters strictly via deferred draw-phase lambdas (`focalXProvider`, `refractionIntensityProvider`) so dragging produces **zero recompositions**.
    4. Gracefully falls back to a crisp translucent frosted rim on API 26–32.
- **`AdaptiveLayout.kt` & Compose Optimization**:
  - Computes canonical `RelayWindowWidthClass` (`COMPACT < 600dp`, `MEDIUM 600..839dp`, `EXPANDED >= 840dp`) at the root `BoxWithConstraints` and provides `LocalAdaptiveLayout` across all screens.
  - `AdaptiveHeaderAction` renders 48dp accessible tonal icon buttons wrapped in Material 3 `TooltipBox` + `PlainTooltip` on Compact phones and full single-line icon + label buttons on Medium/Expanded tablets—eliminating vertical label wrapping on narrow displays.
  - `@Immutable` annotations on all models (`Models.kt`, `RelayWorkspaceSummary`), `contentType` + stable keys on all `LazyColumn` feeds, and deferred layout/draw-phase animations (`offset {}`, `graphicsLayer {}`) minimize recompositions and frame drops.
- **`ModernShellComponents.kt`**:
  - `TouchSlideBottomNavBar`: Allows users to press and slide horizontally across tabs with optional haptic feedback (`appearance.hapticsEnabled`) and a unified smooth-min refractive droplet indicator, opening the destination tab on release with zero per-frame recompositions.
  - `SlidableToastHost`: Swipe-to-dismiss floating toast notifications with live glass refraction.

### 3.7 Theme-Adaptive Procedural Vector Illustrations, 3-Slide Landing & Walkthrough Guide
- **`RelayVectorIllustrations.kt`**: All empty-state artwork (`INBOX_EMPTY`, `SENT_EMPTY`, `TEAMS_EMPTY`, `ACTIVITY_EMPTY`, `HISTORY_EMPTY`) scales responsively via `aspectRatio` + `widthIn` and draws natively in Jetpack Compose `Canvas` bound to `MaterialTheme.colorScheme`, controlled by the **Use illustrations** toggle in Settings (`AppAppearanceState.useImagesEnabled`).
- **`AuthScreen.kt`**: Interactive 3-slide `HorizontalPager` pre-login landing experience with bespoke theme-colored Canvas illustrations, scroll-linked `graphicsLayer` depth interpolation, spring pill indicators, Skip/Next controls, pending invite banner, and persistent Google Sign-In CTA.
- **`WalkthroughGuideOverlay.kt`**: On-demand 4-step animated floating walkthrough guide with directional `AnimatedContent` transitions, theme-adaptive Canvas step graphics, and Back/Next/Done/Skip controls—accessible anytime from Profile or Settings (never auto-shown on login).

---

## 4. Complete Project Structure Map

```text
app/src/main/java/com/example/
├── MainActivity.kt                        # Activity host, HTTPS & custom-scheme deep-link handler, edge-to-edge root
├── di/
│   └── AppContainer.kt                    # Manual DI container (ThemePreferencesStore, TaskBoardRepository, VM Factory)
├── domain/
│   ├── policy/
│   │   └── TaskAccessPolicy.kt            # Centralized pure business rules, permissions, left-team detection & TaskFilter
│   └── repository/
│       └── TaskBoardRepository.kt         # Domain repository interface (Dependency Inversion)
├── data/
│   ├── firebase/
│   │   ├── AuthHelper.kt                  # Credential Manager Google Sign-In & Firebase Auth sign-out
│   │   ├── FirestoreErrorHelper.kt        # Structured Firestore diagnostic logging
│   │   └── RelayDoRepository.kt           # Firestore named-DB implementation of TaskBoardRepository (atomic batches)
│   └── model/
│       └── Models.kt                      # Data classes (TaskGroup, SharedTask, ActivityEvent, GroupInvite, UiState) & formatters
├── notifications/
│   ├── RelayDoNotificationManager.kt      # Notification channels, importance status-bar icons, seen-ID deduplication
│   ├── RelayDoLiveSyncService.kt          # Always-on Foreground Service (dataSync) for instant lockscreen alerts
│   ├── OverdueReminderScheduler.kt        # Custom-interval repeating overdue AlarmManager scheduler & local snapshot
│   ├── OverdueAlarmReceiver.kt            # BroadcastReceiver firing persistent overdue notifications
│   ├── BackgroundSyncScheduler.kt         # Fallback background sync alarm & BootRescheduleReceiver
│   └── PendingTaskReminderWorker.kt       # Opt-in WorkManager periodic incomplete task check-in worker
└── ui/
    ├── RelayDoApp.kt                      # Top-level app shell, LocalLiquidBackdrop capture, live-status toolbar, routes & dialogs
    ├── viewmodel/
    │   └── RelayDoViewModel.kt            # MVVM state holder, eager StateFlows, derived RelayWorkspaceSummary & overdue sync
    ├── theme/
    │   ├── AppThemeSettings.kt            # Persistent SharedPreferences + StateFlow for all appearance, card & glass settings
    │   ├── Color.kt                       # Base palette tokens & color helpers
    │   ├── Theme.kt                       # Dual theme engine, 9 color styles, dynamic wallpaper color & animated transitions
    │   └── Type.kt                        # Space Grotesk, Inter, JetBrains Mono & RelayTypeTokens
    ├── components/
    │   ├── AdaptiveLayout.kt              # Canonical WindowWidthClass, LocalAdaptiveLayout & M3 TooltipBox AdaptiveHeaderAction
    │   ├── AdaptiveUiComponents.kt        # Unified solid-card primitives, draw-phase micro-animations, GPU shimmer skeletons & RelayMotion
    │   ├── LiquidGlassShader.kt           # Cached RenderEffect + polynomial smin AGSL droplet refraction & deferred draw-phase shader reads
    │   ├── ModernShellComponents.kt       # Zero-recomposition touch-slide bottom navigation bar & swipe-to-dismiss toast host
    │   ├── RelayVectorIllustrations.kt    # Responsive theme-adaptive procedural Canvas vector empty-state illustrations
    │   ├── WalkthroughGuideOverlay.kt     # On-demand 4-step animated floating walkthrough guide overlay (launched from Profile/Settings)
    │   ├── TaskCards.kt                   # ExpressiveTaskCard (single relative time, priority strip, compact density), SwipeToDelete
    │   ├── GroupAndTaskSheets.kt          # CreateGroupSheet (clean, no accent picker) & JoinGroupSheet
    │   ├── ProfileSheet.kt                # Responsive AnimatedProfileDialog with App Walkthrough Guide entry point
    │   └── ResponseAndDetailSheets.kt     # TaskDetailSheet (full timestamps), RefuseOrRescheduleSheet & ReassignTaskSheet
    └── screens/
        ├── AuthScreen.kt                  # 3-slide theme-illustrated HorizontalPager landing experience & Google Sign-In
        ├── InboxAndSentScreens.kt         # Compact Home Inbox (with Filter BottomSheet) & Sent screen + shimmer transitions
        ├── GroupsAndActivityScreens.kt    # Teams (Duos & Squads, clickable share links, revoke/delete) & responsive Activity feed
        ├── HistoryScreen.kt               # Full chronological task audit history
        ├── AssignTaskScreen.kt            # Full-screen task delegation form with draft-discard confirmation dialog
        └── SettingsScreen.kt              # Live preview, dual engine, 9 color styles, card style, glass depth & Help/Guide section

Root Firebase & Configuration Files:
├── firestore.rules                        # Zero-trust Firestore security rules
├── firestore.test.js                      # Automated Node.js + Firestore Emulator security test suite (10 tests)
├── firebase-blueprint.json                # Schema documentation blueprint
└── ARCHITECTURE_AND_GUIDE.md              # This guide
```

---

## 5. Developer Cookbook — How to Change or Extend Any Feature

Because RelayDo separates **UI**, **ViewModel**, **Domain Policies**, **Repository Contracts**, and **Infrastructure**, almost any change follows a clean, predictable recipe:

### 5.1 How to Change Business Rules (Permissions, Left-Team Behavior, Filtering)
1. Open `domain/policy/TaskAccessPolicy.kt`.
2. Edit the single pure function (e.g., `canCompleteTask`, `canDeleteTask`, `canAssignInGroup`, or `filterInboxTasks`).
3. If the change alters who can write or delete Firestore documents, mirror the exact condition in `/firestore.rules`, add a test case in `/firestore.test.js`, run the emulator suite, and redeploy rules.

### 5.2 How to Add a New Field to a Shared Task (e.g., `estimatedMinutes`)
1. **Model**: Add `val estimatedMinutes: Long = 0L` with a default value to `SharedTask` in `data/model/Models.kt`.
2. **Repository Contract & Implementation**: Add the parameter to `TaskBoardRepository.createTask(...)` (`domain/repository/TaskBoardRepository.kt`) and write it to `taskPayload` in `RelayDoRepository.createTask(...)`.
3. **Security Rules**: Add `'estimatedMinutes'` to `incoming().keys().hasOnly([...])` and validate its type in `isValidTask(data)` inside `/firestore.rules`. Update `/firestore.test.js` and run the emulator tests.
4. **ViewModel & UI**: Thread the parameter through `RelayDoViewModel.createTask(...)`, add the input control to `AssignTaskScreen.kt`, and render it in `TaskCards.kt` / `ResponseAndDetailSheets.kt`.

### 5.3 How to Add a New Theme Color Preset, Color Style, or Visual Toggle
1. Open `ui/theme/AppThemeSettings.kt`.
2. Add a new enum entry to `ColorPreset` / `ColorStyle` / `CardCornerStyle`, or add a persisted property to `AppAppearanceState` and `ThemePreferencesStore`.
3. In `ui/theme/Theme.kt` (or `AdaptiveUiComponents.kt` / `TaskCards.kt`), read the property from `LocalAppAppearance.current`.
4. Add a `RelayGroupedRow` or `RelaySegmentedBar` in `ui/screens/SettingsScreen.kt` (iterating `entries` automatically for enums).

### 5.4 How to Add or Customize a Theme-Adaptive Vector Illustration
1. Open `ui/components/RelayVectorIllustrations.kt`.
2. Add a new value to `enum class RelayIllustrationType` and draw its Canvas artwork inside `RelayVectorIllustration` using `MaterialTheme.colorScheme` tokens so it recolors dynamically with every theme.
3. Pass the new `RelayIllustrationType` into `RelayEmptyStateScene(...)` — it automatically respects the user's **Use illustrations** toggle in Settings.

### 5.5 How to Add a New Screen or Top-Level Tab
- **New Full-Screen Overlay Route** (like Settings or History):
  1. Add a value to `private enum class RelayRoute` in `ui/RelayDoApp.kt`.
  2. Create your Composable in `ui/screens/` with `BackHandler { onBack() }`.
  3. Wire the new `when (route)` branch inside `AnimatedContent` in `RelayDoApp.kt` (automatically inherits Material 3 Expressive screen transitions).
- **New Bottom Navigation Tab**:
  1. Add an entry to `enum class RelayTab` in `ui/RelayDoApp.kt` with its label and selected/unselected Material icons.
  2. `TouchSlideBottomNavBar` and `NavigationRail` automatically render all `RelayTab.entries` with smooth touch-sliding, live liquid glass refraction, and directional shared-axis transitions.

### 5.6 How to Swap the Backend or Write Unit Tests Against a Fake Repository
1. Implement `TaskBoardRepository` with an in-memory `MutableStateFlow`-backed fake class (no Firebase dependency needed).
2. Pass that fake into `RelayDoViewModel(appContext, fakeRepo, currentUserId)` in unit/Robolectric tests, or swap the concrete instance inside `di/AppContainer.kt`.

### 5.7 How to Test Firestore Security Rules Locally
Run the automated Firestore Emulator security test suite from the project root:
```bash
firebase emulators:exec --only firestore --project demo-relaydo "node --test firestore.test.js"
```
All **10 tests** cover:
1. User profile isolation & ownership
2. Duo/Squad creation, invite lookup anti-scraping, and max-member enforcement
3. Task creation, completion timestamps, and terminal immutability
4. Refusal & reschedule proposal approval workflow
5. Activity feed privacy & deletion
6. Invite revocation & regeneration
7. Quiet (silent) task delivery & completed task deletion
8. Solo-team assignment guard & owner team deletion
9. Left-team pending task deletion permissions
10. Assigner task deletion atomically dispatching a `TASK_DELETED` notification to the assignee

---

*Built with Kotlin, Jetpack Compose, Material 3 Expressive + MIUI Dual Engine, Live Backdrop-Refracting AGSL Liquid Glass, WorkManager, and Firebase Firestore.*
