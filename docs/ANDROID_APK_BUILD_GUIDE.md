# Android APK & Play Store Release Build Guide

## 1. Debug APK (Direct Installation / QA Testing)
Run Gradle inside the workspace root (do not use `gradlew`):

```bash
gradle :app:assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk apk/ICS-Digital-Register.apk
```
- **Application ID**: `com.aistudio.icsregister.vnqrwt`
- **Min SDK**: `24` (Android 7.0) | **Target/Compile SDK**: `36`
- **Permissions Used**: `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA` (runtime only when scanning documents). Zero prohibited external storage permissions (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_*` omitted; Photo Picker & SAF used).

## 2. Release Signing & Google Play Bundle (`.aab`)
Release credentials are injected exclusively via environment variables in `app/build.gradle.kts` (`signingConfigs.release`). Never commit `.jks` keystores or passwords into source control.

### Step 1: Generate an Upload Keystore (First Time Only)
```bash
keytool -genkeypair -v -keystore ~/ics-upload-key.jks \
  -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

### Step 2: Export Environment Variables & Build Release AAB / APK
```bash
export KEYSTORE_PATH="$HOME/ics-upload-key.jks"
export STORE_PASSWORD="<your-keystore-password>"
export KEY_PASSWORD="<your-key-password>"

gradle :app:bundleRelease
# Output: app/build/outputs/bundle/release/app-release.aab

gradle :app:assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

### Step 3: Register Release SHA-1 & SHA-256 in Firebase Console
1. Upload your `.aab` to Google Play Console (Internal Testing track).
2. Copy the **App signing key certificate** SHA-1 and SHA-256 from Play Console → *App Integrity*.
3. Add both SHA fingerprints in **Firebase Console → Project Settings → Android app (`com.aistudio.icsregister.vnqrwt`)**.
4. Re-download `app/google-services.json` if OAuth clients updated, then validate Google Sign-In (`CredentialManager`) on Internal Testing.
