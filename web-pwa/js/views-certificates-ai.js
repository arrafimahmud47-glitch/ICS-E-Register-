import { PUBLIC_VERIFY_BASE_URL } from "./config.js";
import {
  AI_ASSISTANT_MODES,
  CERTIFICATE_CATEGORIES,
  CERTIFICATE_STYLES,
  buildDefaultCertificateTemplates,
  canIssueCertificateApplication,
  computeCertificateAnalytics,
  escHtml as esc,
  evaluateMonthlyCertificateEligibility,
  extractSuggestedDraft,
  inspectReportFormCompleteness,
  redactSensitiveText,
  renderQrCodeSvg
} from "./offline-sync.js";

export function renderSmartAiAssistantView({ state }) {
  const bn = state.lang === "bn";
  const ai = state.aiUi;
  const activeDraft = state.reportingUi?.draft || state.data.reports?.[0] || null;
  const formIssues = inspectReportFormCompleteness(activeDraft || {}, state.lang);
  const sessions = state.data.aiSessions || [];
  const activeSession = sessions.find((s) => s.id === ai.activeSessionId) || null;
  const turns = activeSession ? (activeSession.turns || []) : (ai.localTurns || []);

  const quickPrompts = bn
    ? [
        "নতুন মাসিক রিপোর্ট ও বাজেট বিবরণী কীভাবে পূরণ করবো?",
        "আমার বর্তমান রিপোর্টের ভাষা ও বিন্যাস পরিমার্জন করে দাও",
        "PDF ও Excel রিপোর্টের আয়-ব্যয় ও উদ্বৃত্ত হিসাব বুঝিয়ে দাও",
        "সক্রিয় ফর্মে কী কী তথ্য অসম্পূর্ণ বা ভুল আছে?"
      ]
    : [
        "Guide me through creating a monthly report and BDT budget ledger",
        "Polish the language, grammar, and formatting of my report summary",
        "Explain the PDF and Excel financial balance metrics in my workspace",
        "Check my active draft form for missing or inconsistent fields"
      ];

  return `
    <div class="grid">
      <section class="card hero-banner">
        <div class="list-head" style="align-items:center;">
          <div>
            <h2 style="margin:0;color:#fff;">${bn ? "স্মার্ট AI সহায়ক (E-Register)" : "Smart AI Assistant (E-Register)"}</h2>
            <p class="muted" style="margin:4px 0 0;">
              ${bn
                ? "ফিচার গাইড, বানান/বিন্যাস পরিমার্জন, রিপোর্ট সারসংক্ষেপ, PDF/Excel বিশ্লেষণ এবং ফর্ম পূর্ণতা যাচাই।"
                : "Feature guidance, bilingual spelling & formatting polish, report summaries, PDF/Excel analysis & form checks."}
            </p>
          </div>
          <button type="button" class="btn btn-gold btn-sm" id="btnAiNewSession">+ ${bn ? "নতুন কথোপকথন" : "New Thread"}</button>
        </div>
      </section>

      <section class="banner warn">
        <div>
          <strong>${bn ? "সুরক্ষা ও নিয়ন্ত্রণ নীতি:" : "Safety & Non-Autonomous Policy:"}</strong>
          <span>
            ${bn
              ? "AI কখনো নিজে থেকে রিপোর্ট জমা, অনুমোদন, সার্টিফিকেট ইস্যু বা কোনো তথ্য পরিবর্তন করবে না। ব্যক্তিগত তথ্য স্বয়ংক্রিয়ভাবে গোপন (Redact) করা হয়।"
              : "The assistant NEVER auto-submits reports, approves workflows, issues certificates, or modifies database records. Sensitive PII is redacted automatically."}
          </span>
        </div>
      </section>

      <section class="card card-accent">
        <div class="list-head" style="align-items:center;">
          <div>
            <strong>${bn ? "গোপনীয়তা ও প্রম্পট সম্মতি (Consent Gate)" : "Privacy & Context Processing Consent"}</strong>
            <div class="muted">
              ${bn
                ? "সক্রিয় করলে আপনার ওয়ার্কস্পেসের অ-শনাক্তযোগ্য সারাংশ (PII বাদ দিয়ে) বিশ্লেষণ করা হবে।"
                : "When enabled, non-identifying workspace metrics (with PII redacted) are analyzed to answer your prompt."}
            </div>
          </div>
          <label style="display:flex;align-items:center;gap:8px;width:auto;margin:0;cursor:pointer;">
            <input type="checkbox" id="chkAiPrivacyConsent" style="width:auto;" ${ai.consentAccepted ? "checked" : ""} />
            <span>${ai.consentAccepted ? (bn ? "সম্মতি সক্রিয়" : "Consent Enabled") : (bn ? "সম্মতি দিন" : "Enable Consent")}</span>
          </label>
        </div>
      </section>

      <section class="card">
        <div class="list-head" style="align-items:center;">
          <h3 style="margin:0;">${bn ? "সহায়ক মোড নির্বাচন করুন" : "Assistant Mode"}</h3>
          <span class="badge">${formIssues.length} ${bn ? "টি ফর্ম সতর্কতা" : "Form Alert(s)"}</span>
        </div>
        <div class="chip-row" style="margin-top:10px;">
          ${AI_ASSISTANT_MODES.map((m) => `
            <button type="button" class="chip ${ai.mode === m.key ? "active" : ""}" data-ai-mode="${m.key}">
              ${esc(bn ? m.labelBn : m.labelEn)}
            </button>
          `).join("")}
        </div>

        <div class="list-item" style="background:var(--surface-alt);margin-bottom:12px;">
          <div class="list-head">
            <strong>${bn ? "স্বয়ংক্রিয় ফর্ম পূর্ণতা ও হিসাব যাচাই" : "Live Draft Form Completeness Scanner"}</strong>
            <span class="badge ${formIssues.length === 0 ? "badge-success" : "badge-warn"}">
              ${formIssues.length === 0 ? (bn ? "সম্পূর্ণ" : "Complete") : (bn ? "পর্যালোচনা প্রয়োজন" : "Needs Attention")}
            </span>
          </div>
          ${formIssues.length === 0
            ? `<div class="muted">${bn ? "সক্রিয় রিপোর্ট ড্রাফটের শিরোনাম, সময়কাল, সারসংক্ষেপ ও আর্থিক হিসাব ঠিক রয়েছে।" : "Active report draft passed completeness and financial checks."}</div>`
            : `<ul style="margin:4px 0 0 18px;padding:0;">${formIssues.map((i) => `<li class="muted">${esc(i)}</li>`).join("")}</ul>`}
        </div>

        <div class="chip-row">
          ${quickPrompts.map((p) => `<button type="button" class="chip" data-ai-quick="${esc(p)}">${esc(p)}</button>`).join("")}
        </div>

        <form id="aiAssistantForm" class="grid">
          <div>
            <label for="aiPromptInput">${bn ? "আপনার প্রশ্ন বা পরিমার্জনের জন্য লেখা দিন" : "Ask a question or paste report text to improve"}</label>
            <textarea id="aiPromptInput" placeholder="${bn ? "যেমন: আমার মাসিক রিপোর্টের সারসংক্ষেপটি বাংলায় গুছিয়ে দাও..." : "e.g., Summarize my latest administrative report or check missing fields..."}">${esc(ai.promptText)}</textarea>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <button type="submit" class="btn btn-primary" id="btnAskAiAssistant" ${!ai.consentAccepted ? "disabled" : ""}>
              ${bn ? "AI সহায়তা নিন" : "Ask Smart Assistant"}
            </button>
            ${!ai.consentAccepted ? `<span class="muted">${bn ? "প্রশ্ন করতে প্রথমে উপরের সম্মতি সক্রিয় করুন।" : "Enable privacy consent above to send queries."}</span>` : ""}
          </div>
        </form>
      </section>

      <section class="card">
        <div class="list-head" style="align-items:center;">
          <h3 style="margin:0;">${bn ? "কথোপকথন ও প্রস্তাবিত ড্রাফট" : "Conversation & Suggested Drafts"}</h3>
          ${sessions.length > 0 ? `
            <select id="aiSessionSelect" style="width:auto;min-width:200px;">
              <option value="">${bn ? "সেশন নির্বাচন করুন" : "Select saved thread"}</option>
              ${sessions.map((s) => `<option value="${esc(s.id)}" ${ai.activeSessionId === s.id ? "selected" : ""}>${esc(s.title)} (${(s.turns || []).length})</option>`).join("")}
            </select>
          ` : ""}
        </div>

        ${turns.length === 0
          ? `<p class="muted" style="margin-top:10px;">${bn ? "এখনো কোনো প্রশ্ন পাঠানো হয়নি। উপরের দ্রুত বাটন বা ফর্ম ব্যবহার করুন।" : "No messages yet. Pick a quick prompt or enter your request above."}</p>`
          : `<div class="grid" style="margin-top:10px;">
              ${turns.map((turn, idx) => {
                const isUser = turn.role === "user";
                const suggested = turn.suggestedDraftText || extractSuggestedDraft(turn.text || "");
                return `
                  <div class="list-item" style="background:${isUser ? "var(--primary-soft)" : "var(--surface-alt)"};">
                    <div class="list-head">
                      <strong>${isUser ? (bn ? "আপনি" : "You") : (bn ? "E-Register স্মার্ট সহায়ক" : "E-Register Smart Assistant")}</strong>
                      <span class="badge">${esc(turn.mode || "GUIDE")} • ${esc(turn.timestampLabel || "")}</span>
                    </div>
                    <div style="white-space:pre-wrap;font-size:0.9rem;">${esc(turn.text)}</div>
                    ${(!isUser && suggested) ? `
                      <div class="card" style="margin-top:8px;border:1px dashed var(--accent);">
                        <div class="list-head">
                          <strong>${bn ? "প্রস্তাবিত ড্রাফট পাঠ্য (প্রয়োগের আগে যাচাই করুন)" : "Suggested Draft Text (Review Before Applying)"}</strong>
                          ${turn.appliedToDraft ? `<span class="badge badge-success">${bn ? "ড্রাফটে যুক্ত হয়েছে" : "Applied to Draft"}</span>` : ""}
                        </div>
                        <p style="margin:6px 0;font-size:0.88rem;white-space:pre-wrap;">${esc(suggested)}</p>
                        <button type="button" class="btn btn-gold btn-sm" data-ai-apply-idx="${idx}">
                          ${bn ? "নিশ্চিত করে রিপোর্ট ড্রাফটে যুক্ত করুন (জমা নয়)" : "Confirm & Apply to Report Draft (No Auto-Submit)"}
                        </button>
                      </div>
                    ` : ""}
                  </div>
                `;
              }).join("")}
            </div>`}
      </section>
    </div>
  `;
}

