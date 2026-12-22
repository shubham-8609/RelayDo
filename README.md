# RelayDo

**RelayDo** is an Android task-relay and delegation app built with Jetpack Compose, **Material 3 Expressive** (`1.5.0`), genuine AGSL **Liquid Glass** optics (`io.github.kyant0:backdrop` + `shapes`), HCT dynamic color palettes (`com.materialkolor:material-color-utilities`), Firebase Authentication (Google Sign-In via Credential Manager), Cloud Firestore, Firebase Cloud Messaging, WorkManager, `AlarmManager`, and unbundled ML Kit Text Recognition.

Create a **Duo** (2 members) or **Squad** (up to 20 members), share a **6-character invite code or QR badge**, assign prioritized tasks with instant or silent delivery, negotiate due times, and keep tasks synced across your home screen widget, Quick Settings shade, Share Sheet, and Google Calendar.

---

## Key Features

### 1. Duo & Squad Collaboration (`Teams` Tab)
- Create a **Duo** (max 2) or **Squad** (max 20) in seconds.
- Share or scan **6-character invite codes & QR badges** (`ZXing` on-device decoding — no camera images leave the device).
- Team owners can **Copy**, **Share QR**, **Rotate**, **Revoke**, or **long-press a member to remove** them from the team.
- Search across team names, member names, and invite codes.

### 2. Full Task Lifecycle & Analytics
- **Assign & Edit Tasks**: Pick team, assignee, priority (`Urgent`, `High`, `Medium`, `Low`), category (`Productivity`, `Chores`, `Errands`, `Fitness`, `Study`, `Personal`), cadence (`Once`, `Daily`, `Weekly`), due date/time, mandatory vs. refusable policy, instant vs. quiet delivery, and optional repeating overdue reminders (off by default).
- **Assignee Negotiation**: Mark tasks **Complete** (cancels pending alarms and logs completion timing delta), **Refuse** with reason, or **Propose a New Time** (capped at 2 extension requests when declined).
- **Rate-Limited Nudges**: Assigners can send overdue nudges at most once per minute.
- **Collapsible Details**: **Event Timeline** (with `"Show more"` pagination) and **Delivery & Rules** start collapsed for a clean, scannable task detail sheet.
- **History & Profile**: Searchable full history view plus a compact Profile modal with smooth count-up stats, live-sync status dot, and optional Liquid Glass top card.

### 3. Integrations
- **Google Calendar Two-Way Sync (`CalendarContract`)**:
  - Opt-in on-device sync mirrors assigned tasks (and sent tasks if toggled) onto your chosen synced Google Calendar with reminders and `ExtendedProperties` (`relaydo_task_id`) deduplication.
  - Completed tasks stay on your calendar with a **`✓ ` prefix and reminder removed** (or delete on complete via Settings toggle).
  - Drag-to-reschedule edits made in Google Calendar (≥ 5 min) surface an in-app confirmation banner (**Update Due** / **Propose Time** / **Revert**) instead of silently overwriting team state.
  - Live **scheduling conflict warnings** with a 1-tap **`Next free`** chip while assigning due times.
- **Share-Sheet `"Relay This"` Target**:
  - Share any URL, plain text, WhatsApp/Telegram message, or screenshot directly to RelayDo to create a task in 2 taps.
  - Screenshots stay in private app cache (`10 MB` cap, auto-cleaned after `24h`) and offer offline on-device **ML Kit Text Recognition** (`play-services-mlkit-text-recognition:19.0.2`).
- **Quick Settings Tile (`Relay Task`)**:
  - One-tap tile in the Android notification shade jumping straight into Assign Task (API 34+ `PendingIntent` compliant, cached active/overdue subtitle from `WidgetSnapshotStore`).
  - Pin directly from **Settings → Integrations → Add Quick Settings Tile** on Android 13+.

### 4. Home Screen Widget (`RelayDo Quick Pulse` v2)
- Material You 4×2 widget designed in Figma ([design file](https://www.figma.com/design/gMZJAXqjgsggHopVTJaaGP)) with inline bento metric pills (`Active`, `Late`, `Done`), a dual-state slim momentum progress bar, vertical importance accent bar, priority & due micro-pills, and a `36dp` circular one-tap **Complete** button.

### 5. Material 3 Expressive Themes, Liquid Glass & Polish
- **HCT Dynamic Palette Engine**: Wallpaper Dynamic + curated presets, 9 color styles, 2 color specs (`Spec 2025`, `Classic`), Light/Dark/AMOLED modes, system font toggle, and clamped scaling (`90–105%` UI, `85–120%` text).
- **Eclipse-2 Inspired Floating Navigation Pill**: Frosted Liquid Glass optics (`kyant0:backdrop` refraction + specular rim) or solid capsule mode with horizontal tab scrubbing synced with `HorizontalPager`.
- **Telegram-Style Settings Search**: Spring-driven expanding search pill with category filter chips (`All`, `Themes`, `Notifications`, `Integrations`, `About`) and a `1.65s` auto-scroll highlight pulse on the selected card.
- **Dedicated About & Legal Screen**: Privacy Policy, Terms & Conditions, Data Safety summary, Data Deletion policy, Open Source licenses, version info, and direct developer contact.
- **Restored Cold-Start Splash**: Rounded-square baton badge glide + expanding wave halo (`1.3s`) with matching light/night `android:windowBackground`.

---

## Project Layout

```text
app/src/main/java/com/example/
├── di/AppContainer.kt              # Application-scoped DI container
├── domain/                         # Pure Kotlin models, policies, SharePayloadParser
├── data/firebase/                  # AuthHelper (Credential Manager) & Firestore repository
├── integrations/
│   ├── QuickAssignTileService.kt   # Android Quick Settings Tile (API 24–36)
│   ├── share/                      # ShareRelayActivity, ShareDraftStore, ScreenshotTextExtractor
│   └── calendar/                   # CalendarPreferencesStore, CalendarSyncEngine, CalendarSyncWorker
├── notifications/                  # FCM service, LiveSync foreground service, AlarmManager, WorkManager
├── widget/                         # Quick Pulse widget provider, RemoteViews updater, snapshot store
└── ui/                             # Compose screens, adaptive Material 3 components, theme & motion
```

---

## Development & Verification Commands

```bash
# Debug APK
./gradlew assembleDebug

# Unit + Robolectric tests (34 tests)
./gradlew testDebugUnitTest

# Android Lint
./gradlew lintDebug

# Combined debug verification
./gradlew testDebugUnitTest assembleDebug lintDebug

# Firestore Security Rules emulator test suite (12 tests)
npx -y firebase-tools@latest emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```

---

## Notes on Cloning & Signing (Desktop & Mobile)

- **`applicationId`**: `com.aistudio.relaydo.k7m2xp` (do not change — tied to Firebase Auth, Firestore, and FCM).
- **Release signing**: Keystores (`*.jks`, `*.keystore`), `.env`, and `signing.env` are gitignored. Set up GitHub Actions release secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`) following [RELEASE_SETUP_GUIDE.md](RELEASE_SETUP_GUIDE.md).
- **Android config**: `app/google-services.json` is included so CI and fresh mobile clones work immediately — keep API key restrictions locked to Android package `com.aistudio.relaydo.k7m2xp` + your signing SHA-1 fingerprints in Google Cloud Console.
- **AI assistant guide**: See [AGENTS.md](AGENTS.md) for quick architecture conventions and build/test commands (great for working from **Antigravity on mobile**).
