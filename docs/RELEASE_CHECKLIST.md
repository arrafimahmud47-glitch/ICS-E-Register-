# E-Register — Pre-Release & Go-Live Checklist (`v1.5.0` / Build `5`)

Use this checklist to verify completed Phase 19–20 engineering deliverables and complete the remaining maintainer-side production deploy & Play signing steps.

## A. Code, Integration & Automated Verification (`PASSED` on `2026-12-17`)
- [x] Android unit & Robolectric tests pass (**92 / 92** across 13 suites — `:app:testDebugUnitTest`).
- [x] Web PWA unit, QA, CSP & config tests pass (**23 / 23** — `node --test web-pwa/tests/web_pwa.test.mjs`).
- [x] Firestore security rules emulator tests pass (**18 / 18** — `firebase emulators:exec --only firestore "node --test firestore.test.js"`).
- [x] Android release lint passes (**0 errors** — `:app:lintVitalRelease`).
- [x] Debug APK built & packaged (`apk/E-Register.apk`, `31,138,055` bytes; stale legacy APK removed).
- [x] Application identity (`E-Register`), `v1.5.0` (`Build 5`, `2026-12-17`), offline vs. online breakdown (`offline.html` + QA dashboards), `firebase.json`, and `netlify.toml` synchronized.
- [x] Final QA & Production Release Dashboard live in Android (`AdminSystemDashboardScreen` → `QA & Release` tab) and Web PWA (`Admin` view → `#qaReleaseDashboardCard`).

## B. Firebase / Netlify Live Deployment (`PENDING` — Maintainer CLI Required)
- [ ] Run `firebase login` and `firebase use gen-lang-client-0015012023`.
- [ ] Deploy Firestore rules, composite indexes, Storage rules, and Web Hosting:
  ```bash
  firebase deploy --only firestore:rules,firestore:indexes,storage,hosting
  ```
- [ ] *(Optional Netlify mirror)* Deploy `web-pwa/` using `netlify.toml` via `netlify deploy --prod`.
- [ ] Verify Firebase Auth Authorized Domains include `gen-lang-client-0015012023.web.app` and `gen-lang-client-0015012023.firebaseapp.com`.
- [ ] Enable Firebase App Check (Play Integrity for Android, reCAPTCHA for Web).
- [ ] *(Optional — Blaze Plan only)* Deploy `/functions/index.js` only if server-side scheduled backup manifests are desired.

## C. Android Play Store Release Signing (`PENDING` — Maintainer Keystore Required)
- [ ] Generate or load upload keystore (`my-upload-key.jks`) outside source control.
- [ ] Export `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD`.
- [ ] Register Release & Play App Signing SHA-1 / SHA-256 fingerprints in Firebase Console (`com.aistudio.icsregister.vnqrwt`).
- [ ] Run `./gradlew :app:bundleRelease :app:assembleRelease`.
- [ ] Perform physical-device smoke test (Google Sign-In, Mobile+Password, Smart AI Consent + Draft, Certificates + QR `verify.html`, PDF/XLSX export, Backup & Restore) and upload `app-release.aab` to Google Play Console Internal Testing track.
