import {
  auditDocumentFileInventory,
  computeNextBackupDateLabel,
  escHtml as esc,
  evaluateAppVersionStatus,
  redactSensitiveText,
  selectObsoleteBackupsForRetention
} from "./offline-sync.js";
import { APP_VERSION, MIN_SUPPORTED_VERSION } from "./config.js";

export function renderBackupCenterView({ state, localMode, offlineQueueCount }) {
  const bn = state.lang === "bn";
  const b = state.backupUi;
  const records = [...state.data.backupRecords].sort(
    (x, y) => Number(y.createdAtMillis || y.createdAt?.seconds * 1000 || 0) - Number(x.createdAtMillis || x.createdAt?.seconds * 1000 || 0)
  );
  const inv = auditDocumentFileInventory(state.data.documents);
  const obsoleteList = selectObsoleteBackupsForRetention(
    records.map((r) => ({ ...r, createdAtMillis: Number(r.createdAtMillis || r.createdAt?.seconds * 1000 || Date.now()) })),
    { dailyCount: b.dailyRetention, weeklyCount: b.weeklyRetention, monthlyCount: b.monthlyRetention }
  );
  const nextRun = computeNextBackupDateLabel(b.scheduleFrequency, b.lastBackupAtMillis);
  const lastDate = b.lastBackupAtMillis > 0 ? new Date(b.lastBackupAtMillis).toISOString().slice(0, 16).replace("T", " ") : (bn ? "এখনো সম্পন্ন হয়নি" : "Not yet created");

  const protectedIds = new Set();
  const latestRecovery = records.find((r) => String(r.backupType || "").toUpperCase() === "RECOVERY_POINT" && String(r.status || "").toUpperCase() === "VERIFIED");
  if (latestRecovery?.id) protectedIds.add(latestRecovery.id);
  const latestVerified = records.find((r) => String(r.status || "").toUpperCase() === "VERIFIED");
  if (latestVerified?.id) protectedIds.add(latestVerified.id);

  const q = b.historySearch.trim().toLowerCase();
  const filteredRecords = records.filter((rec) => {
    const type = String(rec.backupType || "MANUAL").toUpperCase();
    if (b.historyFilter !== "ALL" && type !== b.historyFilter) return false;
    if (!q) return true;
    return `${rec.summaryNote || ""} ${rec.format || ""} ${type} ${rec.checksumSha256 || ""}`.toLowerCase().includes(q);
  });

  const verStatus = evaluateAppVersionStatus(APP_VERSION, MIN_SUPPORTED_VERSION);

  return `
    <div class="grid">
      <section class="card hero-banner">
        <div class="list-head" style="align-items:center;">
          <div>
            <h2 style="margin:0;color:#fff;">${bn ? "ব্যাকআপ ও দুর্যোগ পুনরুদ্ধার কেন্দ্র" : "Backup & Disaster Recovery Center"}</h2>
            <p class="muted" style="margin:4px 0 0;">${bn ? "স্যানিটাইজড JSON v3 • SHA-256 চেকসাম যাচাই • শেষ রিকভারি পয়েন্ট সুরক্ষিত" : "Sanitized JSON v3 • SHA-256 verification • Protected last verified recovery point"}</p>
          </div>
          <span class="badge badge-success">v${APP_VERSION} (${verStatus.meetsMinimum ? "OK" : "Update"})</span>
        </div>
        <div class="stat-pills" style="margin-top:12px;">
          <div class="stat-pill"><div class="muted">${bn ? "সর্বশেষ ব্যাকআপ" : "Last Backup"}</div><strong>${esc(lastDate)}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "পরবর্তী অটো রান" : "Next Scheduled"}</div><strong>${esc(nextRun)}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "মোট ব্যাকআপ" : "Snapshots"}</div><strong>${records.length}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "নথি অডিট" : "Files Audited"}</div><strong>${inv.verifiedCount + inv.localOnlyCount}/${inv.totalCount}</strong></div>
        </div>
      </section>

      ${b.failureBanner ? `
        <section class="banner warn">
          <div>
            <strong>${bn ? "সর্বশেষ ব্যাকআপ/রিকভারি সতর্কতা" : "Latest Backup / Restore Notice"}</strong>
            <div class="muted">${esc(b.failureBanner)}</div>
          </div>
          <div style="display:flex;gap:8px;">
            <button type="button" class="btn btn-primary btn-sm" id="btnRetryBackupExport">${bn ? "পুনরায় চেষ্টা" : "Retry Export"}</button>
            <button type="button" class="btn btn-outline btn-sm" id="btnDismissBackupFail">${bn ? "বন্ধ" : "Dismiss"}</button>
          </div>
        </section>` : ""}

      <section class="card card-accent">
        <h3 style="margin-top:0;">${bn ? "স্যানিটাইজড JSON v3 ব্যাকআপ ও ৫-ধাপের নিরাপদ পুনরুদ্ধার" : "Sanitized Full JSON v3 Backup & 5-Step Verified Restore"}</h3>
        <p class="muted">${bn ? "পাসওয়ার্ড, সল্ট বা কোনো সিক্রেট টোকেন কখনোই এক্সপোর্ট হয় না। রিস্টোরের আগে বর্তমান ওয়ার্কস্পেসের একটি সেফটি রিকভারি পয়েন্ট স্বয়ংক্রিয়ভাবে সংরক্ষিত হয়।" : "Passwords, salts, and tokens are strictly excluded. Restoring first creates a pre-restore Safety Recovery Point and merges without creating duplicates."}</p>
        <div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center;">
          <button type="button" class="btn btn-primary" id="btnExportSanitizedJsonV3">${bn ? "স্যানিটাইজড JSON v3 ব্যাকআপ নিন" : "Export Sanitized JSON v3 Backup"}</button>
          <label class="btn btn-outline" style="margin:0;cursor:pointer;">
            ${bn ? "ফাইল যাচাই ও পুনরুদ্ধার" : "Verify JSON File & Restore"}
            <input type="file" id="inputVerifyRestoreJson" accept=".json,application/json" style="display:none;" />
          </label>
        </div>
      </section>

      <section class="grid grid-2">
        <section class="card">
          <h3 style="margin-top:0;">${bn ? "নির্ধারিত অটো ব্যাকআপ ও রিটেনশন নীতি" : "Backup Schedule & Retention Policy"}</h3>
          <div class="chip-row">
            ${["OFF", "DAILY", "WEEKLY", "MONTHLY"].map((f) => `
              <button type="button" class="chip ${b.scheduleFrequency === f ? "active" : ""}" data-bkp-freq="${f}">${esc(f)}</button>
            `).join("")}
          </div>
          <div class="form-grid">
            <div><label for="retDaily">${bn ? "দৈনিক সংরক্ষণ" : "Daily Kept"}</label><input id="retDaily" type="number" min="1" max="30" value="${b.dailyRetention}" /></div>
            <div><label for="retWeekly">${bn ? "সাপ্তাহিক সংরক্ষণ" : "Weekly Kept"}</label><input id="retWeekly" type="number" min="1" max="24" value="${b.weeklyRetention}" /></div>
            <div><label for="retMonthly">${bn ? "মাসিক সংরক্ষণ" : "Monthly Kept"}</label><input id="retMonthly" type="number" min="1" max="36" value="${b.monthlyRetention}" /></div>
          </div>
          <label style="display:flex;align-items:center;gap:8px;margin-top:10px;">
            <input type="checkbox" style="width:auto;" id="chkAutoPrune" ${b.autoPruneEnabled ? "checked" : ""} />
            ${bn ? "নতুন ব্যাকআপের পর পুরোনো অপ্রয়োজনীয় রেকর্ড পরিষ্কার করুন" : "Auto-prune obsolete records after new backup"}
          </label>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:10px;">
            <button type="button" class="btn btn-outline btn-sm" id="btnSaveRetentionPolicy">${bn ? "সংরক্ষণ নীতি সেভ" : "Save Retention Policy"}</button>
            <button type="button" class="btn btn-danger btn-sm" id="btnPruneObsoleteBackups">${bn ? `পুরোনো পরিষ্কার (${obsoleteList.length})` : `Prune Obsolete (${obsoleteList.length})`}</button>
          </div>
        </section>

        <section class="card">
          <h3 style="margin-top:0;">${bn ? "নথি অডিট ও ডিভাইস মাইগ্রেশন চেকলিস্ট" : "File Inventory & Device Migration Checklist"}</h3>
          <div class="stat-pills" style="margin-bottom:10px;">
            <div class="stat-pill"><div class="muted">Verified</div><strong>${inv.verifiedCount}</strong></div>
            <div class="stat-pill"><div class="muted">Local Only</div><strong>${inv.localOnlyCount}</strong></div>
            <div class="stat-pill"><div class="muted">Cloud</div><strong>${inv.cloudSyncedCount}</strong></div>
            <div class="stat-pill"><div class="muted">Missing</div><strong>${inv.missingCount}</strong></div>
          </div>
          <ul style="margin:0;padding-left:18px;">
            <li>${localMode ? (bn ? "⚠ লোকাল মোবাইল+পাসওয়ার্ড মোড — নতুন ডিভাইসে নেওয়ার আগে JSON ব্যাকআপ এক্সপোর্ট বা Google সিঙ্ক যুক্ত করুন।" : "⚠ Local Mobile+Password mode — export JSON migration bundle or link Google Cloud Sync.") : (bn ? "✓ ক্লাউড অ্যাকাউন্ট সিঙ্ক সক্রিয়।" : "✓ Cloud account sync active.")}</li>
            <li>${records.length > 0 ? (bn ? `✓ যাচাইকৃত ব্যাকআপ ইতিহাস (${records.length}টি)` : `✓ Verified backup history (${records.length} records)`) : (bn ? "⚠ এখনো কোনো ব্যাকআপ নেওয়া হয়নি" : "⚠ No backup created yet")}</li>
            <li>${offlineQueueCount === 0 ? (bn ? "✓ কোনো পেন্ডিং অফলাইন ড্রাফট নেই" : "✓ Zero pending offline queue items") : (bn ? `⚠ ${offlineQueueCount}টি অফলাইন ড্রাফট সিঙ্ক বাকি` : `⚠ ${offlineQueueCount} offline drafts pending sync`)}</li>
          </ul>
        </section>
      </section>

      <section class="card">
        <div class="list-head">
          <h3 style="margin:0;">${bn ? `ব্যাকআপ ও রিকভারি ইতিহাস (${filteredRecords.length}/${records.length})` : `Backup & Recovery History (${filteredRecords.length}/${records.length})`}</h3>
          <input id="bkpHistorySearch" value="${esc(b.historySearch)}" placeholder="${bn ? "সার্চ করুন..." : "Filter by summary or hash..."}" style="max-width:260px;" />
        </div>
        <div class="chip-row" style="margin-top:10px;">
          ${["ALL", "MANUAL", "SCHEDULED", "RECOVERY_POINT"].map((f) => `
            <button type="button" class="chip ${b.historyFilter === f ? "active" : ""}" data-bkp-filter="${f}">${esc(f)}</button>
          `).join("")}
        </div>
        ${filteredRecords.length === 0
          ? `<p class="muted">${bn ? "কোনো ব্যাকআপ রেকর্ড পাওয়া যায়নি।" : "No matching backup records yet."}</p>`
          : `<div class="grid">${filteredRecords.map((rec) => {
              const isProtected = protectedIds.has(rec.id) || records.length <= 1;
              return `
                <div class="list-item">
                  <div class="list-head">
                    <strong>${esc(rec.summaryNote || "Verified Snapshot")}</strong>
                    <div style="display:flex;gap:6px;align-items:center;">
                      <span class="badge ${rec.backupType === "RECOVERY_POINT" ? "badge-warn" : "badge-success"}">${esc(rec.backupType || "MANUAL")} • ${esc(rec.format || "JSON")}${isProtected ? " • Protected" : ""}</span>
                      ${!isProtected ? `<button type="button" class="btn btn-danger btn-sm" data-del-bkp="${esc(rec.id)}">${bn ? "মুছুন" : "Delete"}</button>` : ""}
                    </div>
                  </div>
                  <div class="muted">Records: ${Number(rec.recordCount || 0)} • Size: ${Number(rec.sizeBytes || 0)} B • SHA-256: ${esc(String(rec.checksumSha256 || "").slice(0, 18))}…</div>
                </div>`;
            }).join("")}</div>`}
      </section>

      <section class="card" id="backupRecoveryAuditCard">
        <h3 style="margin-top:0;">${bn ? "পুনরুদ্ধার ও ব্যাকআপ অডিট লগ (Recovery Audit Log)" : "Backup & Recovery Audit Log"}</h3>
        ${(() => {
          const recLogs = (state.data.auditLogs || []).filter((l) => /BACKUP|RESTORE|RECOVERY/i.test(`${l.module || ""} ${l.action || ""}`));
          if (recLogs.length === 0) {
            return `<p class="muted">${bn ? "এখনো কোনো ব্যাকআপ বা পুনরুদ্ধার অডিট লগ তৈরি হয়নি।" : "No backup or restore audit entries recorded yet."}</p>`;
          }
          return `<div class="grid">${recLogs.slice(0, 20).map((l) => `
            <div class="list-item">
              <div class="list-head">
                <strong>${esc(redactSensitiveText(l.summary || ""))}</strong>
                <span class="badge">${esc(l.action || "BACKUP")} • ${esc(l.module || "BACKUP_MANAGER")}</span>
              </div>
              <div class="muted">${esc(redactSensitiveText(l.actorEmail || "User"))} ${l.targetRef ? `• Ref: ${esc(l.targetRef)}` : ""}</div>
            </div>
          `).join("")}</div>`;
        })()}
      </section>
    </div>
  `;
}

