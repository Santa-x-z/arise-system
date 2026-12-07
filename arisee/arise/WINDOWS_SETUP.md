# Windows Setup Guide for ARISE

## Prerequisites
1. **Node.js 22 LTS** (for running the backend server and PWA).
2. **Android Studio Ladybug (2024.2+) or newer** with Android SDK 35 and JDK 17.
3. **Git** (optional for repository management).

## 1. Run the ARISE Backend & PWA on Windows
Open PowerShell in the project root:
```powershell
npm install
Copy-Item .env.example .env
npm run dev
```
The server starts on `http://localhost:3000`.

## 2. Open the Native Android Project
1. Launch **Android Studio**.
2. Click **File -> Open** and select the `android-studio` directory inside this project.
3. Allow **Gradle Sync** to download dependencies.
4. Set `ARISE_API_BASE_URL` in `android-studio/app/build.gradle.kts` to your deployed HTTPS backend URL before building for a physical phone.
5. Connect an Android device with USB Debugging enabled and press **Run**.
