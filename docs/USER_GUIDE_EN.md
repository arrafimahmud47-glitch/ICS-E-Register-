# E-Register — User Guide (English)

**Version**: `1.5.0` (`Build 5`, `2026-12-17`)  
**Platforms**: Android (`com.aistudio.icsregister.vnqrwt`) & Installable Web PWA (`https://gen-lang-client-0015012023.web.app`)

---

## 1. Account Creation & Sign-In
E-Register supports two free, secure authentication methods while preserving all existing user accounts and workspace data:
1. **Mobile Number + Password**:
   - **Sign Up**: Enter Full Name, Workspace Name, Mobile Number (`+880` Bangladesh or international E.164, Bengali or English digits), and double-confirm Password (`Password` + `Confirm Password`).
   - **Sign In**: Enter registered mobile number and password. After 5 consecutive wrong password attempts, a temporary lockout protects the account.
2. **Google Sign-In**:
   - Sign in with Google on Android or Web and optionally link a mobile number under Identity Management without creating duplicate accounts.

*(Note: Paid SMS OTP is disabled under the 100% Free-First policy; use Mobile+Password or Google Sign-In freely.)*

### Self-Service Privacy, Export & Deletion
Signed-in users can update passwords or mobile numbers, download a sanitized **JSON v3** copy of their register data, or delete their local vault / cloud account (`Delete Account`).

---

## 2. Integrated Workspace Modules
- **Dashboard**: Real-time record counts, cashflow balance, pending decisions, storage quota bar, and version indicator.
- **Digital Notebook & Library Inventory**: Styled notebook templates, tags, search, and **Library & Book Inventory** with total/available/issued/returned/damaged tracking.
- **Registers, Meetings & Bookkeeping**:
  - Manage **Meetings & Attendance**, **Educational & General Activities**, **Admin Travel Records**, **Decisions/Tasks**, and **BDT Financial Income/Expenditure**.
  - Build bespoke 14-field tables using **Custom Register Builder**.
  - Editing financial or approved records requires a **Correction Reason** logged in the immutable audit trail.
- **Configurable Reporting Engine & Quality Control**: Create Weekly, Monthly, Annual, or Custom period reports with budget/surplus/deficit calculations, configurable signatures, required-field checks, duplicate-period blocking, cross-section validation, and A4/A5 PDF, `.xlsx`/`.xls`, and `.csv` exports.
- **Smart AI Assistant**: Explicitly consent-gated, PII-redacted assistant providing workspace tutorials, language/spelling polishing, form completeness checks, and PDF/Excel summaries. Suggested drafts apply **only when manually confirmed** by the user.
- **Smart Certificate Center & Public QR**: Apply across 9 categories, verify monthly eligibility, capture multi-level approvals/signatures, print A4/A5 Portrait/Landscape PDFs, customize non-core visuals in Customization Studio, and verify public `CERT_...` codes via `verify.html`.
- **Notification Center**: Unread filters, deduplicated submission reminders, approval/certificate alerts, and per-category preferences.
- **Offline Ready vs. Internet Required**:
  - **Offline Ready**: Mobile+Password login, Notebook & Register drafting, Library & Ledger entries, Report Quality Check, Local AI guidance, JSON v3 Backup export/verify.
  - **Internet Required**: Google Sign-In, Cloud Firestore sync, Cloud Gemini AI, Cloud Storage file upload, and public QR verification lookup (`verify.html`).

---

## 3. Backup & Verified 5-Step Restore
Use **Backup Center** to export a sanitized `JSON v3` archive (`E-Register` and legacy `ICS Digital Register` formats supported), verify its `SHA-256` digest, preview counts, create an automatic pre-restore `RECOVERY_POINT`, and merge missing records without overwriting existing entries.