export function renderBackupRestoreModalView({ state }) {
  const v = state.backupUi.restoreVerification;
  if (!v) return "";
  const bn = state.lang === "bn";
  return `
    <div class="modal-backdrop">
      <div class="modal-panel">
        <div class="list-head">
          <h3 style="margin:0;">${v.valid ? (bn ? "ব্যাকআপ যাচাইকরণ সফল" : "Backup Verification Passed") : (bn ? "ব্যাকআপ যাচাইকরণ ব্যর্থ" : "Backup Verification Failed")}</h3>
          <button type="button" class="btn btn-outline btn-sm" id="btnCancelRestoreModal">${bn ? "বন্ধ করুন" : "Close"}</button>
        </div>
        ${!v.valid
          ? `<p style="color:var(--danger);font-weight:600;">${esc(bn ? v.reasonBn : v.reasonEn)}</p>`
          : `<p style="color:var(--success);font-weight:600;">✓ ${bn ? "SHA-256 অখণ্ডতা ও মালিকানা নিশ্চিত হয়েছে" : "SHA-256 checksum & ownership verified"}</p>
             <p>${bn ? `মোট রেকর্ড: ${v.totalRecords} (নোট: ${v.counts.notes}, নথি: ${v.counts.documents}, রিপোর্ট: ${v.counts.reports}, পাঠাগার: ${v.counts.libraryBooks || 0}, ওয়ার্কস্পেস: ${v.counts.workspaces})` : `Total records: ${v.totalRecords} (Notes: ${v.counts.notes}, Docs: ${v.counts.documents}, Reports: ${v.counts.reports}, Library: ${v.counts.libraryBooks || 0}, Workspaces: ${v.counts.workspaces})`}</p>
             <p class="muted">${bn ? "নিশ্চিত করলে প্রথমে বর্তমান ডেটার একটি সেফটি রিকভারি পয়েন্ট তৈরি হবে এবং ডুপ্লিকেট ছাড়া কেবল অনুপস্থিত রেকর্ড যোগ হবে।" : "Confirming creates a safety recovery point first and restores missing records without duplicates or overwriting existing records."}</p>
             <button type="button" class="btn btn-primary" id="btnConfirmVerifiedRestore">${bn ? "রিকভারি পয়েন্ট সহ পুনরুদ্ধার করুন" : "Save Recovery Point & Restore"}</button>`}
      </div>
    </div>
  `;
}
