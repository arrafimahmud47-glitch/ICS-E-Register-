# E-Register — Database & Storage Schema Reference (`v1.5.0`)

- **Firestore Named Database**: `ai-studio-android-icsdigit-558aa356-c39c-471c-9b1e-6f76686f5ba8`
- **Schema Blueprint**: `/firebase-blueprint.json`
- **Security Rules**: `/firestore.rules` & `/storage.rules`
- **Composite Indexes**: `/firestore.indexes.json`

## 1. Root & User-Scoped Collections
All personal & workspace administrative data lives under `/users/{userId}` with strict owner/authorized-member checks (`request.auth != null && request.auth.uid == userId`) enforced by `firestore.rules`:
- `/users/{userId}` (`UserProfileSettings`): identity, `role` (`SUPER_ADMIN`, `ADMIN`, `EDITOR`, `VIEWER`), `language`, `themeMode`, notification toggles (`notifyTasks`, `notifyDeadlines`, `notifyBackup`, `notifySync`, `notifyDocs`, `notifyWorkflow`, `notifyMaintenance`, `notifyCertificates`), `autoBackupEnabled`, `autoReportReminderEnabled`, `storageSoftLimitMb` (`50–1024`), `retentionDays`, `sessionTimeoutMinutes`, `phoneMasked`, `phoneHash`.
- `/users/{userId}/notes`: Notebook entries & offline-synced drafts.
- `/users/{userId}/meetings`: Administrative meeting records, agenda, resolutions & aggregate attendance.
- `/users/{userId}/activities`: Educational & general administrative activity logs.
- `/users/{userId}/library_books`: Library & book inventory records (`totalCopies`, `availableCopies`, `issuedCopies`, `returnedCopies`, `damagedOrMissingCopies` with copy-balance rules enforced).
- `/users/{userId}/financial_transactions`: Immutable income/expenditure entries (`INCOME` / `EXPENDITURE`). Corrections update description + audit note only (`allow delete: if false`).
- `/users/{userId}/decisions`: Decisions and assigned tasks with deadlines.
- `/users/{userId}/documents`: Central Document Center metadata, SHA-256 `contentHash`, `versionNumber`, `documentVersions`, `revisionHistory`, `approvalStatus`, `verificationCode`, `isFinancialLocked`.
- `/users/{userId}/admin_workspaces`: 6-level hierarchical workspaces (`CENTRAL`, `DISTRICT`, `METROPOLITAN`, `THANA`, `WARD`, `SUB_BRANCH`) with deadline config and authorized members.
- `/users/{userId}/admin_reports`: Multi-period reports (`WEEKLY`, `MONTHLY`, `ANNUAL`, `CUSTOM`) with budget allocation/income/expenditure/welfare/travel fields, configurable `signatureConfigs`, `isRevision`, `revisionNote`, and 6-stage workflow state (`DRAFT`..`ARCHIVED`).
- `/users/{userId}/custom_registers`, `/users/{userId}/report_designs`, `/users/{userId}/column_templates`, `/users/{userId}/notebook_designs`, `/users/{userId}/register_templates`: Builder and Design Center assets.
- `/users/{userId}/ai_sessions`: Saved privacy-consented Smart AI Assistant session transcripts (PII-redacted).
- `/users/{userId}/certificate_templates`, `/users/{userId}/certificate_applications`, `/users/{userId}/certificate_approvals`, `/users/{userId}/certificate_records`, `/users/{userId}/certificate_versions`: Smart Certificate system (zero `roll` fields; `certificate_approvals` append-only; issued core certificate fields immutable post-issue; `certificate_versions` stores safe post-issue design edits).
- `/users/{userId}/certificate_audit_logs`: **Append-only** immutable certificate lifecycle audit trail (`allow update, delete: if false`).
- `/users/{userId}/backup_records`: SHA-256 backup ledger & retention metadata (`RECOVERY_POINT` protected).
- `/users/{userId}/notifications`: Categorized alerts (`TASK` .. `CERTIFICATE`) with optional `dedupKey` preventing repeated unread duplicates.
- `/users/{userId}/audit_logs`: **Append-only** immutable trail (`allow update, delete: if false`) capturing document changes, report QC/workflow reviews, backup restores, recovery logs, and `ROLE_CHANGE` events.
- `/users/{userId}/system_logs`: Maintenance, error monitoring, & automation execution logs supporting retry resolution (`resolved`, `retryCount`).

## 2. Top-Level Lookup & Public Verification Collections
- `/phone_links/{phoneHash}`: Hash-indexed mobile account lookup; strictly owner-scoped and duplicate-protected.
- `/public_verifications/{verificationCode}`: Document & Certificate (`CERT_...`) **get-only** (`allow list: if false`) verification receipt containing `publicTitle`, `docVersion`, `approvalStatus`, `issueDateLabel`, `sha256Hash`, and `approvingAccountLabel`. Writes restricted strictly to the owning authenticated creator.

## 3. Firebase Storage Rules (`storage.rules`)
- Scoped exclusively to `/users/{userId}/documents/{docId}/{fileName}` (`request.auth.uid == userId`).
- Max object size: `25 MB`; strictly allowlists `PDF`, `JPG/JPEG`, `PNG`, `TXT`, `DOCX`, and `XLSX` MIME types.
