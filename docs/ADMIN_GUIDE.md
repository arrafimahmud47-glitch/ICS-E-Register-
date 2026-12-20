# E-Register — Administrator Guide (`v1.5.0` / Build `5`)

**Target Roles**: `SUPER_ADMIN`, `ADMIN`  
**Platforms**: Android (`AdminSystemDashboardScreen`) & Web PWA (`Admin` Tab)

---

## 1. 4-Tier Role-Based Access Control (RBAC)
Permissions are enforced in both the client UI and backend `firestore.rules`:

| Role | View & Export | Create / Edit Registers | Approve Reports / Settings | System Config & Role Management |
|------|---------------|-------------------------|----------------------------|---------------------------------|
| `SUPER_ADMIN` | Yes | Yes | Yes | Yes |
| `ADMIN` | Yes | Yes | Yes | No |
| `EDITOR` | Yes | Yes | No | No |
| `VIEWER` | Yes | No | No | No |

- Public self-registration automatically downgrades any `SUPER_ADMIN` request to `ADMIN`.
- Non-`SUPER_ADMIN` users cannot escalate their own Firestore `role` field (`firestore.rules` + Emulator Test #15).

---

## 2. Administrative & Governance Controls
1. **Smart Analytics & Interactive Charts**: Weekly, Monthly, Quarterly, and Yearly aggregate operational totals (Reports, Approval %, Revision %, Quality %, Completeness %, Meetings, Activities, Finance) with native `.xlsx`/`.xls`, `.csv`, and PDF export. Strictly zero individual political or ideological profiling.
2. **Report Quality Control & 6-Stage Workflow**: Enforces required fields, duplicate active period blocking, financial arithmetic checks, and `DRAFT` → `SUBMITTED` → `UNDER_REVIEW` → `RETURNED_FOR_CORRECTION` / `APPROVED` → `ARCHIVED`.
3. **Certificate Approvals & Lifecycle Governance**: Enforces eligibility review + signed approval prior to certificate issuance; locks issued identity/number fields while permitting safe visual styling versions; supports `REVOKE` / `SUPERSEDE` with append-only `certificate_audit_logs`.
4. **Security Rules Audit & Runtime Error Monitoring**: On-demand Security Rules Audit verifies RBAC, idle session timeout (`5–240` min), SHA-256 backup availability, PII redaction, and unresolved runtime error/quota state (`AppHealthMonitor`).
5. **Final QA & Production Release Dashboard**: Unified Android (`QA & Release` tab) and Web (`#qaReleaseDashboardCard`) release readiness overview showing live test metrics (`Implemented`, `Tested`, `Passed`, `Failed`, `Pending`, `N/A`, `Critical Bugs`), Database/Web/PWA/Android status, and Offline vs. Online scope.
6. **Storage Soft Caps & Retention Protection**: Default `250 MB` soft limit (`50–1024 MB`) keeps typical community organizations inside **Firebase Spark Free Tier** (`1 GiB` storage, `50K` reads/day, `20K` writes/day). Retention pruning never deletes the latest verified `RECOVERY_POINT` or sole verified backup.
