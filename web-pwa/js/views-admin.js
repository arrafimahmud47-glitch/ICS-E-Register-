import {
  buildReleaseQaSummary,
  calculateSparkScalingEstimate,
  computeAggregateAnalytics,
  escHtml as esc,
  hasRolePermission,
  redactSensitiveText,
  runSecurityRulesAudit,
  VALID_ROLES
} from "./offline-sync.js";
import { APP_VERSION, BUILD_NUMBER, FREE_TIER_LIMITS, PUBLIC_VERIFY_BASE_URL } from "./config.js";

function renderAnalyticsSvgChart(buckets = [], bn = true) {
  if (!Array.isArray(buckets) || buckets.length === 0) return "";
  const shown = buckets.slice(-8);
  const maxVal = Math.max(1, ...shown.map((b) => Math.max(b.reportsCount || 0, b.approvedReportsCount || 0, b.documentsCount || 0)));
  const groupW = 68;
  const w = Math.max(360, shown.length * groupW + 30);
  const h = 156;
  const plotBottom = 124;
  const plotHeight = 96;

  const bars = shown.map((b, idx) => {
    const x0 = 18 + idx * groupW;
    const rH = Math.round(((b.reportsCount || 0) / maxVal) * plotHeight);
    const aH = Math.round(((b.approvedReportsCount || 0) / maxVal) * plotHeight);
    const qH = Math.round(((b.avgQualityScorePercent || 0) / 100) * plotHeight);
    return `
      <g>
        <title>${esc(b.bucketLabel)}: Reports ${b.reportsCount}, Approved ${b.approvedReportsCount || 0}, Quality ${b.avgQualityScorePercent || 0}%</title>
        <rect x="${x0}" y="${plotBottom - rH}" width="14" height="${Math.max(2, rH)}" rx="3" fill="#0C3468" />
        <rect x="${x0 + 16}" y="${plotBottom - aH}" width="14" height="${Math.max(2, aH)}" rx="3" fill="#15803D" />
        <rect x="${x0 + 32}" y="${plotBottom - qH}" width="14" height="${Math.max(2, qH)}" rx="3" fill="#C9A227" />
        <text x="${x0 + 22}" y="142" text-anchor="middle" font-size="10" fill="currentColor">${esc(String(b.bucketLabel || "").slice(-7))}</text>
      </g>
    `;
  }).join("");

  return `
    <div class="chart-card" id="analyticsSvgChartCard" style="margin:10px 0;">
      <div class="chart-legend">
        <span><i class="legend-dot" style="background:#0C3468;"></i>${bn ? "মোট রিপোর্ট" : "Reports"}</span>
        <span><i class="legend-dot" style="background:#15803D;"></i>${bn ? "অনুমোদিত" : "Approved"}</span>
        <span><i class="legend-dot" style="background:#C9A227;"></i>${bn ? "মান স্কোর (%)" : "Quality (%)"}</span>
      </div>
      <svg viewBox="0 0 ${w} ${h}" width="100%" height="${h}" role="img" aria-label="Administrative Analytics Chart">
        <line x1="10" y1="${plotBottom}" x2="${w - 10}" y2="${plotBottom}" stroke="#94a3b8" stroke-width="1" />
        ${bars}
      </svg>
    </div>
  `;
}

function formatMb(bytes) {
  return (Number(bytes || 0) / (1024 * 1024)).toFixed(2);
}

