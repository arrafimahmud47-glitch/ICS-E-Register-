# E-Register — Backup, Disaster Recovery & Account Portability Guide (`v1.5.0`)

- **Schema Version**: Sanitized JSON `v3` (`15` workspace collections including `library_books`)
- **App Version**: `1.5.0` (`Build 5`, Release Date `2026-12-17`)

---

## 1. Sanitized Full Backup Architecture (`JSON v3`)
Both Android (`RegisterRepository.buildBackupJsonPayload`) and Web (`buildCompleteBackupPayload` in `views-backup.js`) export workspace collections cleanly while maintaining backward-compatibility with legacy `ICS Digital Register` v3 archives:
1. Notes (`notes`)
2. Meetings (`meetings`)
3. Activities (`activities`)
4. Financial Transactions (`financial_transactions`)
5. Decisions & Tasks (`decisions`)
6. Documents Index (`documents`)
7. Custom Register Schemas (`custom_registers`)
8. Report Designs (`report_designs`)
9. Admin Workspaces (`admin_workspaces`)
10. Admin Reports (`admin_reports`)
11. Library & Book Inventory (`library_books`)
12. Notebook Designs (`notebook_designs`)
13. Register Templates (`register_templates`)
14. Column Templates (`column_templates`)
15. Workspace Members (`workspace_members`)

### Strict Privacy Guarantee
- Every backup embeds `ownerUid` and a canonical `checksumSha256` (64-hex SHA-256).
- **Never exported**: `passwordHash`, `saltHex`, `secret`, `token`, `otp`, `privateKey`, `pin`, or session credentials (`stripSensitiveFields`).

---

## 2. 5-Step Non-Destructive Verified Restore Protocol
1. **Select & Parse**: Choose a JSON v3 backup file (Android SAF / local snapshot or Web file picker). Accepts `"E-Register"` and legacy `"ICS Digital Register"` headers.
2. **Integrity & Ownership Check**: Recomputes SHA-256 and validates `schemaVersion <= 3` plus `ownerUid`; tampered or mismatched backups are blocked immediately.
3. **Collection Preview**: Displays exact record counts per collection prior to any write.
4. **Automatic Pre-Restore Recovery Point**: Saves a verified `RECOVERY_POINT` snapshot before applying restored records.
5. **Duplicate-Safe Merge & Recovery Audit Log**: Preserves existing matching IDs, merges missing records cleanly without duplicates, and writes an immutable `RESTORE` entry visible in the **Backup Recovery Audit Log** card.

---

## 3. Scheduled Backups & Retention Invariant
- **Android Local Automation (Spark Free, $0/mo)**: `ScheduledBackupJobService` schedules `DAILY`, `WEEKLY`, or `MONTHLY` checksummed JSON snapshots locally.
- **Retention Safety Invariant**: Automatic pruning (`RetentionPolicyEngine` on Android, `selectObsoleteBackupsForRetention` on Web, `scheduledMonthlyRetentionSweep` in `/functions/index.js`) **NEVER deletes**:
  - The latest verified `RECOVERY_POINT`, or
  - The sole / latest verified backup snapshot.

---

## 4. Account Data Export & Full Account Deletion
Both Android and Web PWA provide self-service portability & deletion controls in Profile / Identity settings:
- **Export Account Data**: Downloads a sanitized `JSON v3` archive of the user's register workspace.
- **Delete Account**: Removes local credentials/workspace stores and deletable Firestore user documents/indices (`public_verifications`, `phone_links`, editable subcollections, `users/{uid}`). *(Immutable `financial_transactions`, `audit_logs`, and `certificate_audit_logs` remain locked in Firestore as required by `firestore.rules`.)*
