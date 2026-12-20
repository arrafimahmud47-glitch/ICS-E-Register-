# ICS Digital Register — Backup, Disaster Recovery & Device Migration Guide (v1.2.0 / Phase 13)

## 1. Backup Formats & Sanitized Schema (`v3`)
- **Complete Workspace Backup JSON (`v3`)**:
  - Exports **all 14 workspace collections**: Notes, Meetings, Activities, Financial Transactions, Decisions/Tasks, Documents Index, Custom Register Schemas, Report Designs, Admin Workspaces, Admin Reports, Notebook Designs, Register Templates, Column Templates, and Workspace Members.
  - Embeds a canonical **SHA-256 integrity checksum (`checksumSha256`)** and `ownerUid`.
  - **Strict Privacy Sanitization**: Passwords, PBKDF2 hashes, salts, auth tokens, OAuth secrets, session cookies, and OTP codes are **never exported** in backup JSON artifacts.
- **CSV / Excel XML Archive**: Exports UTF-8 BOM tabular records compatible with Excel and LibreOffice.
- **PDF Archive Bundle**: Renders printable A4 reports via Android Storage Access Framework (`CreateDocument`) or Web Print.

## 2. Scheduled Automated Backups
- **Android Local Automation (Spark Free, $0/mo)**:
  - `ScheduledBackupJobService` (`JobScheduler`, persisted across device reboots, idle/unmetered-friendly) runs `DAILY`, `WEEKLY`, or `MONTHLY` backups.
  - Writes timestamped local recovery archives into app-private `backup_snapshots/` storage, computes SHA-256 digests, and syncs backup metadata (`backup_records`) + alerts (`notifications`) when signed into Firebase.
- **Optional Backend Cloud Scheduler (`/functions/index.js`)**:
  - Includes `scheduledDailyBackupManifest`, `scheduledWeeklyBackupAudit`, and `scheduledMonthlyRetentionSweep` using `firebase-functions/v2/scheduler`.
  - Requires upgrading Firebase from **Spark (Free)** to **Blaze (Pay-as-you-go)** because Cloud Functions + Cloud Scheduler require Blaze billing. Never activated automatically.

## 3. Document File Inventory & Integrity Audit
- Audits every archive document in **Backup Center → File Inventory** across 5 states:
  1. **VERIFIED**: Local file readable + SHA-256 matches + cloud reference active.
  2. **LOCAL_ONLY**: Local file & SHA-256 intact on this device (metadata backed up in JSON; re-attach on a new device).
  3. **CLOUD_SYNCED**: Cloud reference recorded even if the local file moved.
  4. **MISSING_FILE**: Local URI missing or permission revoked — use **Relink File** in the File Inventory card to re-attach without losing metadata or audit logs.
  5. **HASH_MISMATCH**: Local file SHA-256 differs from recorded metadata.

## 4. Retention Policy & Protected Invariant
- Configurable caps in **Backup Center → Retention Policy**:
  - Daily backups (1–30, default 7)
  - Weekly backups (1–24, default 4)
  - Monthly backups (1–36, default 12)
- **Protected Safety Invariant**: Retention pruning (`RetentionPolicyEngine` on Android, `selectObsoleteBackupsForRetention` on Web, and `scheduledMonthlyRetentionSweep` in `/functions/index.js`) **NEVER deletes**:
  1. The latest verified `RECOVERY_POINT`, or
  2. The sole / latest verified backup snapshot.

## 5. 5-Step Non-Destructive Verified Restore Protocol
Restoring from a backup never overwrites or wipes existing data silently:
1. **Select & Parse**: Choose a local JSON snapshot, SAF file, or Web JSON file.
2. **Integrity & Ownership Verification**: Verify JSON structure, `schemaVersion` (`<= 3`), recomputed `SHA-256` digest, and `ownerUid` match. Tampered or mismatched files are rejected before any write.
3. **Collection Preview**: Review record counts across all collections before confirming.
4. **Automatic Pre-Restore Recovery Point**: A verified `RECOVERY_POINT` snapshot is automatically created before restoration writes begin.
5. **Duplicate-Safe Non-Destructive Merge**: Existing matching documents/notes/workspaces are preserved unchanged; only missing records are restored cleanly, and an immutable `RESTORE` entry is written to `audit_logs`.

## 6. New-Device / Account Migration Checklist
1. Open **Backup Center → Device Migration** and verify all indicators are green:
   - Account signed in and linked (Google Sign-In or Mobile+Password)
   - At least 1 verified backup snapshot exists
   - Offline draft sync queue has `0` pending items
   - File inventory shows `0` missing attachments (or download an offline JSON bundle first)
2. Export a final JSON snapshot as an external copy if migrating devices offline.
3. Install **ICS Digital Register v1.2.0** on the new device and sign in with the same account (`ownerUid`) or restore the JSON bundle via **Backup Center → Restore JSON**.

## 7. Failure Handling & Free-First Cost Transparency
- Failed backups/restores never crash or silently corrupt data; failures are classified into `NETWORK`, `QUOTA`, `CORRUPT_ARCHIVE`, `INTERRUPTED`, `DUPLICATE_CONFLICT`, or `MISSING_ATTACHMENT` with one-tap retry and local safety fallback.
- **Firebase Spark Free Tier Coverage**:
  - Firestore (50K reads / 20K writes / 1 GiB storage/day), Firebase Hosting (10 GiB/mo), Firebase Auth (Google + Mobile+Password local PBKDF2), and Android `JobScheduler` run completely at **$0/month**.
  - Cloud Storage (`storage.rules`) binary uploads and scheduled Cloud Functions (`/functions/index.js`) require enabling **Blaze** only if you exceed Spark limits or deploy server-side Cloud Scheduler jobs.
