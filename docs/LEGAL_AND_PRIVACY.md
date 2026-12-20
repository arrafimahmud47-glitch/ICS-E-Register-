# Legal, Privacy & Governance Policies — ICS Digital Register

## 1. Privacy Policy (গোপনীয়তা নীতি)
- **Authentication Data**: ICS Digital Register authenticates users exclusively through Google Sign-In (`CredentialManager` on Android; Google OAuth via Firebase Auth on Web). Only essential identity metadata (`uid`, `displayName`, `email`) is stored in `users/{userId}` to isolate workspace access.
- **No Sensitive Profiling**: This system stores purely administrative totals, register records, meetings, finances, and documents. It does **not** perform individual political, religious, or ideological profiling or tracking.
- **Zero Ad-Tracking**: No third-party ad SDKs or telemetry brokers are embedded.
- **Public Verification Scope**: Only documents explicitly marked `APPROVED` publish a minimal receipt (`publicTitle`, `docVersion`, `approvalStatus`, `issueDateLabel`, `sha256Hash`, `approvingAccountLabel`) to `public_verifications/{code}`. Private user notes, finances, drafts, and workspace configurations are never exposed publicly.

## 2. Terms of Service (ব্যবহারের শর্তাবলি)
- **Free-First Access**: All built-in templates, notebook designs, PDF/Excel exports, and administrative reporting modules are provided free of paywalls.
- **External Infrastructure Limits**: Cloud storage and daily read/write quotas depend on the workspace owner's configured Firebase project plan (Spark Free Tier or optional Blaze Pay-as-you-go).
- **Document Integrity Disclaimer**: QR verification (`/verify.html`) verifies file integrity (SHA-256 checksum matching and recorded administrative approval status) and does not replace statutory legal notarization.

## 3. Data Retention Policy (তথ্য সংরক্ষণ নীতি)
- Workspace administrators may configure retention windows (`retentionDays`, default `365` days) in **Settings**.
- Financial correction trails and `audit_logs` are append-only (`allow update, delete: if false`) so historical accountability remains intact.
- Account owners retain the right to export a complete JSON/CSV archive or permanently delete their account and associated records from **Settings**.

## 4. Backup Policy (ব্যাকআপ নীতি)
- Administrators should maintain periodic off-device JSON + PDF archives using **Backup Center** or scheduled automated checks.
- Every backup carries a canonical **SHA-256** integrity checksum; restores always require checksum verification and automatically save a local safety recovery snapshot beforehand.

## 5. Acceptable Use Policy (গ্রহণযোগ্য ব্যবহারের নীতি)
- Users must upload only authorized file formats (`PDF`, `JPG`, `JPEG`, `PNG`, `DOCX`, `XLSX`, `TXT`, max `25 MB`). Executable binaries, double-extension payloads, and unauthorized scraping are blocked.
- Role privileges (`SUPER_ADMIN`, `ADMIN`, `EDITOR`, `VIEWER`) must be assigned strictly on a least-privilege basis.
