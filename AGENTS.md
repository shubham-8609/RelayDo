# RelayDo — Agent & Contributor Guide

This file gives coding agents (including Antigravity on desktop and mobile) instant context on RelayDo's architecture, safety rules, and verification workflow.

## Stack & Key Facts
- **Language / UI**: Kotlin + Jetpack Compose + **Material 3 Expressive (`1.5.0`)** ONLY (MIUI/Miuix was removed intentionally).
- **SDK**: `compileSdk = 37`, `targetSdk = 36`, `minSdk = 24`, Java `11`.
- **Package / App ID**: `namespace = "com.example"`, `applicationId = "com.aistudio.relaydo.k7m2xp"` (**NEVER change `applicationId`** — bound to Firebase Auth, Firestore, FCM, and Google Sign-In).
- **Backend**: Firebase Auth (Google Credential Manager only), Cloud Firestore, Firebase Cloud Messaging, optional Cloud Function in `functions/index.js`.
- **Optics & Extras**: `kyant0:backdrop` + `shapes` (Liquid Glass), `material-color-utilities` (HCT), `zxing-core` (QR), `play-services-mlkit-text-recognition:19.0.2` (unbundled on-device OCR), `coil-compose`, `work-runtime-ktx`.

## Verification Commands
```bash
# Always pass ANDROID_HOME if not already exported
./gradlew testDebugUnitTest assembleDebug lintDebug --console=plain --no-daemon

# Firestore rules emulator tests
npx -y firebase-tools@latest emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```

Current baseline (verified before push):
- `testDebugUnitTest`: **34 tests, 0 failures, 0 errors, 0 skipped**
- `lintDebug`: **0 errors** (127 warnings, 1 hint)
- `assembleDebug`: ~32 MB `app-debug.apk`

## Hard Constraints & Conventions
- **Secrets & signing**: NEVER commit `*.jks`, `*.keystore`, `*.p12`, `.env`, `signing.env`, or `*.apk`/`*.aab`. Do NOT alter `signingConfigs` in `app/build.gradle.kts`.
- **Firestore Security Rules**: `firestore.rules` uses strict owner/member/role validation. Always run `firestore.test.js` after any rules edit, and preserve member-removal (`Action 3b`) permissions.
- **No in-app walkthrough guide or Settings live preview**: Both were intentionally removed; keep only the onboarding slides on `AuthScreen.kt`.
- **Android `RemoteViews` safety**: Never call non-remotable methods like `ProgressBar.setProgressDrawable` via `setInt` in `RelayDoWidgetHelpers.kt` (use dual visibility-toggled `ProgressBar`s instead). Always run `WidgetProvidersTest` after widget XML edits.
- **Quick Settings Tile (`targetSdk 36`)**: Keep `startActivityAndCollapse(PendingIntent)` on API 34+ (`QuickAssignTileService.kt`).
- **Google Calendar sync (`Option A`)**: Uses on-device `CalendarContract` only (no Calendar REST OAuth scope). `taskId -> eventId` bindings live locally in `CalendarPreferencesStore` and auto-clear when switching target calendars.
- **Share-Sheet `"Relay This"` (`Option A`)**: `ShareRelayActivity` stream-copies shared images into private `cacheDir/shared_drafts/` (10 MB cap, 24h cleanup) for on-device ML Kit OCR.

## Key Entry Points
- `app/src/main/java/com/example/MainActivity.kt` — edge-to-edge host, intent/deep-link/share-draft routing, splash overlay.
- `app/src/main/java/com/example/ui/RelayDoApp.kt` — root navigation shell, `HorizontalPager`, share-draft & calendar sync orchestration.
- `app/src/main/java/com/example/ui/viewmodel/RelayDoViewModel.kt` — state flows, task/team mutations, widget sync debounce.
- `app/src/main/java/com/example/ui/screens/SettingsScreen.kt` — Telegram-style expanding search, `1.65s` card highlight pulse, Integrations controls.
- `app/src/main/java/com/example/ui/screens/ThemesScreen.kt` — M3 Expressive palettes, scale clamps (`90–105%` UI, `85–120%` text), Liquid Glass settings, highlight pulse.
- `app/src/main/java/com/example/ui/screens/AssignTaskScreen.kt` — task creation/edit, offline screenshot OCR card, live Calendar conflict banner + `Next free` chip.
- `app/src/main/java/com/example/ui/components/ResponseAndDetailSheets.kt` — task detail sheet (`Event Timeline` and `Delivery & Rules` collapsed by default).
- `app/src/main/java/com/example/widget/RelayDoWidgetHelpers.kt` + `app/src/main/res/layout/widget_relaydo_summary.xml` — Quick Pulse v2 home screen widget.
