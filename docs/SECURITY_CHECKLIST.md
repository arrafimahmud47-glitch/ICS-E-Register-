# Security & Google Play Compliance Checklist

## 1. Authentication & Authorization
- [x] Exclusive Google Sign-In (`CredentialManager` on Android, Google OAuth on Web). Zero anonymous sign-in.
- [x] Fail-closed `firestore.rules` and `storage.rules` (`allow read, write: if false` default deny).
- [x] 4-tier RBAC (`SUPER_ADMIN`, `ADMIN`, `EDITOR`, `VIEWER`) enforced in Kotlin domain, Web PWA helpers, Settings UI, and Firestore validation rules.
- [x] Every role change appends an immutable `ROLE_CHANGE` audit entry in `audit_logs`.

## 2. Data Integrity & Auditability
- [x] `audit_logs` collection forbids client updates and deletes (`allow update, delete: if false`).
- [x] `financial_transactions` enforces append-only numeric ledger protection (`amountPaisa`, `txType`, `txDate` immutable once written).
- [x] Approved or Financial documents require a mandatory non-empty correction reason (`isCorrectionReasonRequired`).
- [x] Public verification receipts (`public_verifications`) disallow `list` queries (`allow list: if false`) and expose zero private fields.

## 3. Web PWA & Network Hygiene
- [x] Service Worker (`web-pwa/sw.js`) bypasses `/__/auth/`, Firestore APIs, Storage APIs, Google Identity endpoints, and query-token URLs (`?code=`, `?token=`).
- [x] Sign-out clears dynamic caches (`LOGOUT_CLEAR_CACHE`).
- [x] `web-pwa/verify.html` escapes all rendered strings (`esc()`) and displays explicit integrity-only disclaimer.
- [x] `firebase.json` configures `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`, and `404.html`.

## 4. Android & Play Policy Hygiene
- [x] Zero hardcoded API secrets, keystore passwords, or service credentials in source code or repo docs.
- [x] Zero prohibited broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`); uses `PickVisualMedia` & SAF.
- [x] No individual political, religious, or ideological profiling in any analytics, SQL/Firestore model, or export.
