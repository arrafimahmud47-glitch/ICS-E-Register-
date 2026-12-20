# E-Register — Final Security Audit Report (`v1.5.0` / Phases 19–20)

- **Scope**: Android Client (`app/`), Web PWA (`web-pwa/`), Firestore Security Rules (`firestore.rules`), Storage Rules (`storage.rules`), Hosting Headers (`firebase.json` + `netlify.toml`), Optional Cloud Functions (`functions/index.js`).
- **Audit Date**: `2026-12-17`
- **Security Rules Emulator**: `18 / 18 PASSED`

---

## 1. Security Controls Verification Summary

| Control Domain | Implementation Details | Status |
|----------------|------------------------|--------|
| **Password Cryptography** | PBKDF2-HMAC-SHA256 (`120,000` iterations, random 16-byte per-user salt, constant-time hash comparison) on both Android (`LocalAccountVaultStore.kt`) and Web (`phone-auth.js`). Zero plaintext passwords stored or exported. | `PASSED` |
| **Brute-Force & Rate Limiting** | 5 consecutive failed logins trigger temporary lockout; `ActionRateLimiter` enforces sliding-window caps on AI queries, exports, backups, and security scans. Paid SMS OTP gateway disabled (`NOT_APPLICABLE`) under Free-First policy. | `PASSED` |
| **Phone Number Privacy** | Raw numbers normalized to E.164 (`+880` & Bengali numerals supported), stored as masked display string (`+88017****7766`) and SHA-256 lookup hash (`phoneHash`). `phone_links/{hash}` cleans up orphaned prior hashes cleanly. | `PASSED` |
| **Authorization & 4-Tier RBAC** | Client UI gates + independent backend `firestore.rules` enforcement. Non-`SUPER_ADMIN` users are blocked at DB layer from escalating `role` to `SUPER_ADMIN` (emulator test #15). Self-registration downgrades `SUPER_ADMIN` requests to `ADMIN`. | `PASSED` |
| **Database Security Rules** | Named DB (`ai-studio-android-icsdigit-558aa356-c39c-471c-9b1e-6f76686f5ba8`) enforces `request.auth != null && request.auth.uid == userId`. Blocks `signInAnonymously()`, enforces library copy balance, certificate approval gating & post-issue immutability, and append-only `audit_logs`, `certificate_audit_logs`, and `financial_transactions`. | `PASSED` |
| **Public Verification Scope** | `public_verifications` permits `allow get: if true;` and explicitly sets `allow list: if false;`, preventing enumeration of issued documents or certificates (`CERT_...`). | `PASSED` |
| **File Upload Validation & Storage** | Client + `storage.rules` enforce 25 MB max size, MIME allowlist (`pdf`, `jpg`, `jpeg`, `png`, `docx`, `xlsx`, `txt`), and double-extension blocking (e.g., `shell.php.jpg`). | `PASSED` |
| **Web Security Headers & XSS Defense** | Both `firebase.json` and `netlify.toml` enforce strict `Content-Security-Policy` (`object-src 'none'`, `base-uri 'self'`), `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: SAMEORIGIN`, `Referrer-Policy`, `Permissions-Policy`. External ES modules escape DOM output via `escHtml` and use zero inline `onclick=` handlers. | `PASSED` |
| **AI Privacy & Non-Mutation** | Smart AI Assistant requires explicit user privacy consent, runs PII redaction (`redactSensitiveText` / `AiSafetyContextBuilder`) before prompts, blocks Roll fields & political/ideological profiling, and requires manual user confirmation to insert `[SUGGESTED_DRAFT]`. | `PASSED` |
| **Service Worker Safety** | `web-pwa/sw.js` (`v11`) skips caching Firebase Auth, Firestore APIs, Cloud Storage APIs, non-GET requests, and query tokens. | `PASSED` |
| **Android Backup & Secret Hygiene** | `usesCleartextTraffic="false"`, `backup_rules.xml` & `data_extraction_rules.xml` exclude app-private vaults from Auto Backup (`0` lint errors on `:app:lintVitalRelease`). Zero hardcoded API keys, keystore passwords, or service-account tokens in source control. | `PASSED` |

---

## 2. Live Runtime Auditing & Monitoring (Admin Console)
- **Security Rules Audit Engine** (`SecurityRulesAuditEngine.kt` & `runSecurityRulesAudit` in `offline-sync.js`): Continuously audits 4-tier RBAC, idle timeout bounds, SHA-256 backup existence, PII redaction guard, and unresolved runtime error/storage quota status.
- **Runtime Error Monitor** (`AppHealthMonitor.kt` & `#runtimeErrorMonitorCard` in Web): Tracks redacted runtime warnings/errors and feeds `ReleaseReadinessEngine` / `buildReleaseQaSummary` so unresolved errors automatically fail the QA readiness check until resolved.

---

## 3. Residual Maintainer Actions
1. **Firebase App Check**: Register Play App Signing / Play Integrity (Android) and reCAPTCHA (Web) in Firebase App Check Console prior to production traffic.
2. **Release Keystore**: Keep `my-upload-key.jks` outside Git and supply via environment variables at release build time.
