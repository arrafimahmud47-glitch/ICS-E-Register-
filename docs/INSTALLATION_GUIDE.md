# ICS Digital Register — Installation Guide (Phase 15 / v1.2.0)

## Option A: Install Android APK (Testing & Direct Sideload)
- **Debug Artifact**: `apk/ICS-Digital-Register.apk` (`33,333,993` bytes, version `1.2.0`, `versionCode = 2`, signed with `debug.keystore`).
- **Minimum Android Version**: Android 7.0 (API 24) or higher (Target SDK 36).
- **Play Store Production Builds**: Follow `/docs/ANDROID_RELEASE_GUIDE.md` to sign `.aab` / `.apk` with your `my-upload-key.jks` upload keystore.

### Steps to Install on Android
1. Copy `apk/ICS-Digital-Register.apk` to your Android device.
2. Tap the `.apk` file in your File Manager / Downloads app.
3. If prompted, allow **Install unknown apps** for that file manager.
4. Tap **Install**, open **ICS Register**, and sign in using **Mobile Number + Password** (or **Google Sign-In**).

---

## Option B: Install Web & PWA (`https://gen-lang-client-0015012023.web.app`)
> **Deployment Note (`NEEDS CONFIGURATION`)**: The `web-pwa/` bundle is verified locally (`19/19` tests pass), and live Hosting deployment must be executed by an authenticated project maintainer (`firebase login` -> `firebase deploy --only hosting,storage`).

1. Open `https://gen-lang-client-0015012023.web.app` in Chrome, Edge, or Safari.
2. **Android / Windows / macOS (Chrome / Edge)**:
   - Click the **Install App (PWA)** button in the top navigation bar or browser address bar.
   - The app installs to your Home Screen or Desktop with Service Worker shell caching (`sw.js`) and live Firestore sync.
3. **iPhone / iPad (Safari)**:
   - Tap **Share** → **Add to Home Screen**.
4. **Public QR Document Verification**:
   - Anyone can verify an issued document code at `/verify.html?code=<VER_CODE>` without logging in.