export function renderCertificateCenterView({ state, editable, approvable }) {
  const bn = state.lang === "bn";
  const certUi = state.certUi;
  const templates = [...buildDefaultCertificateTemplates(), ...(state.data.certificateTemplates || [])];
  const applications = state.data.certificateApplications || [];
  const approvals = state.data.certificateApprovals || [];
  const certificates = state.data.certificates || [];
  const versions = state.data.certificateVersions || [];
  const auditLogs = state.data.certificateAuditLogs || [];

  const analytics = computeCertificateAnalytics(applications, certificates);
  const elig = evaluateMonthlyCertificateEligibility({
    periodLabel: certUi.eligibilityPeriod || "2026-12",
    reports: state.data.reports || [],
    activities: state.data.activities || [],
    workspaceId: state.activeWorkspaceId || "default",
    lang: state.lang
  });

  const subTabs = [
    ["OVERVIEW", bn ? "ড্যাশবোর্ড ও পরিসংখ্যান" : "Overview & Analytics"],
    ["TEMPLATES", bn ? "টেমপ্লেট (৯ ক্যাটাগরি)" : "Templates (9 Categories)"],
    ["APPLY", bn ? "যোগ্যতা ও আবেদন" : "Eligibility & Apply"],
    ["APPROVALS", bn ? "অনুমোদন ও ইস্যু" : "Approvals & Issue"],
    ["ISSUED", bn ? "ইস্যুকৃত ও স্টুডিও" : "Issued & Studio"],
    ["AUDIT", bn ? "অডিট লগ" : "Audit Trail"]
  ];

  const activeCert = certificates.find((c) => c.id === certUi.selectedCertId) || certificates[0] || null;
  const activeCertVersions = activeCert ? versions.filter((v) => v.certificateId === activeCert.id).sort((a, b) => Number(b.versionNumber || 1) - Number(a.versionNumber || 1)) : [];
  const latestVersion = activeCertVersions[0] || {
    style: "CLASSIC",
    language: "bilingual",
    paperSize: "A4",
    orientation: "LANDSCAPE",
    primaryColorHex: "#0D3B66",
    accentColorHex: "#B8860B",
    borderStyle: "DOUBLE_GOLD",
    customSubtitle: "E-Register Verified Credential",
    headerNote: "E-Register",
    footerNote: "Verified via E-Register QR Ledger",
    showQrCode: true,
    showSignatures: true
  };
  const studio = certUi.studio || latestVersion;

  return `
    <div class="grid">
      <section class="card hero-banner no-print">
        <div class="list-head" style="align-items:center;">
          <div>
            <h2 style="margin:0;color:#fff;">${bn ? "স্মার্ট সার্টিফিকেট ম্যানেজমেন্ট সেন্টার" : "Smart Certificate Management Center"}</h2>
            <p class="muted" style="margin:4px 0 0;">
              ${bn
                ? "৯টি ক্যাটাগরি, মাসিক যোগ্যতা মূল্যায়ন, বহু-স্তর অনুমোদন ও স্বাক্ষর, ইস্যু-পরবর্তী কাস্টমাইজেশন এবং পাবলিক QR যাচাই।"
                : "9 categories, monthly eligibility engine, multi-level approval signatures, post-issue visual studio & public QR verification."}
            </p>
          </div>
          <span class="badge badge-success">${bn ? "স্বয়ংক্রিয় ইস্যু বন্ধ (নিরাপদ)" : "Auto-Issue Disabled (Safe)"}</span>
        </div>
      </section>

      <div class="chip-row no-print">
        ${subTabs.map(([k, label]) => `
          <button type="button" class="chip ${certUi.tab === k ? "active" : ""}" data-cert-tab="${k}">${esc(label)}</button>
        `).join("")}
      </div>

      ${certUi.tab === "OVERVIEW" ? renderCertOverviewTab({ bn, analytics, certificates, applications }) : ""}
      ${certUi.tab === "TEMPLATES" ? renderCertTemplatesTab({ bn, certUi, templates, editable }) : ""}
      ${certUi.tab === "APPLY" ? renderCertApplyTab({ bn, certUi, elig, templates, state, editable }) : ""}
      ${certUi.tab === "APPROVALS" ? renderCertApprovalsTab({ bn, certUi, applications, approvals, approvable }) : ""}
      ${certUi.tab === "ISSUED" ? renderCertIssuedAndStudioTab({ bn, certUi, certificates, activeCert, activeCertVersions, studio, approvable }) : ""}
      ${certUi.tab === "AUDIT" ? renderCertAuditTab({ bn, auditLogs }) : ""}
    </div>
  `;
}

