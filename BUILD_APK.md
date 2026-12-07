# Building Android Debug & Signed Release APKs (`BUILD_APK.md`)

`android-studio/` includes Gradle wrapper scripts (`gradlew`, `gradlew.bat`) and `gradle/wrapper/gradle-wrapper.jar` configured for Gradle `8.9`, AGP `8.7.2`, Kotlin `2.0.21`, KSP `2.0.21-1.0.27`, and Compile/Target SDK `35`.

## Debug APK (Android Studio)
1. Open the `android-studio/` folder in **Android Studio**.
2. Wait for **Gradle Sync** to finish.
3. Select **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
4. Locate the generated APK at `android-studio/app/build/outputs/apk/debug/app-debug.apk`.

## Debug APK (Command Line)
On macOS/Linux:
```bash
cd android-studio
./gradlew assembleDebug
```
On Windows PowerShell:
```powershell
cd android-studio
.\gradlew.bat assembleDebug
```
Run JVM unit tests (`RpgEngineTest`) via:
```bash
./gradlew testDebugUnitTest
```

## Signed Release APK
1. Generate a release keystore (never commit `.jks` keystores or passwords):
   ```bash
   keytool -genkey -v -keystore arise-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias arise
   ```
2. In Android Studio, select **Build -> Generate Signed Bundle / APK -> APK**.
3. Choose `arise-release.jks`, select the `release` build variant (R8 minification and resource shrinking enabled), and sign.
4. Output: `android-studio/app/build/outputs/apk/release/app-release.apk`.

## Physical Phone HTTPS Endpoint Setup
- Never embed AI provider keys in the APK.
- Set `ARISE_API_BASE_URL` in `android-studio/app/build.gradle.kts` or configure your deployed `https://` backend URL live inside the app via **Settings -> Backend Server URL** or **AI Control Center -> HTTPS Server Endpoint**.
- Cleartext HTTP is blocked by `network_security_config.xml` and `AriseApiClient`.
