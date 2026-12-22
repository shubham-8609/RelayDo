# RelayDo Architecture & Developer Guide

## 1. Package & Layer Architecture

RelayDo follows clean layered boundaries separation between domain models/policies, Firebase data persistence, Android background delivery, and Compose UI:

```text
app/src/main/java/com/example/
├── RelayDoApplication.kt                  # Singleton AppContainer + Notification channels + offline Firestore setup
├── MainActivity.kt                        # Edge-to-edge UI host, deep links, notification extras -> RelayDoAppShell
├── di/
│   └── AppContainer.kt                    # Singleton Firestore (100 MB cache), Repository, AppearanceStore, Coordinator & VM factory
├── domain/
│   ├── model/DomainModels.kt              # Pure Kotlin models, enums, UiState, thread-safe RelayFormatters
│   ├── policy/TaskAccessPolicy.kt         # Pure authorization, left-team guards, TaskFilterCriteria search & filter rules
│   └── repository/
│       ├── AppearanceStore.kt             # Observable UI & reminder preferences contract
│       ├── BackgroundAlertCoordinator.kt  # Platform-agnostic alarm & notification dispatcher interface
│       └── TaskBoardRepository.kt         # Repository contract for teams, invites, tasks, timelines, activity
├── data/firebase/
│   ├── AuthHelper.kt                      # Credential Manager Google Sign-In + Email/Password Sign-In / Sign-Up + Sign-Out
│   ├── FirestoreErrorHandler.kt           # Clean FirestoreException to user-facing message mapping
│   └── RelayDoRepository.kt               # Firestore streams, batched writes, 400-doc chunking, editTask & two-step leave cleanup
├── notifications/
│   ├── AndroidBackgroundAlertCoordinator.kt
│   ├── BackgroundTaskSyncReceiver.kt      # BootRescheduleReceiver (BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_SET, TIMEZONE_CHANGED)
│   ├── OverdueNudgeReceiver.kt            # Exact alarm receiver triggering persistent overdue nudges
│   ├── OverdueReminderScheduler.kt        # Persist + schedule/reschedule repeating overdue alarms (skips left teams)
│   ├── PendingTaskReminderWorker.kt       # Opt-in WorkManager periodic check-in for incomplete tasks
│   ├── RelayDoFirebaseMessagingService.kt # High-priority FCM receiver + token sync
│   ├── RelayDoLiveSyncService.kt          # remoteMessaging foreground service with API 34+ onTimeout handling
│   └── RelayDoNotificationManager.kt      # 5 notification channels, priority mapping, LRU seen-ID dedup, deep-link PendingIntents
└── ui/
    ├── RelayDoApp.kt                      # Navigation shell, LayerBackdrop capture, EclipseChromeState, sheets & route transitions
    ├── viewmodel/RelayDoViewModel.kt      # Testable StateFlows, active mutation counter, alarm lifecycle & filter state
    ├── theme/
    │   ├── AppThemeSettings.kt            # Appearance state, SharedPreferences store, corners & toggles
    │   ├── Color.kt                       # Fallback M3 seed palette constants
    │   ├── Theme.kt                       # MaterialKolor HCT dynamic scheme engine + Dual M3 Expressive & MIUI themes
    │   └── Type.kt                        # Tabular numeral & editorial typography hierarchy
    ├── components/
    │   ├── AdaptiveLayout.kt              # Compact/Medium/Expanded window classes + 1/2 column grid helpers
    │   ├── AdaptiveUiComponents.kt        # Dual M3 / Miuix surfaces, buttons, switches, dialogs, confirm sheets
    │   ├── GroupAndTaskSheets.kt          # CreateGroupSheet, JoinGroupSheet, Date & Time picker dialogs
    │   ├── LiquidGlassShader.kt           # io.github.kyant0:backdrop optical blur + lens surface & eligibility checks
    │   ├── ModernShellComponents.kt       # EclipseChromeState, EclipseNavPill, SlidableToastHost
    │   ├── ProfileSheet.kt                # Animated profile modal & quick design-engine toggle
    │   ├── RelayVectorIllustrations.kt    # Theme-adaptive Canvas illustrations
    │   ├── ResponseAndDetailSheets.kt     # RefuseOrRescheduleSheet, TaskDetailSheet, ReassignTaskSheet
    │   ├── TaskCards.kt                   # ExpressiveTaskCard, ImportanceBadge, SwipeToDeleteContainer
    │   └── WalkthroughGuideOverlay.kt     # On-demand 4-step feature walkthrough
    └── screens/
        ├── AssignTaskScreen.kt            # Create & Edit task composer with unsaved-draft guard
        ├── AuthScreen.kt                  # 3-slide onboarding pager, Google Sign-In & Email/Password Sign-In/Sign-Up
        ├── GroupsAndActivityScreens.kt    # Teams search/2-col grid, invite controls, leave/delete cleanup dialogs & Activity feed
        ├── HistoryScreen.kt               # Searchable audit log across active & soft-deleted tasks
        ├── InboxAndSentScreens.kt         # Dashboard heroes, search, multi-facet FilterBottomSheet & responsive 2-col grids
        └── SettingsScreen.kt              # Theme Studio, HCT palette preview, Liquid Glass optics, Battery Optimization & Check-Ins
```

