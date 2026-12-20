# E-Register — Production Deployment Guide (`v1.5.0` / Build `5`)

## 1. Hosting & Backend Targets (Free-First Spark Architecture)
- **Firebase Project ID**: `gen-lang-client-0015012023`
- **Named Firestore Database**: `ai-studio-android-icsdigit-558aa356-c39c-471c-9b1e-6f76686f5ba8`
- **Firebase Hosting URL**: `https://gen-lang-client-0015012023.web.app` (config: `/firebase.json`, public dir: `web-pwa/`)
- **Alternative Static Hosting (Netlify)**: `/netlify.toml` (publishes `web-pwa/`, enforces matching HSTS, strict CSP, `nosniff`, `SAMEORIGIN`, `no-cache` on `/sw.js` and `/verify.html`, and `/verify -> /verify.html` rewrite)
- **Security Rules & Composite Indexes**: `/firestore.rules`, `/firestore.indexes.json`, `/storage.rules`
- **Optional Scheduled Backend**: `/functions/index.js` *(optional Firebase Blaze plan; Android `ScheduledBackupJobService` runs 100% free on Spark)*

---

## 2. Current Pre-Deploy Verification Status (`2026-12-17`)

| Component | Status | Evidence / Next Step |
|-----------|--------|----------------------|
| `firestore.rules` | `PASSED` | **18 / 18** local Firebase Emulator rules tests passed |
| `firestore.indexes.json` | `PENDING` | Composite index definitions validated locally; deploy via Firebase CLI |
| `storage.rules` | `PENDING` | 25 MB + MIME allowlist validated locally; deploy via Firebase CLI |
| `web-pwa/` Bundle + SW v11 | `PASSED` | **23 / 23** automated Web PWA/QA/CSP tests passed |
| `firebase.json` & `netlify.toml` | `PASSED` | Strict CSP, HSTS, `no-cache` SW headers, and clean `/verify` routing configured |
| Live Hosting Deploy (`firebase deploy`) | `PENDING` | Requires maintainer `firebase login` / Netlify auth outside build container |
| `functions/index.js` | `NOT_APPLICABLE` *(Free-First)* / Optional | Only required if enabling Blaze-plan scheduled server backup manifests |

---

## 3. Environment & Security Configuration
- **No Secrets in Source Code**: All client Firebase config in `web-pwa/js/config.js` and `app/google-services.json` contains public Firebase Web/Android project identifiers only.
- **Third-Party Secrets / Signing**:
  - `.env.example` lists optional keys; set in **AI Studio Secrets** or CI environment variables — **never** commit `.env`, `my-upload-key.jks`, or passwords.
  - Android Release Signing reads `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` from process environment.
- **Security Headers Verified (`firebase.json` & `netlify.toml`)**:
  - `Strict-Transport-Security: max-age=31536000; includeSubDomains`
  - `Content-Security-Policy`: `default-src 'self'`, `object-src 'none'`, `base-uri 'self'`, explicit Google/Firebase domains, zero inline JS handlers (`onclick=` prohibited).
  - `X-Content-Type-Options: nosniff`, `X-Frame-Options: SAMEORIGIN`, `Referrer-Policy: strict-origin-when-cross-origin`.
  - `/sw.js` served `Cache-Control: no-cache, no-store, must-revalidate` so PWA updates activate reliably.

---

## 4. Pre-Deployment Verification Commands
Run all automated suites before any production deploy:

```bash
# 1. Web & PWA Logic, RBAC, Crypto, Quality Control, QA & Production Config Suite (23 tests)
node --test web-pwa/tests/web_pwa.test.mjs

# 2. Firestore Security Rules Emulator (18 tests)
firebase emulators:exec --only firestore "node --test firestore.test.js"

# 3. Android JVM/Robolectric Suite + Debug APK + Release Lint (92 tests + 0 lint errors)
JAVA_TOOL_OPTIONS="-Drobolectric.offline=true -Drobolectric.dependency.dir=/home/appuser/.m2/repository/org/robolectric/android-all-instrumented/16-robolectric-13921718-i7" ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintVitalRelease --no-configuration-cache
```

---

## 5. Production Deployment Steps (Maintainer Machine)

### Option A: Firebase Hosting + Firestore Rules/Indexes + Storage (Primary)
```bash
firebase login
firebase use gen-lang-client-0015012023
firebase deploy --only firestore:rules,firestore:indexes,storage,hosting
```

### Option B: Netlify Static Hosting (Secondary Mirror)
Connect the repository or run Netlify CLI (`netlify deploy --prod`); `netlify.toml` publishes `web-pwa/` automatically with matching headers and redirects.

### Post-Deploy Console Checklist
1. Verify **Firebase Authentication → Authorized Domains** includes `gen-lang-client-0015012023.web.app`, `gen-lang-client-0015012023.firebaseapp.com`, and any custom domain.
2. Register **App Check** tokens (Play Integrity for Android, reCAPTCHA for Web).
3. Verify live URLs: `https://gen-lang-client-0015012023.web.app/`, `/verify.html`, `/offline.html`, and PWA installability.

---

## 6. Rollback Plan
1. **Web / Hosting Rollback**: Use **Firebase Console → Hosting → Release History → Rollback** (or `firebase hosting:clone` from the previous release version), or Netlify **Deploys → Publish Deploy** to revert instantly.
2. **Database Rules Rollback**: Re-deploy the previous tagged git commit of `firestore.rules` / `storage.rules` via `firebase deploy --only firestore:rules,storage`.
3. **Workspace Data Recovery**: Every user restore creates a SHA-256 verified pre-restore `RECOVERY_POINT` snapshot allowing safe duplicate-free recovery without data loss.
