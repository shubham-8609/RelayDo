# RelayDo

[![Version](https://img.shields.io/badge/version-v1.0.0--beta.1-blue.svg)](RELEASE_NOTES.md)
[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024%E2%80%9336)-3DDC84.svg?logo=android&logoColor=white)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF.svg?logo=kotlin&logoColor=white)](app/src/main/java/com/example)
[![Firebase](https://img.shields.io/badge/Backend-Cloud%20Firestore%20%2B%20Auth-FFCA28.svg?logo=firebase&logoColor=black)](firestore.rules)

**RelayDo** is an online collaborative task & accountability Android app built with **Kotlin**, **Jetpack Compose**, and **Firebase**. Form **Duos** (2 members) or **Squads** (up to 20 members), delegate tasks with custom schedules and persistent overdue nudges, inspect immutable per-task event timelines, and enjoy a dual **Material 3 Expressive + MIUI/HyperOS** design engine with live backdrop-refracting **AGSL Liquid Glass**.

---

## Key Features

| Category | Capabilities |
| :--- | :--- |
| **Teams & Invite Links** | Create **Duos** or **Squads**, share clickable `https://relaydo.app/join/<CODE>` invite links, revoke/rotate codes, see per-member join dates, and monitor live team task counters & activity pulse. |
| **Smart Delegation** | Assign tasks with Priority (`Urgent`–`Low`), Category, Cadence (`Once`/`Daily`/`Weekly`), Quiet vs Immediate delivery, optional Refuse / Suggest New Time, and custom repeating overdue reminders (`1–1440` min). |
| **Per-Task Event Timelines** | Immutable `/tasks/{taskId}/events/{eventId}` audit trail logging every creation, first open, nudge, reschedule proposal/decision, reassignment, completion, refusal, and soft-delete with exact server timestamps. |
| **Soft-Delete Archival & Analytics** | Deleted tasks exit active Inbox/Sent feeds and stop alarms while staying readable in **Task History** and **Live Activity**. Personal profile tracks streaks, best streak, on-time completion %, and average reply time. |
| **3-Tier Real-Time Alerts** | Always-On Live Sync foreground service for lockscreen alerts, `AlarmManager` repeating overdue nudges, importance-badged status-bar icons, and opt-in `WorkManager` incomplete-task check-ins (4h–12h). |
| **Dual Theme Engine & Liquid Glass** | Switch between **Material 3 Expressive** and **MIUI / HyperOS**, 4 theme modes (Auto / Light / Dark / AMOLED), 9 Material color styles, Android 12+ dynamic wallpaper color, configurable card shapes/density, and live Android 13+ AGSL droplet refraction. |
| **Adaptive Phone & Tablet UI** | Responsive `Compact` / `Medium` / `Expanded` layouts with `NavigationRail`, Material 3 `TooltipBox` compact header actions, 3-slide pre-login pager, and an on-demand 4-step walkthrough guide. |

For full system design, data model, and developer extension recipes, see [`ARCHITECTURE_AND_GUIDE.md`](ARCHITECTURE_AND_GUIDE.md).
For the latest changelog and APK comparison, see [`RELEASE_NOTES.md`](RELEASE_NOTES.md).

---

## Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material 3, Custom AGSL `RuntimeShader` + `RenderEffect` (API 33+)
- **Architecture**: Clean Architecture + MVVM + Unidirectional Data Flow (`StateFlow`), manual DI (`AppContainer`)
- **Backend & Persistence**: Firebase Auth (Jetpack Credential Manager Google Sign-In), Cloud Firestore (named database, 100 MB `PersistentCacheSettings`, atomic `WriteBatch`, zero-trust `firestore.rules`)
- **Background & Notifications**: `ForegroundService` (`dataSync`), `AlarmManager`, `WorkManager`
- **Typography**: Bundled Space Grotesk, Inter, and JetBrains Mono (`.ttf`)

---

## Local Development & Verification

### 1. Build Debug APK Locally
```bash
# Restore debug keystore (if not already present)
base64 -d debug.keystore.base64 > debug.keystore

# Build Debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleDebug
```

### 2. Build R8-Shrunk Release APK Locally
```bash
export KEYSTORE_PATH="/path/to/my-upload-key.jks"
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"

# Build Release APK -> app/build/outputs/apk/release/app-release.apk
./gradlew :app:assembleRelease
```

### 3. Run Firestore Security Rules Emulator Tests
```bash
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```

---

## Publishing a Public GitHub Release (Release APK + Debug APK)

> **New to Android keystores, GitHub Secrets, or Firebase SHA keys?** Follow the 5-minute click-by-click guide in **[`RELEASE_SETUP_GUIDE.md`](RELEASE_SETUP_GUIDE.md)** — it includes a **1-click GitHub Actions keystore & SHA generator** (`.github/workflows/generate-signing-key.yml`), a **1-click Windows PowerShell script** (`scripts/setup-release-signing.ps1`), and an optional **Debug-only** instant beta publish button.

This repository includes a turnkey GitHub Actions workflow at [`.github/workflows/release.yml`](.github/workflows/release.yml) that automatically builds and attaches:
1. `RelayDo-<tag>-release.apk` (R8 code-shrunk, resource-shrunk, signed)
2. `RelayDo-<tag>-debug.apk` (debug-signed, ready for immediate QA)
3. `SHA256SUMS.txt` (SHA-256 verification checksums)

and publishes them to **GitHub Releases** using [`RELEASE_NOTES.md`](RELEASE_NOTES.md).

### One-Time Signing Setup (5 Minutes)

1. **Generate your private Android upload keystore** (must use `-alias upload` to match `app/build.gradle.kts`):
   ```bash
   keytool -genkeypair -v -keystore my-upload-key.jks \
     -alias upload -keyalg RSA -keysize 2048 -validity 10000
   ```
   *(Never commit `my-upload-key.jks` — it is ignored by `.gitignore`.)*

2. **Register your Release SHA-1 & SHA-256 in Firebase Console** *(required for Google Sign-In on the Release APK)*:
   ```bash
   keytool -list -v -keystore my-upload-key.jks -alias upload
   ```
   Copy the **SHA-1** and **SHA-256** fingerprints into **Firebase Console → Project Settings → Your Android App (`com.aistudio.relaydo.k7m2xp`) → Add fingerprint**.

3. **Encode your keystore as Base64**:
   ```bash
   base64 -w 0 my-upload-key.jks > keystore.b64
   ```
   *(On macOS, use `base64 -i my-upload-key.jks | tr -d '\n' > keystore.b64`.)*

4. **Add 3 GitHub Repository Secrets** in **Settings → Secrets and variables → Actions → New repository secret**:
   - `KEYSTORE_BASE64`: Full single-line contents of `keystore.b64`
   - `STORE_PASSWORD`: Your keystore password
   - `KEY_PASSWORD`: Your `upload` key password

### Trigger the Public Beta Release (`v1.0.0-beta.1`)

- **Option A — Tag Push**:
  ```bash
  git tag v1.0.0-beta.1
  git push origin v1.0.0-beta.1
  ```
- **Option B — Manual Button**:
  Open **Actions → Build & Publish RelayDo Release → Run workflow**, keep `tag_name = v1.0.0-beta.1` and `prerelease = true`, and click **Run workflow**.

Tags containing `-beta`, `-alpha`, or `-rc` are automatically published as GitHub **Pre-releases**; stable tags like `v1.0.0` are published as the **Latest** release.