---

## 2. Firestore Data Model & Security Rules (`firestore.rules`)

All data resides in named Firestore database `ai-studio-android-relaydo-3233229c-38b6-499f-af94-e5373be1980e` (`R.string.firestore_database_id`), backed by a 100 MB offline persistence cache configured in [`AppContainer`](app/src/main/java/com/example/di/AppContainer.kt):

1. `/users/{userId}` — Owner-isolated profile, personal streak counters, and optional `fcmToken` (<= 512 chars).
2. `/groups/{groupId}` — Shared Duo (`maxMembers = 2`) or Squad (`maxMembers = 20`) with member list uniqueness check, join timestamps, and revocable invite metadata.
3. `/invites/{inviteCode}` — Public authenticated lookup mapping uppercase invite code -> group metadata.
4. `/tasks/{taskId}` — Shared task state (`PENDING`, `COMPLETED`, `REFUSED`, `RESCHEDULE_PROPOSED`) with soft-delete archival (`allow delete: if false;`), immutable `originalDueAt`, and hardened assigner edit validation preventing `firstOpenedAt` tampering unless reassigning.
5. `/tasks/{taskId}/events/{eventId}` — Immutable chronological audit trail including `EDITED` and `REASSIGNED` transitions.
6. `/activity/{eventId}` — Per-recipient real-time alert stream including `TASK_EDITED`, powering both live listeners and `functions/index.js` (`dispatchRelayDoActivityPush`).

---

## 3. UI & Chrome Mechanics

- **LayerBackdrop Pipeline**: [`RelayDoAppShell`](app/src/main/java/com/example/ui/RelayDoApp.kt) creates a single `rememberRelayLiquidBackdrop` passed via `LocalLiquidBackdrop`. The ambient orb layer and full-bleed scrollable screen content sit inside `Modifier.captureLiquidBackdrop(backdrop)`, while floating overlays (`AdaptiveRelayTopBar`, `RelayFab`, `EclipseNavPill`) sit above it as siblings so `io.github.kyant0:backdrop` never samples itself recursively.
- **Scroll-Reactive Chrome**: Every main feed (`InboxScreen`, `SentScreen`, `GroupsScreen`, `ActivityScreen`) connects `Modifier.nestedScroll(chromeState.nestedScrollConnection)` so scrolling updates top-bar frosted fill (`topEdgeProgress`) and compacts the floating `EclipseNavPill` smoothly, resetting on tab change (`chromeState.onResetScroll()`).
- **Responsive Breakpoints**: [`RelayAdaptiveLayout`](app/src/main/java/com/example/ui/components/AdaptiveLayout.kt) switches Compact phones (1 column + `EclipseNavPill`) to Medium/Expanded tablets (2 columns via `gridColumns` and `NavigationRail` on expanded widths).

---

## 4. Test Coverage

- `app/src/test/java/com/example/domain/model/RelayFormattersTest.kt` — Invite link extraction (`https://relaydo.app/join`, `relaydo://join`), single timing badge, completion deltas, initials.
- `app/src/test/java/com/example/domain/policy/TaskAccessPolicyTest.kt` — Solo vs. duo assignability, left-team locks, edit/delete rules, unified filtering (`REFUSED`, priority, category, search query).
- `app/src/test/java/com/example/ui/viewmodel/RelayDoViewModelTest.kt` — Coroutine/StateFlow tests covering `workspaceSummary`, appearance & filter updates, success-only alarm cancellation, `editTask`, and `leaveGroup` cleanup flags.
- `app/src/test/java/com/example/ExampleRobolectricTest.kt` — Robolectric resource/context smoke check.
- `firestore.test.js` — 12 Firebase Emulator Security Rules tests verifying user PII isolation, `fcmToken`, `editTask` anti-tampering, duplicate-UID eviction protection, and two-step / atomic team cleanup.
