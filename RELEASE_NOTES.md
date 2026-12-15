# RelayDo `v1.0.0-beta.1` — Public Beta Release Notes

Welcome to the first public beta release of **RelayDo**, a real-time collaborative task & accountability Android app built with **Kotlin**, **Jetpack Compose**, **Firebase Firestore**, and a dual **Material 3 Expressive + MIUI/HyperOS** design engine featuring live backdrop-refracting **AGSL Liquid Glass**.

---

## Highlights

- **Teams Made Effortless (Duos & Squads)**: Create 2-person **Duos** or multi-member **Squads** (up to 20 members), share clickable HTTPS invite links (`https://relaydo.app/join/<CODE>`), revoke or rotate invite codes anytime, and view per-member join dates plus live team activity pulse.
- **Full Per-Task Chronological Event Timeline**: Every task action (`CREATED`, `OPENED`, `NUDGED`, `RESCHEDULE_PROPOSED`, `RESCHEDULE_APPROVED`, `RESCHEDULE_DECLINED`, `REASSIGNED`, `COMPLETED`, `REFUSED`, `SOFT_DELETED`) is recorded atomically with exact server timestamps in an immutable audit trail.
- **Soft-Delete Archival & Complete History**: Deleting a task removes it from active **Inbox** / **Sent** feeds and cancels overdue alarms immediately while preserving the full task record and timeline in **Task History** and **Live Activity**.
- **Personal & Team Analytics**: Track your active completion streak, best streak, on-time completion rate, and average response time right inside your **Profile** sheet, alongside live team task counters.
- **3-Tier Real-Time & Persistent Overdue Notifications**: Instant lockscreen alerts via Always-On Live Sync, custom repeating overdue alarms configured per task, importance-badged status bar icons, and opt-in **WorkManager** incomplete-task check-ins (4h–12h).
- **Dual Theme Engine & Live AGSL Liquid Glass**: Switch live between **Material 3 Expressive** and **MIUI / HyperOS** styles with 4 theme modes (Auto / Light / Dark / pure AMOLED), 9 Material color styles, Android 12+ dynamic wallpaper color, configurable card shapes/borders/density, and real Android 13+ AGSL backdrop refraction.
- **Adaptive Layouts, 3-Slide Landing & On-Demand Walkthrough**: Automatically adapts between phones (`Compact`) and tablets/foldables (`Medium` / `Expanded`) with Material 3 `TooltipBox` compact actions, `NavigationRail`, a 3-slide theme-illustrated sign-in showcase, and an on-demand 4-step walkthrough guide in **Profile** and **Settings**.

---

## What's Included in This Release

### 1. Collaborative Delegation & Team Accountability
- **Single-Assignee Clarity**: Delegate tasks to another teammate with **Importance** (`Urgent`, `High`, `Medium`, `Low`), **Category** (`Productivity`, `Chores`, `Errands`, `Fitness`, `Study`, `Personal`), **Cadence** (`Once`, `Daily`, `Weekly`), **Due Date & Time**, **Quiet vs Immediate Delivery**, and optional **Allow Refuse / Suggest New Time**.
- **Solo-Team Guard**: Prevents assigning tasks until at least one teammate joins your team (enforced in both UI and Firestore Security Rules).
- **Left-Team Safety**: Leaving a team (or deleting one) automatically marks orphaned tasks as **Left Team**, stops overdue reminders, disables active controls, and lets users archive/clean them safely.
- **Clickable Invite Links**: Sharing a team sends a clickable `https://relaydo.app/join/<CODE>` URL that opens directly into the Join Team sheet (with fallback support for `relaydo://join/<CODE>` and raw 6-character codes).

### 2. Cloud Firestore Architecture & Offline Speed
- **6-Collection Zero-Trust Schema**: Owner-isolated `/users/{uid}`, `/groups/{groupId}`, anti-scraping `/invites/{inviteCode}`, `/tasks/{taskId}`, immutable `/tasks/{taskId}/events/{eventId}` timeline subcollections, and recipient-scoped `/activity/{eventId}` alerts with server `readAt` receipts.
- **Atomic Multi-Document Batches**: Every action updates task state, appends a timeline event, dispatches teammate notifications, increments team counters, and updates your personal stats in a single atomic commit.
- **100 MB Persistent Disk Cache**: Tasks, timelines, teams, and analytics open instantaneously even offline or on slow mobile connections.

