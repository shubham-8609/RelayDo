# RelayDo — Step-by-Step Public GitHub Release Guide (Windows PC)

Follow these simple clicks to publish **`RelayDo v1.0.0-beta.1`** on GitHub with both the **Release APK (4.4 MB)** and **Debug APK**, with working Google Sign-In.

You only have to set up signing **once** — every future release after this is literally **1 click**.

---

## Choose Your Path

| Path | Best If... | Needs Anything Installed on Windows? |
| :--- | :--- | :--- |
| **Path A — 1-Click Browser Helper (Easiest)** | You haven't pushed to GitHub yet, or you don't mind setting the repo to Private for 2 minutes | **No** (100% in your web browser) |
| **Path B — 1-Click Windows PowerShell Script** | Your GitHub repository is **already Public** and you want to keep it Public | Only Java / Android Studio (auto-detected) |
| **Path C — Instant Debug-Only Beta** | You want to publish a working beta right this second and add the Release APK later | **No** (0 setup) |

---

## Path A: 1-Click Browser Setup (Recommended — Zero Installs)

### Step 1 — Push RelayDo from AI Studio to a Private GitHub Repo
1. In AI Studio's top-right menu, click **Save / Export → Push to GitHub**.
2. Create a new repository (for example `RelayDo`) and set visibility to **Private** for now (you will switch it to **Public** in Step 5!).
3. Push the code to GitHub.

### Step 2 — Run the 1-Click Keystore & SHA Helper in GitHub
1. Open your new repository on GitHub.
2. Click the **Actions** tab at the top.
3. On the left sidebar, click **1-Click Generate Release Keystore & SHA Keys**.
4. Click the **Run workflow** dropdown button on the right → click the green **Run workflow** button.
5. Wait ~20 seconds for the green checkmark, then click the finished workflow run.
6. Scroll down to **Artifacts** and click **`relaydo-signing-kit`** to download the ZIP file to your Windows PC. Extract it to a private folder (like `Documents\RelayDo-Signing-Keys`).

> **Why Private first?** GitHub Actions artifacts on public repos can be downloaded by anyone. Keeping the repo Private until Step 5 ensures only you can download your private signing key.

### Step 3 — Paste the 3 Secrets into GitHub (Takes 1 Minute)
1. In your GitHub repo, click **Settings** (top tab) → left sidebar **Secrets and variables** → **Actions**.
2. Click the green **New repository secret** button and add these **3 secrets** one by one:
   - **Secret 1**
     - **Name**: `STORE_PASSWORD`
     - **Secret**: Copy the value from `GITHUB_SECRETS_TO_PASTE.txt`
     - Click **Add secret**
   - **Secret 2**
     - **Name**: `KEY_PASSWORD`
     - **Secret**: Copy the value from `GITHUB_SECRETS_TO_PASTE.txt`
     - Click **Add secret**
   - **Secret 3**
     - **Name**: `KEYSTORE_BASE64`
     - **Secret**: Open `KEYSTORE_BASE64.txt` in Notepad, press **Ctrl + A**, then **Ctrl + C**, and paste it into the Secret box.
     - Click **Add secret**

### Step 4 — Register SHA-1 & SHA-256 in Firebase Console (For Google Sign-In)
1. Open your RelayDo Firebase Project Settings directly:
   👉 **[Open RelayDo Firebase Settings](https://console.firebase.google.com/project/gen-lang-client-0217980965/settings/general)**
2. Scroll down to **Your apps** and click the Android app **`com.aistudio.relaydo.k7m2xp`**.
3. Scroll to **SHA certificate fingerprints** and click **Add fingerprint**.
4. Copy the **SHA-1** from the GitHub Actions Job Summary (or `FIREBASE_SHA_FINGERPRINTS.txt`), paste it, and click **Save**.
5. Click **Add fingerprint** again, paste the **SHA-256**, and click **Save**.

### Step 5 — Delete the Temporary Artifact, Make Repo Public & Publish!
1. Go back to **Actions → 1-Click Generate Release Keystore & SHA Keys → [your run]** and click the **trash icon** next to `relaydo-signing-kit` to delete it from GitHub (you already saved your copy on your PC).
2. Make your repo public: **Settings → General → scroll to Danger Zone → Change visibility → Change to public**.
3. Click **Actions** → left sidebar **Build & Publish RelayDo Release**.
4. Click **Run workflow** → leave `tag_name` as `v1.0.0-beta.1` and `prerelease` checked → click the green **Run workflow** button!
5. After ~3 minutes, click **Releases** on the right side of your GitHub repo — **`RelayDo v1.0.0-beta.1`** is live with:
   - `RelayDo-v1.0.0-beta.1-release.apk` (4.4 MB, R8-optimized)
   - `RelayDo-v1.0.0-beta.1-debug.apk`
   - `SHA256SUMS.txt`
   - Full formatted Release Notes!

---

## Path B: 1-Click Windows PowerShell Script (If Repo Is Already Public)

If your GitHub repo is already **Public** and you want to generate the key locally on your Windows PC:

1. Download or clone your repo onto your Windows PC.
2. Open **PowerShell** inside the project folder and run:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\scripts\setup-release-signing.ps1
   ```
3. The script automatically:
   - Saves your private keystore safely outside the repo at `C:\Users\<You>\RelayDo-Signing-Keys\my-upload-key.jks`
   - **Copies `KEYSTORE_BASE64` straight to your Windows clipboard** (just press **Ctrl + V** in GitHub!)
   - Prints `STORE_PASSWORD`, `KEY_PASSWORD`, **SHA-1**, and **SHA-256** (and saves them in `SECRETS_AND_FIREBASE_STEPS.txt`)
4. Complete **Step 3** (paste 3 GitHub Secrets), **Step 4** (paste SHA-1 & SHA-256 in Firebase Console), and **Step 5** (click **Run workflow** on **Build & Publish RelayDo Release**).

---

## Path C: Instant Debug-Only Beta (0 Signing Setup)

Want to publish a working GitHub Release right now before setting up a release keystore?
1. Push the project to GitHub.
2. Open **Actions → Build & Publish RelayDo Release → Run workflow**.
3. Check the box **`Debug APK only`** and click **Run workflow**.
4. GitHub immediately publishes **`RelayDo v1.0.0-beta.1`** with `RelayDo-v1.0.0-beta.1-debug.apk` (whose debug certificate is already registered in Firebase so Google Sign-In works immediately!).