function renderCertOverviewTab({ bn, analytics, certificates, applications }) {
  const mEntries = Object.entries(analytics.monthlyCounts || {});
  const cEntries = Object.entries(analytics.categoryCounts || {});
  return `
    <div class="grid">
      <section class="grid grid-4">
        <div class="card">
          <div class="muted">${bn ? "মোট ইস্যুকৃত (বৈধ)" : "Issued (Valid)"}</div>
          <div class="kpi-value">${analytics.totalIssued}</div>
        </div>
        <div class="card">
          <div class="muted">${bn ? "অনুমোদনের অপেক্ষায়" : "Pending Approval"}</div>
          <div class="kpi-value">${analytics.pendingApproval}</div>
        </div>
        <div class="card">
          <div class="muted">${bn ? "ইস্যুর জন্য প্রস্তুত" : "Approved (Ready)"}</div>
          <div class="kpi-value">${analytics.approvedReadyToIssue}</div>
        </div>
        <div class="card">
          <div class="muted">${bn ? "বাতিল / প্রতিস্থাপিত / প্রত্যাখ্যাত" : "Revoked / Rejected"}</div>
          <div class="kpi-value">${analytics.revokedOrSuperseded + analytics.rejectedApplications}</div>
        </div>
      </section>

      <section class="card card-accent">
        <div class="list-head" style="align-items:center;">
          <h3 style="margin:0;">${bn ? "মাসিক ও ক্যাটাগরিভিত্তিক পরিসংখ্যান" : "Monthly & Category Breakdown"}</h3>
          <button type="button" class="btn btn-outline btn-sm" id="btnExportCertHistoryCsv">${bn ? "সার্টিফিকেট তালিকা CSV" : "Export History CSV"}</button>
        </div>
        <div class="grid grid-2" style="margin-top:10px;">
          <div class="list-item">
            <strong>${bn ? "মাসিক ইস্যু সংখ্যা" : "Monthly Issuance"}</strong>
            ${mEntries.length === 0 ? `<div class="muted">${bn ? "এখনো কোনো সার্টিফিকেট ইস্যু হয়নি।" : "No certificates issued yet."}</div>` : mEntries.map(([m, n]) => `<div class="list-head"><span>${esc(m)}</span><span class="badge">${n}</span></div>`).join("")}
          </div>
          <div class="list-item">
            <strong>${bn ? "ক্যাটাগরি অনুযায়ী সংখ্যা" : "By Category"}</strong>
            ${cEntries.length === 0 ? `<div class="muted">${bn ? "ক্যাটাগরি পরিসংখ্যান খালি।" : "No category breakdown yet."}</div>` : cEntries.map(([c, n]) => {
              const cat = CERTIFICATE_CATEGORIES.find((x) => x.key === c);
              return `<div class="list-head"><span>${esc(cat ? (bn ? cat.labelBn : cat.labelEn) : c)}</span><span class="badge">${n}</span></div>`;
            }).join("")}
          </div>
        </div>
      </section>

      <section class="card">
        <h3 style="margin-top:0;">${bn ? "সাম্প্রতিক সার্টিফিকেট ও আবেদন" : "Recent Certificates & Applications"}</h3>
        ${certificates.length === 0 && applications.length === 0
          ? `<p class="muted">${bn ? "নতুন সার্টিফিকেট আবেদন শুরু করতে 'যোগ্যতা ও আবেদন' ট্যাবে যান।" : "Go to 'Eligibility & Apply' tab to submit a certificate application."}</p>`
          : `<div class="grid">${certificates.slice(0, 6).map((c) => `
              <div class="list-item">
                <div class="list-head">
                  <strong>${esc(c.certificateNumber)} • ${esc(c.recipientDisplayName)}</strong>
                  <span class="badge ${c.status === "ISSUED" ? "badge-success" : "badge-danger"}">${esc(c.status)}</span>
                </div>
                <div class="muted">${esc(c.title)} • ${esc(c.issuingDate)} • ${esc(c.verificationCode)}</div>
              </div>`).join("")}</div>`}
      </section>
    </div>
  `;
}

