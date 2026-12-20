# E-Register — Full System Integration & UAT Report (`v1.5.0` / Phases 19–20)

- **Version Tested**: `1.5.0` (`versionCode = 5`, Release Date `2026-12-17`)
- **Test Environments**:
  1. Android JVM + Robolectric SDK 36 (`./gradlew :app:testDebugUnitTest`)
  2. Web / PWA Node.js ESM Runner (`node --test web-pwa/tests/web_pwa.test.mjs`)
  3. Local Firebase Firestore Security Rules Emulator (`firebase emulators:exec --only firestore "node --test firestore.test.js"`)
  4. Android Release Lint & Debug Packaging (`./gradlew :app:lintVitalRelease :app:assembleDebug`)
- **Overall Automated Result**: **133 / 133 PASSED** (`92` Android + `23` Web PWA + `18` Firestore Emulator; `0` failures, `0` skipped)

---

## 1. End-to-End Integration & UAT Matrix

| ID | Test Area & Verified Scenarios | Evidence / Test Reference | Status |
|----|--------------------------------|---------------------------|--------|
| **UAT-01** | **Account Registration & Mobile+Password** — Double password confirmation, `+880`/Bengali digit normalization, PBKDF2-HMAC-SHA256, 5-failure lockout, public `SUPER_ADMIN` downgrade | `Phase11PhoneAuthAndIdentityTest`, `Phase15UatCertificationTest`, `web_pwa.test.mjs` (#13, #14, #17, #19) | `PASSED` |
| **UAT-02** | **Paid SMS OTP Policy Verification** — Paid SMS gateway cleanly disabled under Free-First policy; free Mobile+Password & Google Sign-In verified | `ReleaseReadinessEngine`, `web_pwa.test.mjs` (#23), `Phase19And20ReleaseQaTest` | `NOT_APPLICABLE` |
| **UAT-03** | **Google Sign-In & Phone Linking (`phone_links`)** — Ownership validation, orphan `prevPhoneHash` cleanup, duplicate phone hash denial | `firestore.test.js` (#13), `web_pwa.test.mjs` (#19) | `PASSED` |
| **UAT-04** | **4-Tier RBAC & Privilege Escalation Block** — `SUPER_ADMIN`, `ADMIN`, `EDITOR`, `VIEWER` boundaries enforced in UI & Firestore rules | `Phase8To10AdminRbacAndQaTest`, `firestore.test.js` (#12, #15), `web_pwa.test.mjs` (#11) | `PASSED` |
| **UAT-05** | **Notebook, Library Inventory & Custom Registers** — Library copy-count invariants (`available + issued + damaged <= total`), 14-field custom register schemas, financial correction notes | `Phase16ERegisterUpgradeTest`, `firestore.test.js` (#16), `web_pwa.test.mjs` (#6, #20) | `PASSED` |
| **UAT-06** | **Reporting Engine, Financial Validation & Quality Control** — Weekly/Monthly/Annual/Custom periods, budget/surplus/deficit math, required fields, duplicate period block, cross-section warnings | `Phase16ERegisterUpgradeTest`, `Phase18AnalyticsQualitySecurityTest`, `web_pwa.test.mjs` (#20, #22) | `PASSED` |
| **UAT-07** | **Smart AI Assistant (Consent, PII Guard & Non-Mutation)** — Consent toggle gating send button, PII stripping, form scan, `[SUGGESTED_DRAFT]` manual confirmation | `Phase17AiAndCertificateTest`, `firestore.test.js` (#17), `web_pwa.test.mjs` (#21) | `PASSED` |
| **UAT-08** | **Smart Certificates, Approvals, Studio & Public QR** — 9 categories, 18 templates, zero Roll fields, monthly eligibility, signature gate, immutable issued core, `CERT_...` QR verification | `Phase17AiAndCertificateTest`, `firestore.test.js` (#17), `web_pwa.test.mjs` (#21) | `PASSED` |
| **UAT-09** | **Smart Analytics, Interactive Charts & Exports** — Weekly/Monthly/Quarterly/Yearly aggregations, OOXML `.xlsx`, UTF-8 BOM `.csv`, Excel XML, A4/A5 PDF generation | `Phase18AnalyticsQualitySecurityTest`, `web_pwa.test.mjs` (#12, #22) | `PASSED` |
| **UAT-10** | **Document Center, 25 MB Guard & 500-Record Search** — MIME/extension/double-ext blocking, workspace isolation, 500-record search latency (<50 ms) | `Phase14PerfSecurityStressTest`, `web_pwa.test.mjs` (#3, #4, #18), `firestore.test.js` (#11) | `PASSED` |
| **UAT-11** | **Notifications, Security Audit & Runtime Monitoring** — Unread deduplication (`CERTIFICATE`, `WORKFLOW`, etc.), `ActionRateLimiter`, PII log redaction, Security Audit score, error escalation | `Phase18AnalyticsQualitySecurityTest`, `Phase19And20ReleaseQaTest`, `firestore.test.js` (#18), `web_pwa.test.mjs` (#22, #23) | `PASSED` |
| **UAT-12** | **Backup, Retention Invariant & 5-Step Restore** — Sanitized JSON v3 (`E-Register` + legacy compat), SHA-256/`ownerUid` verification, pre-restore `RECOVERY_POINT` protection, account export/delete | `Phase12And13BrandBackupTest`, `Phase16ERegisterUpgradeTest`, `firestore.test.js` (#14), `web_pwa.test.mjs` (#16, #20) | `PASSED` |
| **UAT-13** | **Production Hosting Configs & QA Dashboard** — `firebase.json` + `netlify.toml` CSP/HSTS/routing, SW `v11` exclusions, offline/online capability list, Android + Web QA & Release Dashboards | `Phase19And20ReleaseQaTest`, `web_pwa.test.mjs` (#1, #2, #10, #23) | `PASSED` |
| **UAT-14** | **Live Hosting CLI Deploy & Play Release `.aab` Signing** — Requires maintainer Firebase CLI auth + external upload keystore (`my-upload-key.jks`) | Maintainer machine steps in `DEPLOYMENT_GUIDE.md` & `ANDROID_RELEASE_GUIDE.md` | `PENDING` |

---

## 2. Suite Execution Summary (`2026-12-17`)
- **Android Unit & Robolectric (`:app:testDebugUnitTest`)**: **92 / 92 passed** across 13 suites (`ExampleRobolectricTest` 2, `ExampleUnitTest` 4, `Phase3` 12, `Phase4` 10, `Phase5` 11, `Phase6And7` 6, `Phase8To10` 5, `Phase11` 6, `Phase12And13` 9, `Phase14` 5, `Phase15` 3, `Phase16` 7, `Phase17` 7, `Phase18` 3, `Phase19And20` 2 — total `92`).
- **Web PWA ESM Suite (`web-pwa/tests/web_pwa.test.mjs`)**: **23 / 23 passed** (`0` failed).
- **Firestore Security Rules Emulator (`firestore.test.js`)**: **18 / 18 passed** (`0` failed).
- **Android Lint & APK**: `:app:lintVitalRelease` (**0 errors**), `:app:assembleDebug` (**31,138,055 bytes** at `apk/E-Register.apk`).
