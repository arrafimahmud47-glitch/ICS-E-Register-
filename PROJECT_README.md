# E-Register — ই-রেজিস্টার (`v1.5.0` / Build `5`)

**E-Register** is a Free-First, bilingual (**Bengali & English**) administrative ledger, notebook, configurable reporting engine, Smart AI assistant, Smart Certificate & QR verification platform spanning a **Native Android App (Jetpack Compose / Kotlin)** and an **Installable Web App / PWA** synchronized via **Firebase Firestore**.

---

## Core Integrated Modules (Phases 1–20)
- **100% Free-First Policy**: Zero paywalls, zero locked templates, zero mandatory subscriptions. Paid SMS OTP is intentionally disabled (`NOT_APPLICABLE`) and replaced with free PBKDF2-HMAC-SHA256 Mobile+Password auth and Google Sign-In.
- **Unified Branding & Themes**: Deep Royal Blue (`#0C3468`), Clean White, and Forest Green (`#157F4D`) across Android Material 3, adaptive launcher icons, splash screen, Web PWA icons, and print/export outputs, with instant **Bengali (`bn`) / English (`en`)** and **Light / Dark** switching.
- **Dual Authentication & Session Security**: Google Sign-In (`CredentialManager` / Firebase Auth) + Mobile Number & Double-Confirmed Password (`PBKDF2-HMAC-SHA256`, 120,000 iterations, 5-attempt brute-force lockout, normalized `+880` & Bengali numeral support) + configurable idle/manual session lock.
- **Digital Notebook & General Administrative Registers**: Multi-design notebook templates, Library & Book Inventory (`copy-math` validation), Meetings & Attendance, General Activities, Administrative Travel Records, Decisions/Tasks, BDT Financial Ledger, and 14-field Custom Register Builder.
- **Configurable Reporting Engine & Quality Control**: Weekly, Monthly, Annual & Custom period reports with automatic budget/surplus/deficit arithmetic, configurable signatures, required field validation, duplicate-period blocking, cross-section checks, revision history, and 6-stage approval workflow.
- **Smart AI Assistant (Safe & PII-Guarded)**: Explicit Privacy Consent gate, PII redaction, workspace Q&A, language/spelling polishing, form completeness scan, PDF/Excel explanation, and user-confirmed `[SUGGESTED_DRAFT]` insertion (never auto-submits or auto-mutates records).
- **Smart Analytics & Exports**: Interactive Weekly/Monthly/Quarterly/Yearly Canvas & SVG charts, approval/revision/quality metrics (strictly aggregate — zero individual political/ideological profiling), native `.xlsx`/`.xls`, UTF-8 BOM `.csv`, and A4/A5 PDF export/print.
- **Smart Certificate Management & Public QR**: 9 categories, 18 default templates, zero Roll fields, monthly eligibility checker, multi-level approval/signature gate, post-issue customization studio preserving immutable core data, SHA-256 verification codes (`CERT_...`), and public lookup (`verify.html`).
- **Central Document Center, Notifications, Backup & Admin Console**: 9 document categories (25 MB cap, MIME/double-extension block), deduplicated Notification Center, sanitized JSON v3 backup & SHA-256 5-step merge restore (`RECOVERY_POINT` protected), 4-tier RBAC (`SUPER_ADMIN`, `ADMIN`, `EDITOR`, `VIEWER`), Security Rules Audit, Runtime Error Monitor, and **Final QA & Release Readiness Dashboard**.

## Key Identifiers & Build Artifacts
- **Application Name**: `E-Register`
- **Version / Build**: `1.5.0` (`versionCode = 5`, Release Date `2026-12-17`)
- **Android Application ID**: `com.aistudio.icsregister.vnqrwt` (`minSdk = 24`, `targetSdk = 36`)
- **Firebase Project**: `gen-lang-client-0015012023`
- **Firestore Named Database**: `ai-studio-android-icsdigit-558aa356-c39c-471c-9b1e-6f76686f5ba8`
- **Web PWA Hosting Targets**: `https://gen-lang-client-0015012023.web.app` (`firebase.json`) & Netlify (`netlify.toml` publishing `web-pwa/`)
- **Verified Debug APK**: `apk/E-Register.apk` (`31,138,055` bytes)

## Automated Verification Summary (133 / 133 Passed)
- **Android Unit & Robolectric Suite**: **92 / 92 PASSED** across 13 suites (`:app:testDebugUnitTest`).
- **Web PWA ESM Suite**: **23 / 23 PASSED** (`node --test web-pwa/tests/web_pwa.test.mjs`).
- **Firestore Security Rules Emulator**: **18 / 18 PASSED** (`firebase emulators:exec --only firestore "node --test firestore.test.js"`).
- **Android Release Lint & Debug Build**: `:app:lintVitalRelease` (**0 errors**) & `:app:assembleDebug` (**SUCCEEDED**).

## Documentation Index
See `/docs/` for user guides (`USER_GUIDE_EN.md`, `USER_GUIDE_BN.md`), `ADMIN_GUIDE.md`, `DATABASE_SCHEMA.md`, `SECURITY_AUDIT_REPORT.md`, `BACKUP_RECOVERY_GUIDE.md`, `DEPLOYMENT_GUIDE.md`, `ANDROID_RELEASE_GUIDE.md`, `RELEASE_CHECKLIST.md`, `UAT_TEST_REPORT.md`, `FINAL_PROJECT_REPORT.md`, and `PROJECT_HANDOVER.md`.