function renderCertTemplatesTab({ bn, certUi, templates, editable }) {
  const catFilter = certUi.templateCategoryFilter || "ALL";
  const filtered = templates.filter((t) => catFilter === "ALL" || t.category === catFilter);
  return `
    <div class="grid">
      ${editable ? `
      <section class="card card-accent">
        <h3 style="margin-top:0;">${bn ? "কাস্টম সার্টিফিকেট টেমপ্লেট তৈরি করুন" : "Create Custom Certificate Template"}</h3>
        <form id="certTemplateForm" class="grid">
          <div class="form-grid">
            <div>
              <label for="ctName">${bn ? "টেমপ্লেটের নাম *" : "Template Name *"}</label>
              <input id="ctName" required placeholder="${bn ? "যেমন: বার্ষিক শ্রেষ্ঠত্ব সনদ" : "e.g., Annual Excellence Award"}" />
            </div>
            <div>
              <label for="ctCategory">${bn ? "ক্যাটাগরি (৯টি)" : "Category (9 Types)"}</label>
              <select id="ctCategory">
                ${CERTIFICATE_CATEGORIES.map((c) => `<option value="${c.key}">${esc(bn ? c.labelBn : c.labelEn)}</option>`).join("")}
              </select>
            </div>
            <div>
              <label for="ctStyle">${bn ? "স্টাইল" : "Visual Style"}</label>
              <select id="ctStyle">
                ${CERTIFICATE_STYLES.map((s) => `<option value="${s.key}">${esc(bn ? s.labelBn : s.labelEn)}</option>`).join("")}
              </select>
            </div>
            <div>
              <label for="ctApprovals">${bn ? "প্রয়োজনীয় অনুমোদন সংখ্যা (১–৪)" : "Required Approvals (1–4)"}</label>
              <select id="ctApprovals">
                ${[1, 2, 3, 4].map((n) => `<option value="${n}">${n}</option>`).join("")}
              </select>
            </div>
            <div>
              <label for="ctTitleBn">${bn ? "বাংলা শিরোনাম *" : "Bengali Title *"}</label>
              <input id="ctTitleBn" required value="${bn ? "সম্মাননা ও কৃতিত্ব সনদপত্র" : "অর্জন সনদপত্র"}" />
            </div>
            <div>
              <label for="ctTitleEn">${bn ? "ইংরেজি শিরোনাম *" : "English Title *"}</label>
              <input id="ctTitleEn" required value="Certificate of Achievement" />
            </div>
          </div>
          <div class="form-grid">
            <div>
              <label for="ctBodyBn">${bn ? "বাংলা বিবরণ টেমপ্লেট" : "Bengali Body Template"}</label>
              <input id="ctBodyBn" placeholder="${bn ? "সফলভাবে সম্পন্ন করার স্বীকৃতিস্বরূপ..." : "Certificate citation text in Bengali"}" />
            </div>
            <div>
              <label for="ctBodyEn">${bn ? "ইংরেজি বিবরণ টেমপ্লেট" : "English Body Template"}</label>
              <input id="ctBodyEn" placeholder="Awarded in recognition of successful completion..." />
            </div>
          </div>
          <div>
            <button type="submit" class="btn btn-primary">${bn ? "টেমপ্লেট সংরক্ষণ করুন" : "Save Template"}</button>
          </div>
        </form>
      </section>` : ""}

      <section class="card">
        <div class="chip-row">
          <button type="button" class="chip ${catFilter === "ALL" ? "active" : ""}" data-ct-filter="ALL">${bn ? "সকল (৯ ক্যাটাগরি)" : "All (9 Categories)"}</button>
          ${CERTIFICATE_CATEGORIES.map((c) => `
            <button type="button" class="chip ${catFilter === c.key ? "active" : ""}" data-ct-filter="${c.key}">${esc(bn ? c.labelBn : c.labelEn)}</button>
          `).join("")}
        </div>
        <div class="grid grid-2">
          ${filtered.map((t) => {
            const cat = CERTIFICATE_CATEGORIES.find((c) => c.key === t.category);
            return `
              <div class="list-item" style="border-left:4px solid ${esc(t.primaryColorHex || "#0D3B66")};">
                <div class="list-head">
                  <strong>${esc(t.name)}</strong>
                  <span class="badge">${esc(t.style)} • ${esc(t.defaultPaperSize)}</span>
                </div>
                <div class="muted">${esc(cat ? (bn ? cat.labelBn : cat.labelEn) : t.category)} • ${bn ? "প্রয়োজনীয় অনুমোদন:" : "Approvals:"} ${Number(t.requiredApprovalsCount || 1)}</div>
                <div style="font-size:0.86rem;"><strong>${esc(t.titleBn)}</strong> / ${esc(t.titleEn)}</div>
                ${editable ? `
                  <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" class="btn btn-outline btn-sm" data-ct-use="${esc(t.id)}">${bn ? "আবেদনে ব্যবহার করুন" : "Use in Application"}</button>
                    ${!String(t.id).startsWith("preset_") ? `<button type="button" class="btn btn-danger btn-sm" data-ct-del="${esc(t.id)}">${bn ? "মুছুন" : "Delete"}</button>` : ""}
                  </div>` : ""}
              </div>
            `;
          }).join("")}
        </div>
      </section>
    </div>
  `;
}

