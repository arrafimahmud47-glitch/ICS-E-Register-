# E-Register — Android Release & Play Store Build Guide (`v1.5.0` / Build `5`)

- **Application Name**: `E-Register`
- **Application ID**: `com.aistudio.icsregister.vnqrwt`
- **Current Version**: `1.5.0` (`versionCode = 5`, Release Date `2026-12-17`)
- **Min Supported Version**: `1.0.0` (`MIN_SUPPORTED_BUILD = 1`)
- **Target SDK / Min SDK**: `36` / `24`
- **Permissions Declared**: `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA` (runtime requested, `camera` hardware `required="false"`). Zero broad storage permissions (`READ_MEDIA_*` / `READ_EXTERNAL_STORAGE`); uses Android Photo Picker / SAF.

---

## 1. Verified Build Status (`2026-12-17`)

| Artifact / Task | Status | Notes |
|-----------------|--------|-------|
| `:app:testDebugUnitTest` | `PASSED` | **92 / 92** tests pass across **13** JVM + Robolectric test suites |
| `:app:assembleDebug` | `PASSED` | Produces `apk/E-Register.apk` (`31,138,055` bytes, debug-signed) |
| `:app:lintVitalRelease` | `PASSED` | **0** fatal lint errors |
| `:app:assembleRelease` / `:app:bundleRelease` | `PENDING` | Release code compiles cleanly; Play release signing awaits `my-upload-key.jks` + `STORE_PASSWORD`/`KEY_PASSWORD` on maintainer machine |

---

## 2. Step-by-Step Production Signing & Play Bundle Build

### Step 1: Generate an Upload Keystore (Once Only)
Store this file **outside** your Git repository and keep a secure offline backup.

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 \
  -validity 10000
```

### Step 2: Provide Signing Environment Variables
`app/build.gradle.kts` reads these automatically without committing secrets:
- `KEYSTORE_PATH` (defaults to `${rootDir}/my-upload-key.jks`)
- `STORE_PASSWORD`
- `KEY_PASSWORD`

```bash
export KEYSTORE_PATH="$HOME/keystores/my-upload-key.jks"
export STORE_PASSWORD="<your_store_password>"
export KEY_PASSWORD="<your_key_password>"
```

### Step 3: Register Release Fingerprints in Firebase Console
Print the SHA-1 and SHA-256 of your upload key (and Play App Signing key after enabling Play App Signing):

```bash
keytool -list -v -keystore "$KEYSTORE_PATH" -alias upload
```

Add both fingerprints in **Firebase Console → Project Settings → Your Android App (`com.aistudio.icsregister.vnqrwt`)** so Google Sign-In and App Check (Play Integrity) work on production installs.

### Step 4: Build Signed Play App Bundle (`.aab`) & Release APK
```bash
# 1. Verify all JVM/Robolectric tests & Release Lint first
./gradlew :app:testDebugUnitTest :app:lintVitalRelease

# 2. Build Google Play App Bundle (.aab) and signed Release APK
./gradlew :app:bundleRelease :app:assembleRelease
```

Outputs:
- Play Bundle: `app/build/outputs/bundle/release/app-release.aab`
- Release APK: `app/build/outputs/apk/release/app-release.apk`

---

## 3. Google Play Policy & Pre-Upload Checks
- App name (`E-Register`, 10 chars) is concise (< 30 chars) with no emojis or promotional buzzwords.
- No dynamic code loading, no broad storage permissions, and `usesCleartextTraffic="false"` is enforced.
- In Play Console Data Safety, declare masked phone identifier / hash, optional Google profile email/name, user-entered administrative records, and in-app self-service account deletion (`Settings / Auth` & Web profile panel).