export function renderQuotaView({ state }) {
  const totalBytes = state.data.documents.reduce((s, d) => s + Number(d.fileSizeBytes || 0), 0);
  const usedMb = Number(formatMb(totalBytes));
  const est = calculateSparkScalingEstimate(state.estimator);
  const verifyLink = `${PUBLIC_VERIFY_BASE_URL}`;

  return `
    <div class="grid">
      <section class="card card-accent">
        <h2 style="margin-top:0;">${state.lang === "bn" ? "ফ্রি-ফার্স্ট নীতি ও কোটা ড্যাশবোর্ড" : "Free-First Tier Quota & Cost Estimator"}</h2>
        <p>${state.lang === "bn" ? "১০০% ফ্রি মূল ফিচার: কোনো পে-ওয়াল বা সাবস্ক্রিপশন লক নেই। কেবল Firebase Spark ফ্রি-টিয়ার লিমিট স্বচ্ছভাবে দেখানো হয়।" : "Free-First Policy: No paywalls or locked templates. Firebase Spark free limits & optional Blaze estimates are shown transparently."}</p>
        <div class="grid grid-4" style="margin-top:12px;">
          <div class="list-item">
            <span class="muted">Firestore Spark Storage</span>
            <strong>${usedMb} MB / ${FREE_TIER_LIMITS.firestoreStorageMb} MB</strong>
          </div>
          <div class="list-item">
            <span class="muted">Daily Reads (Free)</span>
            <strong>${FREE_TIER_LIMITS.firestoreReadsPerDay.toLocaleString()} / day</strong>
          </div>
          <div class="list-item">
            <span class="muted">Daily Writes (Free)</span>
            <strong>${FREE_TIER_LIMITS.firestoreWritesPerDay.toLocaleString()} / day</strong>
          </div>
          <div class="list-item">
            <span class="muted">Hosting Bandwidth</span>
            <strong>${FREE_TIER_LIMITS.hostingTransferGbPerMonth} GB / mo</strong>
          </div>
        </div>
      </section>

      <section class="card">
        <h3 style="margin-top:0;">${state.lang === "bn" ? "Spark ফ্রি বনাম Blaze পেইড ক্যালকুলেটর" : "Spark Free vs Blaze Paid Scaling Estimator"}</h3>
        <div class="form-grid">
          <div>
            <label for="estWs">${state.lang === "bn" ? "ওয়ার্কস্পেস সংখ্যা" : "Workspaces"}</label>
            <input id="estWs" type="number" min="1" value="${state.estimator.workspacesCount}" />
          </div>
          <div>
            <label for="estDocs">${state.lang === "bn" ? "মাসিক নথি / ওয়ার্কস্পেস" : "Docs / Month / Workspace"}</label>
            <input id="estDocs" type="number" min="0" value="${state.estimator.docsPerMonth}" />
          </div>
          <div>
            <label for="estSize">${state.lang === "bn" ? "গড় ফাইল সাইজ (KB)" : "Avg Doc Size (KB)"}</label>
            <input id="estSize" type="number" min="10" value="${state.estimator.avgDocSizeKb}" />
          </div>
        </div>
        <div class="banner" style="margin-top:12px;">
          <div>
            <strong>${esc(est.recommendedPlan)}</strong>
            <div class="muted">Daily Reads ~${est.dailyReads} • Daily Writes ~${est.dailyWrites} • Annual Storage ~${est.annualStorageMb} MB</div>
          </div>
          <strong>Est. Overage: $${est.estimatedMonthlyUsd}/mo</strong>
        </div>
        <div class="muted">Public Verification URL: <a href="${verifyLink}" target="_blank" rel="noopener noreferrer">${verifyLink}</a></div>
      </section>
    </div>
  `;
}