### 3. Notifications & Reminders
- **Always-On Live Sync (`RelayDoLiveSyncService`)**: Keeps real-time Firestore listeners active for instant lockscreen delivery of new assignments, completions, refusals, reschedule proposals, manual nudges, reassignments, team joins/leaves, and assigner deletions.
- **Custom Persistent Overdue Alarms**: Assigners choose repeating nudge intervals (`1–1440` minutes) and custom overdue notes that continue until the task is resolved.
- **Opt-In WorkManager Check-Ins**: Configurable 4h / 6h / 8h / 10h / 12h reminders when active tasks remain unfinished.
- **Importance Status Bar Icons**: Distinct monochrome status-bar vector icons for Urgent, High, Medium, and Low priority alerts.

### 4. Visual Polish & Customization
- **Dual Engine**: Material 3 Expressive and MIUI / HyperOS modes.
- **Color & Typography**: Space Grotesk, Inter, and JetBrains Mono (tabular numerals), 9 Material color styles, Color Spec (`2025` / `2021`), AMOLED black mode, Interface Scale (`85%–115%`), and Text Size (`80%–120%`).
- **Live Backdrop-Refracting Liquid Glass**: Polynomial smooth-min (`smin`) droplet blending, Fresnel highlights, and adjustable Glass Refraction Depth (`40%–140%`) on Android 13+, with a frosted glass fallback on Android 8–12.
- **Theme-Adaptive Procedural Vector Illustrations**: Empty-state scenes recolor dynamically with your active palette and can be toggled on/off in Settings.

---

## Download Guide — Which APK Should I Install?

Both APKs are attached to this GitHub Release alongside `SHA256SUMS.txt`:

| Artifact | Best For | Build Details |
| :--- | :--- | :--- |
| **`RelayDo-v1.0.0-beta.1-release.apk`** | **Daily Use & Public Beta Testers** | R8 code-shrunk & resource-shrunk, optimized startup, signed with the release upload certificate. |
| **`RelayDo-v1.0.0-beta.1-debug.apk`** | **QA, Developers & Instant Testing** | Signed with the repository debug certificate (pre-registered with the project's Firebase debug SHA-1/SHA-256), includes debuggable symbols for Logcat diagnostics. |
| **`SHA256SUMS.txt`** | **Integrity Verification** | Verify downloads with `sha256sum -c SHA256SUMS.txt` before installing. |

> **Note for Self-Hosters & Release Signers**: Google Sign-In via Jetpack Credential Manager requires the signing certificate's **SHA-1** and **SHA-256** fingerprints to be registered in your Firebase project's Android app settings. If you sign the Release APK with a new upload keystore, register its SHA-1 and SHA-256 in Firebase Console before distributing.

---

## System Requirements & Permissions

- **Minimum Android Version**: Android 7.0 Nougat (`API 24`)
- **Target Android Version**: Android 16 (`API 36`)
- **Live AGSL Liquid Glass**: Android 13+ (`API 33+`); clean frosted fallback on older versions.
- **Permissions Used**:
  - `INTERNET` — Real-time Cloud Firestore sync and Google Sign-In.
  - `POST_NOTIFICATIONS` — Task assignments, completions, nudges, and overdue reminders (requested at runtime on Android 13+).
  - `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_DATA_SYNC` — Optional Always-On Live Sync for instant lockscreen alerts.
  - `RECEIVE_BOOT_COMPLETED` & `WAKE_LOCK` — Restoring scheduled overdue alarms and live sync after a device reboot.

---

## Known Beta Notes (`v1.0.0-beta.1`)

- This is the initial public beta release (`versionCode 1`, `versionName 1.0.0-beta.1`).
- HTTPS deep links (`https://relaydo.app/join/<CODE>`) open directly into RelayDo when opened from apps supporting Android link handling; you can also paste any invite link or 6-character code directly into **Join Team**.
- Release APK and Debug APK use different signing keys — uninstall one before installing the other on the same device.
