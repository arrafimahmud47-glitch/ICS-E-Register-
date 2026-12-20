# ICS Digital Register — Known Issues & Configuration Limitations (Phase 15)

- **Version**: `1.2.0` (`versionCode = 2`)
- **Last Verified**: 2026-12-11

This document candidly records items marked `NEEDS CONFIGURATION`, `TESTED WITH ISSUES`, or architectural boundaries observed during Phase 15 verification. No issues are hidden or glossed over.

---

## 1. Release Signing Keystore Missing in Build Container (`NEEDS CONFIGURATION`)
- **Observation**: `:app:lintVitalRelease` passes with 0 errors and `:app:assembleDebug` succeeds (`apk/ICS-Digital-Register.apk`, 33,333,993 bytes), but `:app:packageRelease` fails in this environment because `my-upload-key.jks` and `KEYSTORE_PATH` / `STORE_PASSWORD` / `KEY_PASSWORD` are not present.
- **Impact**: Cannot publish directly to Google Play Store from this container without supplying a maintainer upload keystore.
- **Resolution**: Follow `/docs/ANDROID_RELEASE_GUIDE.md` to supply `my-upload-key.jks` and build `:app:bundleRelease` locally or in a secured CI pipeline.

## 2. Firebase Hosting, Storage & Indexes Require Maintainer Auth (`NEEDS CONFIGURATION`)
- **Observation**: Running `firebase projects:list` in the sandbox container fails due to unauthenticated CLI session. `firestore.rules` was deployed via platform RPC tooling, whereas live Firebase Hosting (`web-pwa/` -> `https://gen-lang-client-0015012023.web.app`), Cloud Storage (`storage.rules`), and `firestore.indexes.json` have not been pushed from this container.
- **Impact**: The public website URL may not reflect the latest Phase 14/15 `web-pwa/` updates until a maintainer runs `firebase deploy --only firestore:indexes,storage,hosting`.

## 3. Live SMS OTP Delivery (`NEEDS CONFIGURATION`)
- **Observation**: OTP rate-limiting, 60-second cooldown, 300-second expiry, and provider abstractions are implemented and tested (`Phase11PhoneAuthAndIdentityTest`, `Phase15UatCertificationTest`), while **Mobile Number + Password** was established as the primary zero-cost auth path at user request.
- **Impact**: Real SMS OTP delivery requires configuring Firebase Phone Authentication (and Blaze SMS quota beyond Spark daily free SMS limits) plus Play Integrity / SHA fingerprints in Firebase Console.

## 4. Scheduled Cloud Functions Require Firebase Blaze Plan (`NEEDS CONFIGURATION`)
- **Observation**: `/functions/index.js` contains `scheduledDailyBackupManifest`, `scheduledWeeklyBackupAudit`, and `scheduledMonthlyRetentionSweep`, which depend on `firebase-functions/v2/scheduler`.
- **Impact**: Google Cloud Scheduler / Cloud Build require upgrading from Spark (Free) to Blaze (Pay-as-you-go). Android's local `ScheduledBackupJobService` (`JobScheduler`) runs completely free (`$0/mo`) without Cloud Functions.

## 5. Immutable Financial & Audit Logs During Account Deletion (`BY DESIGN`)
- **Observation**: `firestore.rules` enforces `allow delete: if false;` on `financial_transactions` and `allow update, delete: if false;` on `audit_logs`.
- **Impact**: When a user executes Cloud Account Deletion on Web/Android, authentication credentials, profile, `phone_links`, `public_verifications`, and 15+ user subcollections are deleted, whereas immutable financial ledger entries and audit trail entries remain locked in Firestore rather than being erased.

## 6. No Automated Emulator / Browser E2E Runtime in Sandbox (`CONTAINER LIMITATION`)
- **Observation**: Automated verification covers **73** Android JVM/Robolectric tests, **19** Web/PWA Node ESM tests, and **15** Firestore Security Rules Emulator tests. Physical device ADB tests and live browser OAuth popups cannot run inside this headless container.
- **Mitigation**: Execute the 5-minute physical device & live browser smoke test listed in `/docs/RELEASE_CHECKLIST.md` after deployment.