function renderCertApplyTab({ bn, certUi, elig, templates, editable }) {
  const selectedTpl = templates.find((t) => t.id === certUi.applyDraft.templateId) || templates[0];
  return `
    <div class="grid">
      <section class="card card-accent">
        <div class="list-head" style="align-items:center;">
          <div>
            <h3 style="margin:0;">${bn ? "মাসিক সার্টিফিকেট যোগ্যতা মূল্যায়ন ইঞ্জিন" : "Monthly Certificate Eligibility Engine"}</h3>
            <p class="muted" style="margin:4px 0 0;">
              ${bn
                ? "রিপোর্ট জমা দিলেই স্বয়ংক্রিয়ভাবে সার্টিফিকেট ইস্যু হয় না। প্রথমে অনুমোদিত রিপোর্ট ও অগ্রগতি স্কোর যাচাই করুন।"
                : "Report submission NEVER auto-issues certificates. Evaluate verified reports and milestones first."}
            </p>
          </div>
          <div style="display:flex;gap:8px;align-items:center;">
            <input id="certEligPeriod" style="width:130px;" value="${esc(certUi.eligibilityPeriod || "2026-12")}" placeholder="YYYY-MM" />
            <span class="badge ${elig.eligible ? "badge-success" : "badge-warn"}">${elig.score}/100</span>
          </div>
        </div>
        <div class="list-item" style="background:var(--surface-alt);margin-top:10px;">
          <strong>${esc(bn ? elig.summaryBn : elig.summaryEn)}</strong>
          <ul style="margin:4px 0 0 18px;padding:0;">
            ${elig.criteriaBreakdown.map((c) => `<li class="muted">${esc(c)}</li>`).join("")}
          </ul>
          <div class="muted">${bn ? "প্রস্তাবিত ক্যাটাগরি:" : "Suggested Category:"} <strong>${esc(elig.suggestedCategory)}</strong> ${elig.matchingReportId ? `• ${bn ? "সংযুক্ত রিপোর্ট:" : "Linked Report:"} <code>${esc(elig.matchingReportId)}</code>` : ""} • <code>autoIssueBlocked=true</code></div>
        </div>
      </section>

      ${editable ? `
      <section class="card">
        <h3 style="margin-top:0;">${bn ? "নতুন সার্টিফিকেট আবেদন জমা দিন (Pending)" : "Submit Certificate Application (Pending Approval)"}</h3>
        <form id="certApplicationForm" class="grid">
          <div class="form-grid">
            <div>
              <label for="caTemplate">${bn ? "টেমপ্লেট" : "Template"}</label>
              <select id="caTemplate">
                ${templates.map((t) => `<option value="${esc(t.id)}" ${selectedTpl?.id === t.id ? "selected" : ""}>${esc(t.name)}</option>`).join("")}
              </select>
            </div>
            <div>
              <label for="caCategory">${bn ? "ক্যাটাগরি" : "Category"}</label>
              <select id="caCategory">
                ${CERTIFICATE_CATEGORIES.map((c) => `<option value="${c.key}" ${(certUi.applyDraft.category || elig.suggestedCategory) === c.key ? "selected" : ""}>${esc(bn ? c.labelBn : c.labelEn)}</option>`).join("")}
              </select>
            </div>
            <div>
              <label for="caRecipientName">${bn ? "প্রাপকের নাম *" : "Recipient Display Name *"}</label>
              <input id="caRecipientName" required value="${esc(certUi.applyDraft.recipientDisplayName)}" placeholder="${bn ? "পূর্ণ নাম লিখুন" : "Recipient full name"}" />
            </div>
            <div>
              <label for="caOrgUnit">${bn ? "শাখা / দপ্তর / ইউনিট" : "Unit / Department"}</label>
              <input id="caOrgUnit" value="${esc(certUi.applyDraft.recipientOrgUnit)}" placeholder="${bn ? "যেমন: কেন্দ্রীয় প্রশিক্ষণ ইউনিট" : "e.g., Training Unit"}" />
            </div>
            <div>
              <label for="caTitle">${bn ? "সার্টিফিকেটের শিরোনাম *" : "Certificate Title *"}</label>
              <input id="caTitle" required value="${esc(certUi.applyDraft.title || (bn ? selectedTpl?.titleBn : selectedTpl?.titleEn) || "")}" />
            </div>
            <div>
              <label for="caPeriod">${bn ? "সময়কাল (Period Label) *" : "Period Label *"}</label>
              <input id="caPeriod" required value="${esc(certUi.applyDraft.periodLabel || certUi.eligibilityPeriod || "2026-12")}" />
            </div>
            <div>
              <label for="caReqApprovals">${bn ? "প্রয়োজনীয় অনুমোদন (১–৪)" : "Required Approvals (1–4)"}</label>
              <select id="caReqApprovals">
                ${[1, 2, 3, 4].map((n) => `<option value="${n}" ${Number(certUi.applyDraft.requiredApprovalsCount || selectedTpl?.requiredApprovalsCount || 1) === n ? "selected" : ""}>${n}</option>`).join("")}
              </select>
            </div>
          </div>
          <div>
            <label for="caSummary">${bn ? "অর্জন ও কার্যক্রমের বিবরণ" : "Achievement Citation / Summary"}</label>
            <textarea id="caSummary" placeholder="${bn ? "সার্টিফিকেটে প্রদর্শনের জন্য মূল অর্জনের বিবরণ লিখুন..." : "Citation text describing verified completion or achievement..."}">${esc(certUi.applyDraft.achievementSummary)}</textarea>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <button type="submit" class="btn btn-primary">${bn ? "আবেদন জমা দিন (অনুমোদনের জন্য)" : "Submit Pending Application"}</button>
            <span class="muted">${bn ? "জমা দেওয়ার পর 'অনুমোদন ও ইস্যু' ট্যাবে স্বাক্ষর ও অনুমোদন সম্পন্ন করতে হবে।" : "After submission, approvals & signature capture happen in the Approvals tab."}</span>
          </div>
        </form>
      </section>` : ""}
    </div>
  `;
}