export function renderAdminConsoleView({ state }) {
  const role = String(state.profile?.role || "ADMIN").toUpperCase();
  if (!hasRolePermission(role, "MANAGE_SETTINGS")) {
    return `
      <section class="card card-accent">
        <span class="badge badge-danger">${esc(role)}</span>
        <h2 style="margin-top:8px;">${state.lang === "bn" ? "অ্যাডমিন ও সিস্টেম কন্ট্রোল সীমাবদ্ধ" : "Administrator Access Required"}</h2>
        <p class="muted">${state.lang === "bn" ? "এই অংশটি কেবল ADMIN বা SUPER_ADMIN ভূমিকার জন্য অনুমোদিত।" : "Only ADMIN and SUPER_ADMIN accounts may manage RBAC settings, automation, and system health."}</p>
      </section>
    `;
  }

  const docs = state.data.documents;
  const totalBytes = docs.reduce((s, d) => s + Number(d.compressedSizeBytes || d.fileSizeBytes || 0), 0);
  const softLimitMb = Number(state.profile?.storageSoftLimitMb || 250);
  const pct = Math.min(999, Math.round((totalBytes / (softLimitMb * 1024 * 1024)) * 100));
  const verifiedBk = state.data.backupRecords.some((b) => String(b.status || "").toUpperCase() === "VERIFIED" && String(b.checksumSha256 || "").length === 64);
  const resolvedErrCount = (state.runtimeErrors || []).length;
  const unresolvedErrors = state.data.systemLogs.filter((l) => l.severity === "ERROR" && !l.resolved).length + resolvedErrCount;
  const analytics = computeAggregateAnalytics(state.data, state.analytics);
  const sessionMins = Math.max(5, Math.min(1440, Number(state.profile?.sessionTimeoutMinutes || 60)));
  const securityAudit = runSecurityRulesAudit({
    role,
    profile: state.profile || {},
    backupRecords: state.data.backupRecords || [],
    systemLogs: state.data.systemLogs || [],
    runtimeErrorsCount: resolvedErrCount,
    storageUsagePercent: pct,
    lang: state.lang
  });
  const auditFilter = state.adminAuditFilter || { query: "", module: "ALL" };
  const allAuditLogs = Array.isArray(state.data.auditLogs) ? state.data.auditLogs : [];
  const auditModules = Array.from(new Set(allAuditLogs.map((l) => String(l.module || "GENERAL").toUpperCase())));
  const filteredAudits = allAuditLogs.filter((l) => {
    const mod = String(l.module || "GENERAL").toUpperCase();
    if (auditFilter.module !== "ALL" && mod !== auditFilter.module) return false;
    const q = String(auditFilter.query || "").trim().toLowerCase();
    if (!q) return true;
    return `${l.action || ""} ${mod} ${l.targetRef || ""} ${l.summary || ""} ${l.actorEmail || ""}`.toLowerCase().includes(q);
  });
  const releaseQa = buildReleaseQaSummary({
    version: APP_VERSION,
    buildNumber: BUILD_NUMBER,
    securityAudit,
    backupRecords: state.data.backupRecords || [],
    systemLogs: state.data.systemLogs || [],
    runtimeErrorsCount: resolvedErrCount,
    reportsCount: (state.data.reports || []).length,
    certificatesCount: (state.data.certificates || []).length,
    isOnline: Boolean(state.online),
    lang: state.lang
  });
  const bn = state.lang === "bn";

  return `
    <div class="grid">
      <section class="card card-accent">
        <div class="list-head">
          <div>
            <h2 style="margin:0;">${bn ? "অ্যাডমিনিস্ট্রেটর ও সিস্টেম কন্ট্রোল প্যানেল" : "Administrator & System Control Center"}</h2>
            <p class="muted" style="margin:4px 0 0;">${bn ? "স্মার্ট অ্যানালিটিক্স, ৪-স্তর RBAC, নিরাপত্তা অডিট ও ত্রুটি পর্যবেক্ষণ।" : "Smart Analytics, 4-tier RBAC, Security Rules Audit & runtime error monitoring."}</p>
          </div>
          <span class="badge">${esc(role)}</span>
        </div>
        <div class="grid grid-4" style="margin-top:12px;">
          <div class="list-item"><span class="muted">Online Sync</span><strong>${state.online ? "ONLINE" : "OFFLINE"}</strong></div>
          <div class="list-item"><span class="muted">Backup SHA-256</span><strong>${verifiedBk ? "VERIFIED" : "PENDING"}</strong></div>
          <div class="list-item"><span class="muted">Storage Quota</span><strong>${formatMb(totalBytes)} / ${softLimitMb} MB (${pct}%)</strong></div>
          <div class="list-item"><span class="muted">Open Errors</span><strong>${unresolvedErrors} Open</strong></div>
        </div>
      </section>

      <section class="card print-sheet">
        <h3 style="margin-top:0;">${bn ? "স্মার্ট অ্যানালিটিক্স ও ইন্টারেক্টিভ গ্রাফ" : "Smart Administrative Analytics & Export"}</h3>
        <div class="form-grid no-print">
          <div>
            <label for="anGranularity">${bn ? "সময়কালের ধরন" : "Period Granularity"}</label>
            <select id="anGranularity">
              ${["WEEKLY", "MONTHLY", "QUARTERLY", "YEARLY"].map((g) => `<option value="${g}" ${state.analytics.granularity === g ? "selected" : ""}>${g}</option>`).join("")}
            </select>
          </div>
          <div>
            <label for="anStart">${bn ? "শুরুর তারিখ" : "Start Date"}</label>
            <input id="anStart" type="date" value="${esc(state.analytics.startDate)}" />
          </div>
          <div>
            <label for="anEnd">${bn ? "শেষ তারিখ" : "End Date"}</label>
            <input id="anEnd" type="date" value="${esc(state.analytics.endDate)}" />
          </div>
        </div>

        <div class="stat-pills" style="margin:10px 0;">
          <div class="stat-pill"><div class="muted">${bn ? "অনুমোদন হার" : "Approval Rate"}</div><strong>${analytics.totals.approvalRatePercent}% (${analytics.totals.approvedReports}/${analytics.totals.reports})</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "গড় মান স্কোর" : "Avg Quality Score"}</div><strong>${analytics.totals.avgQualityScorePercent}%</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "গড় পূর্ণতা" : "Avg Completeness"}</div><strong>${analytics.totals.avgCompletenessPercent}%</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "সংশোধন হার" : "Revision Rate"}</div><strong>${analytics.totals.revisionRatePercent}% (${analytics.totals.revisionCount})</strong></div>
        </div>

        <p class="muted" style="margin:6px 0;">
          Totals: ${analytics.totals.documents} Docs • ${analytics.totals.reports} Reports (Approved: ${analytics.totals.approvedReports}, Pending: ${analytics.totals.pendingReports}, Returned: ${analytics.totals.returnedReports}, Draft: ${analytics.totals.draftReports}) • ${analytics.totals.meetings} Meetings • ${analytics.totals.activities} Activities
        </p>

        ${renderAnalyticsSvgChart(analytics.buckets, bn)}

        <div class="no-print" style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:10px;">
          <button type="button" class="btn btn-primary btn-sm" id="btnExportAnalyticsCsv">${bn ? "CSV এক্সপোর্ট" : "Export CSV"}</button>
          <button type="button" class="btn btn-gold btn-sm" id="btnExportAnalyticsExcel">${bn ? "Excel (.xls) এক্সপোর্ট" : "Export Excel (.xls)"}</button>
          <button type="button" class="btn btn-outline btn-sm" id="btnPrintAdminSummary">${bn ? "PDF / প্রিন্ট" : "Print / Save PDF"}</button>
        </div>

        ${analytics.buckets.length === 0
          ? `<p class="muted">${bn ? "নির্বাচিত তারিখে কোনো তথ্য নেই।" : "No aggregate records in this date window."}</p>`
          : `<table class="print-table"><thead><tr><th>Period</th><th>Docs</th><th>Reports</th><th>Appr</th><th>Rev</th><th>Comp%</th><th>Qual%</th><th>Meetings</th><th>Activities</th><th>Income (BDT)</th><th>Expense (BDT)</th></tr></thead><tbody>
              ${analytics.buckets.map((b) => `<tr><td>${esc(b.bucketLabel)}</td><td>${b.documentsCount}</td><td>${b.reportsCount}</td><td>${b.approvedReportsCount || 0}</td><td>${b.revisionCount || 0}</td><td>${b.avgCompletenessPercent || 0}%</td><td>${b.avgQualityScorePercent || 0}%</td><td>${b.meetingsCount}</td><td>${b.activitiesCount}</td><td>${(b.incomePaisa / 100).toFixed(2)}</td><td>${(b.expensePaisa / 100).toFixed(2)}</td></tr>`).join("")}
            </tbody></table>`}
      </section>

      <section class="card no-print">
        <h3 style="margin-top:0;">${bn ? "৪-স্তর ভূমিকা (RBAC), স্টোরেজ ও সেশন নিরাপত্তা" : "4-Tier RBAC, Storage Cap & Session Security"}</h3>
        <form id="adminConfigForm" class="grid">
          <div class="form-grid">
            <div>
              <label for="admRole">${bn ? "বর্তমান ভূমিকা" : "Workspace Role"}</label>
              <select id="admRole" ${role !== "SUPER_ADMIN" ? "disabled" : ""}>
                ${VALID_ROLES.map((r) => `<option value="${r}" ${role === r ? "selected" : ""}>${r}</option>`).join("")}
              </select>
            </div>
            <div>
              <label for="admSoftCap">${bn ? "স্টোরেজ সীমা (50-1024 MB)" : "Storage Soft Cap (MB)"}</label>
              <input id="admSoftCap" type="number" min="50" max="1024" value="${softLimitMb}" />
            </div>
            <div>
              <label for="admSessionTimeout">${bn ? "নিষ্ক্রিয় সেশন টাইমআউট (মিনিট)" : "Idle Session Timeout (min)"}</label>
              <input id="admSessionTimeout" type="number" min="5" max="1440" value="${sessionMins}" />
            </div>
          </div>
          <div style="display:flex;gap:14px;flex-wrap:wrap;">
            <label style="display:flex;align-items:center;gap:6px;"><input type="checkbox" style="width:auto;" id="admAutoBackup" ${state.profile?.autoBackupEnabled ? "checked" : ""} /> Auto Backup Check</label>
            <label style="display:flex;align-items:center;gap:6px;"><input type="checkbox" style="width:auto;" id="admAutoReminder" ${state.profile?.autoReportReminderEnabled !== false ? "checked" : ""} /> Auto Deadline Reminders</label>
            <label style="display:flex;align-items:center;gap:6px;"><input type="checkbox" style="width:auto;" id="admMaintAlerts" ${state.profile?.notifyMaintenance !== false ? "checked" : ""} /> Maintenance Alerts</label>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="submit" class="btn btn-primary btn-sm">${bn ? "সেটিংস সংরক্ষণ" : "Save Admin Settings"}</button>
            <button type="button" class="btn btn-outline btn-sm" id="btnAdminOpenQrScanner">${bn ? "কিউআর কোড স্ক্যানার (Wi-Fi ও ওয়েবসাইট)" : "QR Code Scanner (Wi-Fi & Public URL)"}</button>
            <button type="button" class="btn btn-outline btn-sm" id="btnRunAutoBackupCheck">${bn ? "ব্যাকআপ যাচাই চালান" : "Run Backup Check"}</button>
            <button type="button" class="btn btn-outline btn-sm" id="btnRunDeadlineCheck">${bn ? "সময়সীমা রিমাইন্ডার পাঠান" : "Send Deadline Reminders"}</button>
            <button type="button" class="btn btn-danger btn-sm" id="btnLockSessionNow">${bn ? "এখনই সেশন লক করুন" : "Lock Session Now"}</button>
          </div>
        </form>
      </section>

      <section class="grid grid-2 no-print">
        <section class="card card-accent" id="securityRulesAuditCard">
          <div class="list-head" style="align-items:center;">
            <h3 style="margin:0;">${bn ? "নিরাপত্তা নিয়ম অডিট (Security Audit)" : "Security Rules Audit"}</h3>
            <span class="badge ${securityAudit.scorePercent >= 90 ? "badge-success" : "badge-warn"}">${securityAudit.scorePercent}% (${securityAudit.passedCount}/${securityAudit.totalChecks})</span>
          </div>
          <p class="muted" style="margin:4px 0 8px;">${esc(securityAudit.statusLabel)}</p>
          <div class="grid">
            ${securityAudit.checks.map((chk) => `
              <div class="list-item">
                <div class="list-head">
                  <strong>${esc(chk.title)}</strong>
                  <span class="badge ${chk.passed ? "badge-success" : "badge-warn"}">${esc(chk.severity)}</span>
                </div>
                <div class="muted">${esc(chk.detail)}</div>
              </div>
            `).join("")}
          </div>
        </section>

        <section class="card" id="runtimeErrorMonitorCard">
          <div class="list-head" style="align-items:center;">
            <h3 style="margin:0;">${bn ? "রানটাইম ত্রুটি পর্যবেক্ষণ" : "Runtime Error Monitoring"} (${resolvedErrCount})</h3>
            ${resolvedErrCount > 0 ? `<button type="button" class="btn btn-outline btn-sm" id="btnClearRuntimeErrors">${bn ? "পরিষ্কার করুন" : "Clear"}</button>` : ""}
          </div>
          ${resolvedErrCount === 0
            ? `<p class="muted">${bn ? "বর্তমান সেশনে কোনো ক্লায়েন্ট-সাইড ত্রুটি ধরা পড়েনি।" : "No unhandled client errors recorded in this session."}</p>`
            : `<div class="grid">
                ${(state.runtimeErrors || []).slice(0, 10).map((err) => `
                  <div class="list-item">
                    <div class="list-head">
                      <strong>${esc(err.source || "WindowError")}</strong>
                      <span class="badge badge-danger">${esc(err.timeLabel || "")}</span>
                    </div>
                    <div class="muted">${esc(redactSensitiveText(err.message || "Unexpected error"))}</div>
                  </div>
                `).join("")}
              </div>`}
        </section>
      </section>

      <section class="card no-print">
        <div class="list-head" style="align-items:center;">
          <h3 style="margin:0;">${bn ? "অ্যাডমিন অ্যাক্টিভিটি ও নিরাপত্তা অডিট লগ" : "Admin Activity & Security Audit Logs"} (${filteredAudits.length}/${allAuditLogs.length})</h3>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <input id="adminAuditSearch" value="${esc(auditFilter.query)}" placeholder="${bn ? "লগ খুঁজুন..." : "Search audit logs..."}" style="max-width:220px;" />
            <select id="adminAuditModule" style="max-width:180px;">
              <option value="ALL">${bn ? "সকল মডিউল" : "All Modules"}</option>
              ${auditModules.map((m) => `<option value="${esc(m)}" ${auditFilter.module === m ? "selected" : ""}>${esc(m)}</option>`).join("")}
            </select>
          </div>
        </div>
        ${filteredAudits.length === 0
          ? `<p class="muted">${bn ? "কোনো ম্যাচিং অডিট লগ পাওয়া যায়নি।" : "No matching audit logs found."}</p>`
          : `<div class="grid" style="margin-top:10px;">
              ${filteredAudits.slice(0, 20).map((a) => `
                <div class="list-item">
                  <div class="list-head">
                    <strong>${esc(redactSensitiveText(a.summary || ""))}</strong>
                    <span class="badge">${esc(a.module || "GENERAL")} • ${esc(a.action || "ACTION")}</span>
                  </div>
                  <div class="muted">${esc(redactSensitiveText(a.actorEmail || "Admin"))} ${a.targetRef ? `• Ref: ${esc(a.targetRef)}` : ""}</div>
                </div>
              `).join("")}
            </div>`}
      </section>

      <section class="card no-print">
        <h3 style="margin-top:0;">${bn ? "সিস্টেম মেইনটেন্যান্স ও ত্রুটি লগ" : "System Maintenance & Error Logs"} (${state.data.systemLogs.length})</h3>
        ${state.data.systemLogs.length === 0
          ? `<p class="muted">${bn ? "কোনো সিস্টেম লগ নেই।" : "No maintenance logs recorded yet."}</p>`
          : `<div class="grid">${state.data.systemLogs.slice(0, 15).map((l) => `
              <div class="list-item">
                <div class="list-head">
                  <strong>[${esc(l.severity)}] ${esc(l.module)} (Retry #${Number(l.retryCount || 0)})</strong>
                  ${l.resolved
                    ? `<span class="badge badge-success">RESOLVED</span>`
                    : `<button type="button" class="btn btn-outline btn-sm" data-retry-log="${esc(l.id)}">Retry</button>`}
                </div>
                <div class="muted">${esc(redactSensitiveText(l.message))}</div>
              </div>`).join("")}</div>`}
      </section>

      <section class="card card-accent no-print" id="qaReleaseDashboardCard">
        <div class="list-head" style="align-items:center;">
          <div>
            <h3 style="margin:0;">${bn ? "চূড়ান্ত QA চেকলিস্ট ও প্রোডাকশন রিলিজ ড্যাশবোর্ড" : "Final QA Checklist & Production Release Dashboard"}</h3>
            <p class="muted" style="margin:4px 0 0;">${esc(releaseQa.releaseReadinessLabel)}</p>
          </div>
          <span class="badge ${releaseQa.readyForHandover ? "badge-success" : "badge-warn"}">v${esc(releaseQa.version)} (Build ${releaseQa.buildNumber})</span>
        </div>
        <div class="stat-pills" style="margin:10px 0;">
          <div class="stat-pill"><div class="muted">${bn ? "মোট ফিচার" : "Total Features"}</div><strong>${releaseQa.totalFeatures}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "বাস্তবায়িত" : "Implemented"}</div><strong>${releaseQa.implementedFeatures}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "পরীক্ষিত" : "Tested"}</div><strong>${releaseQa.testedFeatures}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "উত্তীর্ণ" : "Passed"}</div><strong>${releaseQa.passedTests}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "ব্যর্থ" : "Failed"}</div><strong>${releaseQa.failedTests}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "মুলতবি" : "Pending"}</div><strong>${releaseQa.pendingTests}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "গুরুতর বাগ" : "Critical Bugs"}</div><strong>${releaseQa.criticalBugsCount}</strong></div>
        </div>
        <div class="grid grid-2" style="margin-bottom:10px;">
          <div class="list-item"><span class="muted">Database</span><strong>${esc(releaseQa.databaseStatus)}</strong></div>
          <div class="list-item"><span class="muted">Web / PWA</span><strong>${esc(releaseQa.pwaReleaseStatus)}</strong></div>
          <div class="list-item"><span class="muted">Android Build</span><strong>${esc(releaseQa.androidBuildStatus)}</strong></div>
          <div class="list-item"><span class="muted">Backup SHA-256</span><strong>${esc(releaseQa.backupStatus)}</strong></div>
        </div>
        <div class="grid">
          ${releaseQa.checklist.map((item) => `
            <div class="list-item">
              <div class="list-head">
                <strong>${esc(item.module)}</strong>
                <span class="badge ${item.status === "PASSED" || item.status === "NOT_APPLICABLE" ? "badge-success" : (item.status === "FAILED" ? "badge-danger" : "badge-warn")}">${esc(item.status)}</span>
              </div>
              <div class="muted">${esc(item.detail)}</div>
            </div>
          `).join("")}
        </div>
        <div class="banner" style="margin-top:10px;">
          <div>
            <strong>${bn ? "অফলাইন বনাম অনলাইন ও রোলব্যাক নির্দেশনা" : "Offline vs Online Scope & Rollback Plan"}</strong>
            <div class="muted">${bn
              ? "অফলাইনে লোকাল লগইন, নোট/রেজিস্টার ড্রাফট, মান যাচাই ও ব্যাকআপ ভেরিফিকেশন চলে; Google সিঙ্ক, Cloud AI ও verify.html অনলাইনে চলে। রোলব্যাকের জন্য Firebase Hosting ভার্সন রোলব্যাক বা প্রি-রিস্টোর RECOVERY_POINT ব্যবহার করুন।"
              : "Offline covers local vault auth, drafts, quality validation & backup verify; Google sync, Cloud AI & verify.html require network. Use Firebase Hosting version rollback or RECOVERY_POINT backup restore for safe rollback."
            }</div>
          </div>
        </div>
      </section>
    </div>
  `;
}
