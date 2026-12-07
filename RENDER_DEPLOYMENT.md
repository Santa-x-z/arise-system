# ARISE — Render Production Deployment Guide (Windows Beginner Guide)

This guide explains how to deploy the **ARISE** Node.js web service (Express backend + PWA frontend + encrypted AI vault) to **Render** over HTTPS with persistent storage, starting from a Windows PC.

---

## 1. Exact Render Settings Summary

Use these exact values when configuring your Render Web Service:

| Setting | Exact Value |
|---|---|
| **Runtime** | `Node` |
| **Build Command** | `npm install && npm run build` |
| **Start Command** | `npm start` |
| **Health Check Path** | `/api/health` |
| **Persistent Disk Mount Path** | `/var/data` |
| **Persistent Disk Size** | `1 GB` |

> **Important Note on Render Disks:** Render Persistent Disks require at least the **Starter** Web Service plan (Render's Free tier uses an ephemeral disk that resets on every deploy or sleep). Without a Persistent Disk, `vault.enc.json` (your Owner passcode hash and encrypted API keys) will be erased whenever Render restarts or redeploys the server.

---

## 2. Environment Variables (Render Dashboard -> Environment)

Set these environment variables in your Render Web Service **before** your first Owner setup:

| Variable | Required | Example Value | Notes |
|---|---|---|---|
| `NODE_ENV` | Yes | `production` | Enables production static serving, HSTS, and HTTPS enforcement. |
| `ARISE_VAULT_DIR` | Yes (with Persistent Disk) | `/var/data/arise-vault` | Points the encrypted vault to your Render Persistent Disk mount (`/var/data`). |
| `ARISE_VAULT_KEY` | Yes (Recommended) | *(64-char random hex string)* | Encrypts stored provider API keys using AES-256-GCM. |
| `ARISE_OWNER_PASSCODE` | Optional | *(your strong 8+ char passcode)* | If omitted, you set and hash your Owner passcode in the UI on first launch (stored in the persistent vault). |
| `ALLOWED_ORIGINS` | Optional | `https://your-service.onrender.com` | Leave blank unless another specific HTTPS frontend needs cross-origin access. |

> **CRITICAL WARNING ABOUT `ARISE_VAULT_KEY`:**
> Once you set `ARISE_VAULT_KEY` and save any provider API key (Gemini, Claude, or OpenAI), **NEVER change or delete `ARISE_VAULT_KEY`**. All stored API keys are encrypted with a key derived from `ARISE_VAULT_KEY`. Changing it later makes previously stored API keys undecryptable until you re-enter them.

### Generate a Secure `ARISE_VAULT_KEY` on Windows (PowerShell)
Open **PowerShell** on Windows and run:
```powershell
-join ((1..32) | ForEach-Object { "{0:x2}" -f (Get-Random -Maximum 256) })
```
Copy the generated 64-character hex string into Render as `ARISE_VAULT_KEY` (save a backup copy in your password manager).

---

## 3. Step-by-Step Deployment from Windows

### Step 1: Extract the Project on Windows
1. Download and unzip `ARISE-complete-project.zip` into a clean folder, such as `C:\Projects\ARISE`.
2. Verify that **never-committed secrets** (`.env`, `.arise-vault/`) are **not** inside the repository before pushing to GitHub (`.gitignore` already excludes them).

### Step 2: Push the Project to GitHub
Render deploys directly from a Git repository (GitHub or GitLab).
1. Install [Git for Windows](https://git-scm.com/download/win) (if not already installed).
2. Create a new **Private** repository on GitHub (e.g., `arise-system`).
3. Open PowerShell inside `C:\Projects\ARISE` and run:
   ```powershell
   git init
   git add .
   git commit -m "Prepare ARISE for Render production deployment"
   git branch -M main
   git remote add origin https://github.com/YOUR_USERNAME/arise-system.git
   git push -u origin main
   ```

### Step 3: Create the Web Service on Render
1. Sign in at [https://dashboard.render.com](https://dashboard.render.com).
2. Click **New +** -> **Web Service**.
3. Connect your GitHub account and select your `arise-system` repository.
4. Configure the service:
   - **Name**: `arise-system` (or any name you prefer)
   - **Language / Runtime**: `Node`
   - **Branch**: `main`
   - **Instance Type**: Select **Starter** (required for Persistent Disk support)
   - **Build Command**: `npm install && npm run build`
   - **Start Command**: `npm start`
5. Click **Advanced** -> set **Health Check Path** to `/api/health`.

### Step 4: Attach the Persistent Disk
1. In the same Render service settings (or under the **Disks** tab after creation), click **Add Disk**.
2. Set:
   - **Name**: `arise-vault`
   - **Mount Path**: `/var/data`
   - **Size**: `1 GB`
3. Save the disk configuration.

### Step 5: Add Environment Variables & Deploy
1. Open the **Environment** tab in Render.
2. Add:
   - `NODE_ENV` = `production`
   - `ARISE_VAULT_DIR` = `/var/data/arise-vault`
   - `ARISE_VAULT_KEY` = *(the 64-char random secret generated in PowerShell)*
   - *(Optional)* `ARISE_OWNER_PASSCODE` = *(your chosen Owner passcode, 6+ characters)*
3. Click **Save Changes** and trigger **Manual Deploy -> Deploy latest commit**.

---

## 4. Verify Your Live Render Deployment

1. Once Render shows **Live**, open your service URL:
   `https://<your-service>.onrender.com/api/health`
   Verify it returns:
   - `"status": "ok"`
   - `"environment": "production"`
   - `"vaultReady": true`
   - `"persistentVaultConfigured": true`
   - `"vaultKeyConfigured": true`
2. Open `https://<your-service>.onrender.com` in your browser (HTTPS is enforced automatically).
3. Go to **AI Control Center**:
   - Claim or log in with your **Owner passcode**.
   - Add your Gemini, Claude, or OpenAI API key (stored encrypted on `/var/data/arise-vault/vault.enc.json`, never sent back to clients).
   - Click **Discover Models** and **Test Connection**.
4. Test persistence across restarts:
   - In Render Dashboard, click **Manual Deploy -> Clear build cache & deploy** or restart the service.
   - Log back in with the same Owner passcode — your encrypted API keys remain intact.

---

## 5. Connecting the Native Android APK to Render

1. Open `android-studio/app/build.gradle.kts` in Android Studio on Windows.
2. Set `ARISE_API_BASE_URL` to your Render HTTPS URL (e.g., `"https://arise-system.onrender.com"`), or enter it directly inside the Android app's **AI Control Center** / **Settings** server endpoint field.
3. Build your debug or release APK (see `BUILD_APK.md`). No provider API keys are ever bundled inside the Android APK.