function renderCertApprovalsTab({ bn, certUi, applications, approvals, approvable }) {
  const pendingOrReady = applications.filter((a) => ["PENDING", "APPROVED"].includes(String(a.status || "").toUpperCase()));
  const targetApp = pendingOrReady.find((a) => a.id === certUi.reviewAppId) || pendingOrReady[0] || null;
  const appApprovals = targetApp ? approvals.filter((a) => a.applicationId === targetApp.id) : [];
  const issueCheck = targetApp ? canIssueCertificateApplication(targetApp, approvals) : { ok: false };

  return `
    <div class="grid">
      <section class="card card-accent">
        <h3 style="margin-top:0;">${bn ? "বহু-স্তর অনুমোদন ও স্বাক্ষর ইনবক্স" : "Multi-Level Approval & Signature Inbox"}</h3>
        ${pendingOrReady.length === 0
          ? `<p class="muted">${bn ? "অনুমোদনের অপেক্ষায় কোনো আবেদন নেই।" : "No pending or ready-to-issue applications."}</p>`
          : `<div class="grid">
              ${pendingOrReady.map((app) => {
                const status = String(app.status || "PENDING").toUpperCase();
                const isSel = targetApp?.id === app.id;
                return `
                  <div class="list-item" style="border-color:${isSel ? "var(--primary)" : "var(--border)"};">
                    <div class="list-head">
                      <div>
                        <strong>${esc(app.recipientDisplayName)}</strong> — ${esc(app.title)}
                        <div class="muted">${esc(app.category)} • ${esc(app.periodLabel)} • ${bn ? "যোগ্যতা স্কোর:" : "Eligibility:"} ${Number(app.eligibilityScore || 0)}/100</div>
                        <div class="muted">${bn ? "অনুমোদন অগ্রগতি:" : "Approvals:"} ${Number(app.approvalsCompletedCount || 0)}/${Number(app.requiredApprovalsCount || 1)}</div>
                      </div>
                      <span class="badge ${status === "APPROVED" ? "badge-success" : "badge-warn"}">${esc(status)}</span>
                    </div>
                    <div style="display:flex;gap:8px;flex-wrap:wrap;">
                      <button type="button" class="btn btn-outline btn-sm" data-capp-select="${esc(app.id)}">${bn ? "পর্যালোচনা ও স্বাক্ষর" : "Review & Sign"}</button>
                      ${(approvable && status === "APPROVED") ? `
                        <button type="button" class="btn btn-gold btn-sm" data-capp-issue="${esc(app.id)}">${bn ? "সার্টিফিকেট ইস্যু ও QR তৈরি করুন" : "Issue Certificate & QR"}</button>
                      ` : ""}
                    </div>
                  </div>
                `;
              }).join("")}
            </div>`}
      </section>

      ${(targetApp && approvable) ? `
      <section class="card">
        <h3 style="margin-top:0;">${bn ? "অনুমোদন ও ডিজিটাল স্বাক্ষর রেকর্ড" : "Record Signed Approval / Rejection"} — ${esc(targetApp.recipientDisplayName)}</h3>
        ${appApprovals.length > 0 ? `
          <div class="grid" style="margin-bottom:12px;">
            ${appApprovals.map((ap) => `
              <div class="list-item" style="background:var(--surface-alt);">
                <div class="list-head">
                  <strong>Level ${Number(ap.levelIndex || 1)}: ${esc(ap.approverName)} (${esc(ap.approverDesignation)})</strong>
                  <span class="badge ${ap.decision === "APPROVED" ? "badge-success" : "badge-danger"}">${esc(ap.decision)}</span>
                </div>
                <div class="muted">${esc(ap.signedDate)} ${ap.decisionNote ? `• ${esc(ap.decisionNote)}` : ""}</div>
                ${ap.signatureImageData ? `<img src="${esc(ap.signatureImageData)}" alt="Signature" class="sig-img" style="margin:4px 0 0;" />` : ""}
              </div>
            `).join("")}
          </div>` : ""}

        <form id="certApprovalForm" class="grid">
          <input type="hidden" id="capAppId" value="${esc(targetApp.id)}" />
          <div class="form-grid">
            <div>
              <label for="capLevel">${bn ? "অনুমোদনের স্তর (Level)" : "Approval Level"}</label>
              <select id="capLevel">
                ${[1, 2, 3, 4].map((n) => `<option value="${n}" ${(appApprovals.length + 1) === n ? "selected" : ""}>Level ${n}</option>`).join("")}
              </select>
            </div>
            <div>
              <label for="capApproverName">${bn ? "অনুমোদনকারীর নাম *" : "Approver Name *"}</label>
              <input id="capApproverName" required value="${esc(certUi.approvalDraft.approverName)}" placeholder="${bn ? "যেমন: মো. আব্দুল্লাহ" : "Approver Full Name"}" />
            </div>
            <div>
              <label for="capDesignation">${bn ? "পদবি / দায়িত্ব *" : "Designation *"}</label>
              <input id="capDesignation" required value="${esc(certUi.approvalDraft.approverDesignation)}" placeholder="${bn ? "যেমন: প্রোগ্রাম ডিরেক্টর" : "e.g., Program Director"}" />
            </div>
            <div>
              <label for="capDecision">${bn ? "সিদ্ধান্ত" : "Decision"}</label>
              <select id="capDecision">
                <option value="APPROVED">${bn ? "অনুমোদিত (APPROVED)" : "APPROVED"}</option>
                <option value="REJECTED">${bn ? "প্রত্যাখ্যাত (REJECTED)" : "REJECTED"}</option>
              </select>
            </div>
            <div>
              <label for="capSigFile">${bn ? "স্বাক্ষরের ছবি (ঐচ্ছিক, স্বয়ংক্রিয় কম্প্রেসড)" : "Signature Image (Optional, Auto-Compressed)"}</label>
              <input id="capSigFile" type="file" accept="image/png,image/jpeg,image/webp" />
            </div>
            <div>
              <label for="capNote">${bn ? "মন্তব্য / নোট" : "Decision Note"}</label>
              <input id="capNote" value="${esc(certUi.approvalDraft.decisionNote)}" placeholder="${bn ? "ঐচ্ছিক অনুমোদন বা বাতিলের কারণ" : "Optional note or rejection reason"}" />
            </div>
          </div>
          ${certUi.approvalDraft.signatureImageData ? `
            <div><img src="${esc(certUi.approvalDraft.signatureImageData)}" alt="Preview Signature" class="sig-img" /></div>
          ` : ""}
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <button type="submit" class="btn btn-primary">${bn ? "অনুমোদন ও স্বাক্ষর সংরক্ষণ করুন" : "Save Approval & Signature"}</button>
            ${issueCheck.ok ? `<button type="button" class="btn btn-gold" data-capp-issue="${esc(targetApp.id)}">${bn ? "এখনই সার্টিফিকেট ইস্যু করুন" : "Issue Certificate Now"}</button>` : `<span class="muted">${esc(bn ? issueCheck.reasonBn : issueCheck.reasonEn)}</span>`}
          </div>
        </form>
      </section>` : ""}
    </div>
  `;
}

function renderCertIssuedAndStudioTab({ bn, certificates, activeCert, activeCertVersions, studio, approvable }) {
  if (!activeCert) {
    return `
      <section class="card">
        <p class="muted">${bn ? "এখনো কোনো সার্টিফিকেট ইস্যু করা হয়নি। 'যোগ্যতা ও আবেদন' এবং 'অনুমোদন ও ইস্যু' ধাপ সম্পন্ন করে সার্টিফিকেট ইস্যু করুন।" : "No certificates issued yet. Complete Application and Approval steps first."}</p>
      </section>
    `;
  }

  const verifyUrl = `${PUBLIC_VERIFY_BASE_URL}?code=${encodeURIComponent(activeCert.verificationCode || "")}`;
  const styleMeta = CERTIFICATE_STYLES.find((s) => s.key === studio.style) || CERTIFICATE_STYLES[0];
  const primaryHex = studio.primaryColorHex || styleMeta.primaryHex;
  const accentHex = studio.accentColorHex || styleMeta.accentHex;
  const showBn = studio.language === "bn" || studio.language === "bilingual";
  const showEn = studio.language === "en" || studio.language === "bilingual";
  const catMeta = CERTIFICATE_CATEGORIES.find((c) => c.key === activeCert.category);
  const qrSvg = studio.showQrCode !== false ? renderQrCodeSvg(verifyUrl, { sizePx: 96, darkColor: primaryHex }) : "";
  const isRevoked = activeCert.status === "REVOKED";
  const isSuperseded = activeCert.status === "SUPERSEDED";
  const sheetOrientation = studio.orientation === "PORTRAIT" ? "portrait" : "landscape";
  const sheetPaper = studio.paperSize === "A5" ? "A5" : "A4";

  return `
    <div class="grid">
      <style>
        @media print {
          @page { size: ${sheetPaper} ${sheetOrientation}; margin: 10mm; }
        }
      </style>

      <section class="card no-print">
        <div class="list-head" style="align-items:center;">
          <h3 style="margin:0;">${bn ? "ইস্যুকৃত সার্টিফিকেট তালিকা" : "Issued Certificates"} (${certificates.length})</h3>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="btn btn-primary btn-sm" id="btnPrintCertSheet">${bn ? "প্রিন্ট / PDF সংরক্ষণ" : "Print / Save PDF"}</button>
            <a class="btn btn-outline btn-sm" href="/verify.html?code=${encodeURIComponent(activeCert.verificationCode || "")}" target="_blank" rel="noopener noreferrer">${bn ? "পাবলিক যাচাই খুলুন" : "Open Public Verify"}</a>
          </div>
        </div>
        <div class="chip-row" style="margin-top:10px;">
          ${certificates.map((c) => `
            <button type="button" class="chip ${c.id === activeCert.id ? "active" : ""}" data-cert-select="${esc(c.id)}">
              ${esc(c.certificateNumber)} • ${esc(c.recipientDisplayName)} (${esc(c.status)})
            </button>
          `).join("")}
        </div>
      </section>

      <section class="card card-accent no-print">
        <div class="list-head" style="align-items:center;">
          <div>
            <h3 style="margin:0;">${bn ? "ইস্যু-পরবর্তী কাস্টমাইজেশন স্টুডিও (Immutable Versioning)" : "Post-Issue Design Customization Studio"}</h3>
            <div class="muted">${bn ? "মূল প্রাপক, ইস্যু তারিখ ও SHA-256 অপরিবর্তনীয় থাকে; লেআউট পরিবর্তন আলাদা সংস্করণে সংরক্ষিত হয়।" : "Core issued identity, date, signatures & SHA-256 remain immutable; visual edits save as separate versions."}</div>
          </div>
          <span class="badge">v${activeCertVersions.length > 0 ? Number(activeCertVersions[0].versionNumber || 1) : 1}</span>
        </div>

        <form id="certStudioForm" class="grid" style="margin-top:10px;">
          <div class="form-grid">
            <div>
              <label for="stStyle">${bn ? "টেমপ্লেট স্টাইল" : "Visual Style"}</label>
              <select id="stStyle">
                ${CERTIFICATE_STYLES.map((s) => `<option value="${s.key}" ${studio.style === s.key ? "selected" : ""}>${esc(bn ? s.labelBn : s.labelEn)}</option>`).join("")}
              </select>
            </div>
            <div>
              <label for="stLang">${bn ? "ভাষা" : "Language"}</label>
              <select id="stLang">
                <option value="bilingual" ${studio.language === "bilingual" ? "selected" : ""}>Bilingual (বাংলা + English)</option>
                <option value="bn" ${studio.language === "bn" ? "selected" : ""}>বাংলা (Bengali)</option>
                <option value="en" ${studio.language === "en" ? "selected" : ""}>English</option>
              </select>
            </div>
            <div>
              <label for="stPaper">${bn ? "কাগজের মাপ" : "Paper Size"}</label>
              <select id="stPaper">
                <option value="A4" ${studio.paperSize === "A4" ? "selected" : ""}>A4</option>
                <option value="A5" ${studio.paperSize === "A5" ? "selected" : ""}>A5</option>
              </select>
            </div>
            <div>
              <label for="stOrient">${bn ? "ওরিয়েন্টেশন" : "Orientation"}</label>
              <select id="stOrient">
                <option value="LANDSCAPE" ${studio.orientation === "LANDSCAPE" ? "selected" : ""}>Landscape</option>
                <option value="PORTRAIT" ${studio.orientation === "PORTRAIT" ? "selected" : ""}>Portrait</option>
              </select>
            </div>
            <div>
              <label for="stPrimaryColor">${bn ? "প্রাথমিক রঙ (Hex)" : "Primary Color"}</label>
              <input id="stPrimaryColor" type="color" value="${esc(primaryHex)}" style="height:40px;padding:4px;" />
            </div>
            <div>
              <label for="stAccentColor">${bn ? "অ্যাকসেন্ট রঙ (Hex)" : "Accent Color"}</label>
              <input id="stAccentColor" type="color" value="${esc(accentHex)}" style="height:40px;padding:4px;" />
            </div>
          </div>
          <div class="form-grid">
            <div>
              <label for="stHeaderNote">${bn ? "হেডার টেক্সট" : "Header Text"}</label>
              <input id="stHeaderNote" value="${esc(studio.headerNote || "E-Register")}" />
            </div>
            <div>
              <label for="stSubtitle">${bn ? "উপ-শিরোনাম" : "Custom Subtitle"}</label>
              <input id="stSubtitle" value="${esc(studio.customSubtitle || "E-Register Verified Credential")}" />
            </div>
            <div>
              <label for="stFooterNote">${bn ? "ফুটার নোট" : "Footer Note"}</label>
              <input id="stFooterNote" value="${esc(studio.footerNote || "Verified via E-Register QR Ledger")}" />
            </div>
          </div>
          <div style="display:flex;gap:16px;flex-wrap:wrap;align-items:center;">
            <label style="display:flex;align-items:center;gap:6px;width:auto;margin:0;"><input type="checkbox" id="stShowQr" style="width:auto;" ${studio.showQrCode !== false ? "checked" : ""} /> ${bn ? "QR কোড দেখান" : "Show QR Code"}</label>
            <label style="display:flex;align-items:center;gap:6px;width:auto;margin:0;"><input type="checkbox" id="stShowSig" style="width:auto;" ${studio.showSignatures !== false ? "checked" : ""} /> ${bn ? "স্বাক্ষর দেখান" : "Show Signatures"}</label>
            <button type="submit" class="btn btn-primary btn-sm">${bn ? "ডিজাইন সংস্করণ সংরক্ষণ করুন" : "Save Customization Version"}</button>
          </div>
        </form>

        ${approvable ? `
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px;padding-top:10px;border-top:1px solid var(--border);">
            ${activeCert.status === "ISSUED" ? `
              <button type="button" class="btn btn-danger btn-sm" id="btnRevokeCert">${bn ? "সার্টিফিকেট বাতিল (Revoke)" : "Revoke Certificate"}</button>
              <button type="button" class="btn btn-outline btn-sm" id="btnSupersedeCert">${bn ? "প্রতিস্থাপিত (Superseded) চিহ্নিত করুন" : "Mark Superseded"}</button>
            ` : `<span class="badge badge-danger">${esc(activeCert.status)} ${activeCert.revokedReason ? `— ${esc(activeCert.revokedReason)}` : ""}</span>`}
          </div>
        ` : ""}
      </section>

      <section class="cert-print-frame" style="border:6px double ${esc(primaryHex)};outline:2px solid ${esc(accentHex)};outline-offset:-12px;background:#ffffff;color:#0f172a;padding:28px;border-radius:10px;position:relative;overflow:hidden;">
        ${(isRevoked || isSuperseded) ? `
          <div style="position:absolute;top:18px;right:-34px;transform:rotate(25deg);background:#b42318;color:#fff;padding:6px 46px;font-weight:700;letter-spacing:1px;">
            ${esc(activeCert.status)}
          </div>
        ` : ""}
        <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;border-bottom:2px solid ${esc(accentHex)};padding-bottom:10px;">
          <div style="display:flex;align-items:center;gap:10px;">
            <img src="/icons/icon-192.png" alt="E-Register" width="44" height="44" style="border-radius:8px;" />
            <div>
              <div style="font-weight:700;font-size:1.05rem;color:${esc(primaryHex)};">${esc(studio.headerNote || "E-Register")}</div>
              <div style="font-size:0.8rem;color:#475569;">${esc(studio.customSubtitle || "E-Register Verified Credential")}</div>
            </div>
          </div>
          <div style="text-align:right;font-size:0.8rem;color:#334155;">
            <div><strong>No:</strong> ${esc(activeCert.certificateNumber)}</div>
            <div><strong>Date:</strong> ${esc(activeCert.issuingDate)}</div>
            <div><strong>Code:</strong> ${esc(activeCert.verificationCode)}</div>
          </div>
        </div>

        <div style="text-align:center;margin:20px 0 14px;">
          <div style="font-size:0.78rem;text-transform:uppercase;letter-spacing:1.4px;color:${esc(accentHex)};font-weight:700;">
            ${esc(catMeta ? (bn ? `${catMeta.labelBn} • ${catMeta.labelEn}` : catMeta.labelEn) : activeCert.category)}
          </div>
          ${showBn ? `<h2 style="margin:6px 0 2px;color:${esc(primaryHex)};">${esc(catMeta?.defaultTitleBn || activeCert.title)}</h2>` : ""}
          ${showEn ? `<h3 style="margin:2px 0 10px;color:#1e293b;">${esc(activeCert.title || catMeta?.defaultTitleEn || "Certificate")}</h3>` : ""}
          <p style="margin:8px 0 4px;color:#475569;font-size:0.9rem;">${bn ? "সসম্মানে প্রদান করা হচ্ছে:" : "Proudly Presented To"}</p>
          <div style="font-size:1.55rem;font-weight:700;color:${esc(primaryHex)};border-bottom:2px solid ${esc(accentHex)};display:inline-block;padding:4px 28px;">
            ${esc(activeCert.recipientDisplayName)}
          </div>
          ${activeCert.recipientOrgUnit ? `<div style="margin-top:4px;font-size:0.88rem;color:#475569;">${esc(activeCert.recipientOrgUnit)}</div>` : ""}
          <p style="max-width:680px;margin:12px auto 0;font-size:0.95rem;color:#1e293b;">
            ${esc(activeCert.description || (catMeta ? (bn ? `${catMeta.labelBn} কার্যক্রম সফলভাবে সম্পন্ন করার স্বীকৃতিস্বরূপ।` : `In recognition of verified ${catMeta.labelEn} completion.`) : ""))}
          </p>
        </div>

        <div style="display:flex;justify-content:space-between;align-items:flex-end;gap:18px;flex-wrap:wrap;margin-top:20px;padding-top:12px;border-top:1px solid #cbd5e1;">
          <div style="flex:1;min-width:240px;">
            ${studio.showSignatures !== false ? `
              <div class="sig-grid" style="margin-top:0;">
                ${(activeCert.approverSignatures || []).map((sig) => `
                  <div class="sig-box" style="min-height:76px;">
                    ${sig.signatureImageData ? `<img src="${esc(sig.signatureImageData)}" alt="Signature" class="sig-img" />` : `<div class="sig-line"></div>`}
                    <strong style="font-size:0.82rem;">${esc(sig.approverName)}</strong>
                    <span style="font-size:0.75rem;color:#475569;">${esc(sig.approverDesignation)} • ${esc(sig.signedDate)}</span>
                  </div>
                `).join("")}
              </div>
            ` : ""}
          </div>
          ${qrSvg ? `
            <div style="text-align:center;">
              <div style="display:inline-block;padding:4px;border:1px solid #cbd5e1;border-radius:6px;background:#fff;">${qrSvg}</div>
              <div style="font-size:0.7rem;color:#475569;margin-top:2px;">${esc(activeCert.verificationCode)}</div>
            </div>
          ` : ""}
        </div>

        <div class="print-footer" style="display:flex;justify-content:space-between;flex-wrap:wrap;gap:6px;text-align:left;">
          <span>${esc(studio.footerNote || "Verified via E-Register QR Ledger")}</span>
          <span style="font-family:monospace;">SHA-256: ${esc((activeCert.sha256Digest || "").slice(0, 28))}…</span>
        </div>
      </section>
    </div>
  `;
}

function renderCertAuditTab({ bn, auditLogs }) {
  return `
    <section class="card">
      <h3 style="margin-top:0;">${bn ? "অপরিবর্তনীয় সার্টিফিকেট অডিট লগ (Append-Only)" : "Append-Only Certificate Audit Trail"}</h3>
      ${auditLogs.length === 0
        ? `<p class="muted">${bn ? "এখনো কোনো সার্টিফিকেট অডিট লগ নেই।" : "No certificate audit entries recorded yet."}</p>`
        : `<div class="grid">
            ${auditLogs.map((a) => `
              <div class="list-item">
                <div class="list-head">
                  <strong>${esc(redactSensitiveText(a.summary))}</strong>
                  <span class="badge">${esc(a.action)} • ${esc(a.targetType)}</span>
                </div>
                <div class="muted">${esc(a.actorLabel || "Administrator")} • Target: ${esc(a.targetId || "")}</div>
              </div>
            `).join("")}
          </div>`}
    </section>
  `;
}
