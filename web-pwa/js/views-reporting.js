import {
  computeFinancialReportSummary,
  escHtml as esc,
  evaluateReportQuality,
  filterLibraryBooks,
  isValidWorkflowTransition,
  validateFinancialReport,
  validateLibraryBookCounts
} from "./offline-sync.js";
import { APP_VERSION } from "./config.js";

export const REPORT_TEMPLATE_PRESETS = [
  {
    key: "STANDARD_ADMIN",
    labelBn: "স্ট্যান্ডার্ড প্রশাসনিক প্রতিবেদন",
    labelEn: "Standard Administrative Report",
    periodType: "MONTHLY",
    sections: ["MEETINGS", "EDUCATION", "LIBRARY", "FINANCE", "WELFARE", "TRAVEL", "DOCUMENTS", "COMMENTS", "SIGNATURES"]
  },
  {
    key: "FINANCE_LIBRARY",
    labelBn: "আর্থিক ও পাঠাগার বিবরণী",
    labelEn: "Financial & Library Return",
    periodType: "MONTHLY",
    sections: ["LIBRARY", "FINANCE", "WELFARE", "SIGNATURES"]
  },
  {
    key: "ANNUAL_REGISTER",
    labelBn: "বার্ষিক পূর্ণাঙ্গ রেজিস্টার",
    labelEn: "Annual Comprehensive Register",
    periodType: "ANNUAL",
    sections: ["MEETINGS", "EDUCATION", "LIBRARY", "FINANCE", "WELFARE", "TRAVEL", "DOCUMENTS", "COMMENTS", "SIGNATURES"]
  },
  {
    key: "MEETING_WELFARE",
    labelBn: "সভা ও ছাত্রকল্যাণ সংক্ষিপ্ত",
    labelEn: "Meeting & Welfare Brief",
    periodType: "WEEKLY",
    sections: ["MEETINGS", "EDUCATION", "WELFARE", "COMMENTS", "SIGNATURES"]
  }
];

export const LIBRARY_CATEGORIES = [
  "General Reference",
  "Academic & Textbook",
  "Administrative Manual",
  "Research & Archive",
  "Periodicals",
  "Digital Media"
];

function fmtBdt(paisa) {
  return (Number(paisa || 0) / 100).toFixed(2);
}

export function createDefaultReportDraft(state) {
  const bn = state.lang === "bn";
  const today = new Date().toISOString().slice(0, 10);
  const ws = state.data.workspaces.find((w) => w.id === state.activeWorkspaceId) || state.data.workspaces[0];
  return {
    id: "",
    title: bn ? "মাসিক প্রশাসনিক প্রতিবেদন" : "Monthly Administrative Report",
    refNumber: `RPT-${Date.now().toString().slice(-5)}`,
    workspaceId: ws?.id || "default",
    workspaceName: ws?.name || state.profile?.workspaceName || "Central Register",
    reportLevel: ws?.level || "CENTRAL",
    periodType: "MONTHLY",
    periodLabel: today.slice(0, 7),
    startDate: `${today.slice(0, 8)}01`,
    endDate: today,
    status: "DRAFT",
    templateKey: "STANDARD_ADMIN",
    includedSections: [...REPORT_TEMPLATE_PRESETS[0].sections],
    meetingsCount: 0,
    totalAggregateAttendance: 0,
    meetingHighlights: "",
    eduSessionsCount: 0,
    eduTarget: 0,
    eduAchieved: 0,
    eduNotes: "",
    booksAvailable: state.data.libraryBooks.reduce((s, b) => s + Number(b.availableCopies || 0), 0),
    booksIssued: state.data.libraryBooks.reduce((s, b) => s + Number(b.issuedCopies || 0), 0),
    booksReturned: state.data.libraryBooks.reduce((s, b) => s + Number(b.returnedCopies || 0), 0),
    damagedOrMissingBooks: state.data.libraryBooks.reduce((s, b) => s + Number(b.damagedOrMissingCopies || 0), 0),
    openingBalancePaisa: 0,
    incomeEntries: [
      { category: bn ? "সাধারণ অনুদান ও ফি" : "General Fees & Grants", budgetAllocationPaisa: 0, openingBalancePaisa: 0, receivedAmountPaisa: 0, outstandingPaisa: 0, receiptRef: "" }
    ],
    expenseEntries: [
      { category: bn ? "কার্যালয় ও ব্যবস্থাপনা" : "Office & Administration", amountPaisa: 0, paymentDate: today, description: "", receiptRef: "" }
    ],
    welfareAllocationPaisa: 0,
    welfareNotes: "",
    travelTripsCount: 0,
    travelDaysCount: 0,
    travelExpensePaisa: 0,
    travelNotes: "",
    attachmentRefs: [],
    challengesFaced: "",
    opportunitiesIdentified: "",
    proposedActions: "",
    generalSummary: "",
    isRevision: false,
    revisionNote: "",
    reviewerComments: "",
    signatureConfigs: defaultWebSignatures(state.lang)
  };
}

export function defaultWebSignatures(lang = "bn") {
  return lang === "bn"
    ? [
        { designationLabel: "প্রস্তুতকারীর স্বাক্ষর", authorizedSignatory: "", signatureImageRef: "", signedDate: "", approvalStatus: "PENDING" },
        { designationLabel: "পর্যালোচনাকারীর স্বাক্ষর", authorizedSignatory: "", signatureImageRef: "", signedDate: "", approvalStatus: "PENDING" },
        { designationLabel: "অনুমোদনকারীর স্বাক্ষর", authorizedSignatory: "", signatureImageRef: "", signedDate: "", approvalStatus: "PENDING" }
      ]
    : [
        { designationLabel: "Prepared By", authorizedSignatory: "", signatureImageRef: "", signedDate: "", approvalStatus: "PENDING" },
        { designationLabel: "Reviewed By", authorizedSignatory: "", signatureImageRef: "", signedDate: "", approvalStatus: "PENDING" },
        { designationLabel: "Approved By", authorizedSignatory: "", signatureImageRef: "", signedDate: "", approvalStatus: "PENDING" }
      ];
}

export function renderReportingEngineView({ state, editable, approvable }) {
  const bn = state.lang === "bn";
  const ui = state.reportingUi;
  const draft = ui.draft;
  const reports = state.data.reports.filter((r) => !state.activeWorkspaceId || r.workspaceId === state.activeWorkspaceId);
  const selectedReport = ui.previewReportId
    ? reports.find((r) => r.id === ui.previewReportId) || draft
    : draft;
  const valRes = validateFinancialReport(draft);
  const fin = valRes.summary;
  const pFin = computeFinancialReportSummary(selectedReport);
  const qc = evaluateReportQuality(draft, state.data.reports || [], state.lang);
  const actorRole = String(state.profile?.role || "ADMIN").toUpperCase();
  const aiSuggestion = String(ui.aiPolishSuggestion || "").trim();
  const hasSection = (sec) => (draft.includedSections || []).includes(sec);

  return `
    <div class="grid">
      <section class="card card-accent no-print">
        <div class="list-head" style="align-items:center;">
          <div>
            <h2 style="margin:0;">${bn ? "ই-রেজিস্টার রিপোর্টিং ইঞ্জিন ও প্রিন্ট কেন্দ্র" : "E-Register Reporting Engine & Print Center"}</h2>
            <p class="muted" style="margin:4px 0 0;">${bn ? "সাপ্তাহিক/মাসিক/বার্ষিক/কাস্টম প্রতিবেদন • স্বয়ংক্রিয় আর্থিক যাচাই • স্বাক্ষর ও A4 প্রিন্ট" : "Weekly/Monthly/Annual/Custom reports • Auto financial validation • Configurable signatures & A4 PDF"}</p>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="btn btn-primary btn-sm" id="btnNewReportDraft">+ ${bn ? "নতুন প্রতিবেদন" : "New Report"}</button>
            <button type="button" class="btn btn-gold btn-sm" id="btnPrintSheet">${bn ? "A4 প্রিন্ট / PDF" : "Print / A4 PDF"}</button>
            <button type="button" class="btn btn-outline btn-sm" id="btnExportReportXls">${bn ? "Excel (.xls)" : "Export .xls"}</button>
            <button type="button" class="btn btn-outline btn-sm" id="btnExportReportCsv">${bn ? "CSV (BOM)" : "Export CSV"}</button>
            <button type="button" class="btn btn-outline btn-sm" id="btnDownloadJson">${bn ? "JSON ব্যাকআপ" : "JSON Backup"}</button>
          </div>
        </div>
      </section>

      ${editable ? `
      <section class="card no-print">
        <div class="list-head">
          <h3 style="margin:0;">${draft.id ? (bn ? "প্রতিবেদন সম্পাদনা" : "Edit Report") : (bn ? "প্রতিবেদন তৈরি করুন" : "Create Configurable Report")}</h3>
          <span class="badge ${draft.status === "APPROVED" ? "badge-success" : "badge-warn"}">${esc(draft.status)}</span>
        </div>

        <div class="chip-row" style="margin-top:10px;">
          ${REPORT_TEMPLATE_PRESETS.map((tpl) => `
            <button type="button" class="chip ${draft.templateKey === tpl.key ? "active" : ""}" data-rpt-tpl="${tpl.key}">
              ${esc(bn ? tpl.labelBn : tpl.labelEn)}
            </button>`).join("")}
        </div>

        <div class="chip-row">
          ${["MEETINGS", "EDUCATION", "LIBRARY", "FINANCE", "WELFARE", "TRAVEL", "DOCUMENTS", "COMMENTS", "SIGNATURES"].map((sec) => `
            <button type="button" class="chip ${hasSection(sec) ? "active" : ""}" data-rpt-sec="${sec}">${esc(sec)}</button>
          `).join("")}
        </div>

        <form id="reportBuilderForm" class="grid">
          <div class="form-grid">
            <div><label for="rptTitle">${bn ? "শিরোনাম *" : "Report Title *"}</label><input id="rptTitle" required value="${esc(draft.title)}" /></div>
            <div><label for="rptRef">${bn ? "রেফারেন্স নং" : "Reference No."}</label><input id="rptRef" value="${esc(draft.refNumber)}" /></div>
            <div>
              <label for="rptPeriodType">${bn ? "সময়কালের ধরন" : "Period Type"}</label>
              <select id="rptPeriodType">
                ${["WEEKLY", "MONTHLY", "ANNUAL", "CUSTOM"].map((p) => `<option value="${p}" ${draft.periodType === p ? "selected" : ""}>${p}</option>`).join("")}
              </select>
            </div>
            <div><label for="rptStart">${bn ? "শুরুর তারিখ" : "Start Date"}</label><input id="rptStart" type="date" value="${esc(draft.startDate)}" /></div>
            <div><label for="rptEnd">${bn ? "শেষ তারিখ" : "End Date"}</label><input id="rptEnd" type="date" value="${esc(draft.endDate)}" /></div>
            <div>
              <label for="rptStatus">${bn ? "অনুমোদন অবস্থা" : "Workflow Status"}</label>
              <select id="rptStatus" ${!approvable && draft.status === "APPROVED" ? "disabled" : ""}>
                ${["DRAFT", "SUBMITTED", "UNDER_REVIEW", "APPROVED", "RETURNED_FOR_CORRECTION"].map((st) => `
                  <option value="${st}" ${draft.status === st ? "selected" : ""} ${st === "APPROVED" && !approvable ? "disabled" : ""}>${st}</option>
                `).join("")}
              </select>
            </div>
          </div>

          <div class="list-item">
            <div class="list-head" style="align-items:center;">
              <label for="rptGeneralSummary" style="margin:0;">${bn ? "সাধারণ প্রশাসনিক সারসংক্ষেপ" : "General Administrative Summary"}</label>
              <button type="button" class="btn btn-outline btn-sm" id="btnInlineAiPolish">${bn ? "AI ভাষা ও বিন্যাস উন্নয়ন" : "AI Polish Language"}</button>
            </div>
            <textarea id="rptGeneralSummary" placeholder="${bn ? "মাসিক/সাপ্তাহিক কার্যক্রমের সংক্ষিপ্ত বিবরণ লিখুন..." : "Write a clear summary of administrative outcomes..."}">${esc(draft.generalSummary || "")}</textarea>
            ${aiSuggestion ? `
              <div class="banner" id="aiPolishPreviewBox" style="margin:6px 0 0;">
                <div style="flex:1;">
                  <strong>${bn ? "AI প্রস্তাবিত পাঠ্য (খসড়ায় যোগ করতে নিশ্চিত করুন)" : "AI Suggested Polish (Confirm to apply)"}</strong>
                  <div class="muted" style="margin-top:4px;">${esc(aiSuggestion)}</div>
                </div>
                <div style="display:flex;gap:6px;flex-wrap:wrap;">
                  <button type="button" class="btn btn-primary btn-sm" id="btnApplyAiPolish">${bn ? "খসড়ায় প্রয়োগ করুন" : "Apply Polish"}</button>
                  <button type="button" class="btn btn-outline btn-sm" id="btnDismissAiPolish">${bn ? "বাতিল" : "Dismiss"}</button>
                </div>
              </div>` : ""}
            <div class="form-grid" style="margin-top:6px;">
              <label style="display:flex;align-items:center;gap:6px;margin:0;cursor:pointer;">
                <input type="checkbox" id="rptIsRevision" style="width:auto;" ${draft.isRevision ? "checked" : ""} />
                <span>${bn ? "সংশোধিত প্রতিবেদন (Revision)" : "Mark as Revision"}</span>
              </label>
              <input id="rptRevisionNote" value="${esc(draft.revisionNote || "")}" placeholder="${bn ? "সংশোধনের কারণ (প্রযোজ্য ক্ষেত্রে)" : "Revision reason (required if revision)"}" />
              <input id="rptReviewerComments" value="${esc(draft.reviewerComments || "")}" placeholder="${bn ? "পর্যালোচকের মন্তব্য" : "Reviewer comments"}" />
            </div>
          </div>

          ${hasSection("MEETINGS") ? `
          <div class="list-item">
            <strong>${bn ? "সভা ও সমষ্টিগত উপস্থিতি" : "Meetings & Aggregate Attendance"}</strong>
            <div class="form-grid">
              <div><label for="rptMeetingsCount">${bn ? "মোট সভা" : "Meetings Held"}</label><input id="rptMeetingsCount" type="number" min="0" value="${Number(draft.meetingsCount || 0)}" /></div>
              <div><label for="rptAttendance">${bn ? "মোট উপস্থিতি (সমষ্টিগত)" : "Total Aggregate Attendance"}</label><input id="rptAttendance" type="number" min="0" value="${Number(draft.totalAggregateAttendance || 0)}" /></div>
              <div><label for="rptMeetingNotes">${bn ? "কার্যবিবরণী ও সিদ্ধান্ত সারসংক্ষেপ" : "Minutes & Decisions Summary"}</label><input id="rptMeetingNotes" value="${esc(draft.meetingHighlights)}" /></div>
            </div>
          </div>` : ""}

          ${hasSection("EDUCATION") ? `
          <div class="list-item">
            <strong>${bn ? "শিক্ষা ও প্রশিক্ষণ কার্যক্রম" : "Educational Activity Summary"}</strong>
            <div class="form-grid">
              <div><label for="rptEduSessions">${bn ? "মোট সেশন" : "Sessions"}</label><input id="rptEduSessions" type="number" min="0" value="${Number(draft.eduSessionsCount || 0)}" /></div>
              <div><label for="rptEduTarget">${bn ? "লক্ষ্যমাত্রা" : "Target"}</label><input id="rptEduTarget" type="number" min="0" value="${Number(draft.eduTarget || 0)}" /></div>
              <div><label for="rptEduAchieved">${bn ? "অর্জিত" : "Achieved"}</label><input id="rptEduAchieved" type="number" min="0" value="${Number(draft.eduAchieved || 0)}" /></div>
              <div><label for="rptEduNotes">${bn ? "মন্তব্য" : "Notes"}</label><input id="rptEduNotes" value="${esc(draft.eduNotes)}" /></div>
            </div>
          </div>` : ""}

          ${hasSection("LIBRARY") ? `
          <div class="list-item">
            <div class="list-head">
              <strong>${bn ? "পাঠাগার ও বই সারসংক্ষেপ" : "Library & Book Summary"}</strong>
              <button type="button" class="btn btn-outline btn-sm" id="btnSyncLibraryTotals">${bn ? "তালিকা থেকে সিঙ্ক করুন" : "Sync from Library Inventory"}</button>
            </div>
            <div class="form-grid">
              <div><label for="rptBooksAvail">${bn ? "উপলব্ধ কপি" : "Available"}</label><input id="rptBooksAvail" type="number" min="0" value="${Number(draft.booksAvailable || 0)}" /></div>
              <div><label for="rptBooksIssued">${bn ? "ইস্যুকৃত" : "Issued"}</label><input id="rptBooksIssued" type="number" min="0" value="${Number(draft.booksIssued || 0)}" /></div>
              <div><label for="rptBooksRet">${bn ? "ফেরত" : "Returned"}</label><input id="rptBooksRet" type="number" min="0" value="${Number(draft.booksReturned || 0)}" /></div>
              <div><label for="rptBooksDamaged">${bn ? "ক্ষতিগ্রস্ত / হারানো" : "Damaged / Missing"}</label><input id="rptBooksDamaged" type="number" min="0" value="${Number(draft.damagedOrMissingBooks || 0)}" /></div>
            </div>
          </div>` : ""}

          ${hasSection("FINANCE") ? `
          <div class="list-item">
            <div class="list-head">
              <strong>${bn ? "আর্থিক বিবরণী ও স্বয়ংক্রিয় হিসাব যাচাই" : "Financial Statement & Automatic Validation"}</strong>
              <span class="badge ${valRes.valid ? "badge-success" : "badge-warn"}">
                ${valRes.valid ? (bn ? "হিসাব নির্ভুল ✓" : "Arithmetic Verified ✓") : (bn ? `${valRes.issues.length}টি সতর্কতা` : `${valRes.issues.length} Warning(s)`)}
              </span>
            </div>
            <div class="form-grid">
              <div><label for="rptOpeningBdt">${bn ? "পূর্ববর্তী জের (BDT)" : "Previous Balance (BDT)"}</label><input id="rptOpeningBdt" type="number" step="0.01" min="0" value="${fmtBdt(draft.openingBalancePaisa)}" /></div>
              <div class="stat-pill"><div class="muted">${bn ? "বাজেট বরাদ্দ" : "Budget Allocation"}</div><strong>${fmtBdt(fin.totalBudgetAllocationPaisa)} ৳</strong></div>
              <div class="stat-pill"><div class="muted">${bn ? "মোট আয়" : "Total Income"}</div><strong>${fmtBdt(fin.totalIncomePaisa)} ৳</strong></div>
              <div class="stat-pill"><div class="muted">${bn ? "বকেয়া" : "Outstanding"}</div><strong>${fmtBdt(fin.totalOutstandingPaisa)} ৳</strong></div>
              <div class="stat-pill"><div class="muted">${bn ? "মোট ব্যয়" : "Total Expense"}</div><strong>${fmtBdt(fin.totalExpensePaisa)} ৳</strong></div>
              <div class="stat-pill"><div class="muted">${fin.surplusOrDeficitPaisa < 0 ? (bn ? "ঘাটতি" : "Deficit") : (bn ? "উদ্বৃত্ত" : "Surplus")}</div><strong>${fmtBdt(fin.surplusOrDeficitPaisa)} ৳</strong></div>
              <div class="stat-pill"><div class="muted">${bn ? "সমাপনী জের" : "Closing Balance"}</div><strong>${fmtBdt(fin.closingBalancePaisa)} ৳</strong></div>
            </div>
            ${!valRes.valid ? `<div class="banner warn" style="margin:6px 0;">${valRes.issues.map((x) => `<div>• ${esc(bn ? x.messageBn : x.messageEn)}</div>`).join("")}</div>` : ""}

            <div class="list-head" style="margin-top:6px;">
              <span class="muted">${bn ? "আয়ের খাতসমূহ (বাজেট, প্রাপ্ত ও বকেয়া)" : "Income Categories (Budget, Received & Outstanding)"}</span>
              <button type="button" class="btn btn-outline btn-sm" id="btnAddIncomeRow">+ ${bn ? "আয় খাত" : "Add Income"}</button>
            </div>
            ${(draft.incomeEntries || []).map((row, idx) => `
              <div class="form-grid" data-inc-row="${idx}">
                <input data-inc-field="category" data-idx="${idx}" value="${esc(row.category)}" placeholder="Category" />
                <input data-inc-field="budgetBdt" data-idx="${idx}" type="number" step="0.01" min="0" value="${fmtBdt(row.budgetAllocationPaisa)}" placeholder="Budget" />
                <input data-inc-field="receivedBdt" data-idx="${idx}" type="number" step="0.01" min="0" value="${fmtBdt(row.receivedAmountPaisa)}" placeholder="Received" />
                <input data-inc-field="outstandingBdt" data-idx="${idx}" type="number" step="0.01" min="0" value="${fmtBdt(row.outstandingPaisa)}" placeholder="Outstanding" />
              </div>`).join("")}

            <div class="list-head" style="margin-top:6px;">
              <span class="muted">${bn ? "ব্যয়ের খাতসমূহ" : "Expenditure Categories"}</span>
              <button type="button" class="btn btn-outline btn-sm" id="btnAddExpenseRow">+ ${bn ? "ব্যয় খাত" : "Add Expense"}</button>
            </div>
            ${(draft.expenseEntries || []).map((row, idx) => `
              <div class="form-grid" data-exp-row="${idx}">
                <input data-exp-field="category" data-idx="${idx}" value="${esc(row.category)}" placeholder="Category" />
                <input data-exp-field="amountBdt" data-idx="${idx}" type="number" step="0.01" min="0" value="${fmtBdt(row.amountPaisa)}" placeholder="Amount (BDT)" />
                <input data-exp-field="description" data-idx="${idx}" value="${esc(row.description)}" placeholder="Voucher / Details" />
              </div>`).join("")}
          </div>` : ""}

          ${(hasSection("WELFARE") || hasSection("TRAVEL")) ? `
          <div class="list-item">
            <strong>${bn ? "ছাত্রকল্যাণ ও সাধারণ প্রশাসনিক সফর" : "Student Welfare & General Admin Travel"}</strong>
            <div class="form-grid">
              <div><label for="rptWelfareBdt">${bn ? "কল্যাণ ব্যয় (BDT)" : "Welfare Expenditure (BDT)"}</label><input id="rptWelfareBdt" type="number" step="0.01" min="0" value="${fmtBdt(draft.welfareAllocationPaisa)}" /></div>
              <div><label for="rptWelfareNotes">${bn ? "কল্যাণ বিবরণ" : "Welfare Summary"}</label><input id="rptWelfareNotes" value="${esc(draft.welfareNotes)}" /></div>
              <div><label for="rptTravelTrips">${bn ? "সফর সংখ্যা" : "Travel Trips"}</label><input id="rptTravelTrips" type="number" min="0" value="${Number(draft.travelTripsCount || 0)}" /></div>
              <div><label for="rptTravelDays">${bn ? "সফর দিবস" : "Travel Days"}</label><input id="rptTravelDays" type="number" min="0" value="${Number(draft.travelDaysCount || 0)}" /></div>
              <div><label for="rptTravelExpBdt">${bn ? "সফর ব্যয় (BDT)" : "Travel Expense (BDT)"}</label><input id="rptTravelExpBdt" type="number" step="0.01" min="0" value="${fmtBdt(draft.travelExpensePaisa)}" /></div>
              <div><label for="rptTravelNotes">${bn ? "সফরের উদ্দেশ্য ও নোট" : "Travel Notes"}</label><input id="rptTravelNotes" value="${esc(draft.travelNotes)}" /></div>
            </div>
          </div>` : ""}

          ${hasSection("COMMENTS") ? `
          <div class="list-item">
            <strong>${bn ? "মন্তব্য, সমস্যা ও সুপারিশ" : "Comments, Issues & Recommendations"}</strong>
            <div class="form-grid">
              <div><label for="rptChallenges">${bn ? "সমস্যাবলি" : "Issues / Challenges"}</label><input id="rptChallenges" value="${esc(draft.challengesFaced)}" /></div>
              <div><label for="rptProposals">${bn ? "সুপারিশ ও পরবর্তী পদক্ষেপ" : "Recommendations"}</label><input id="rptProposals" value="${esc(draft.proposedActions)}" /></div>
              <div><label for="rptDocRefs">${bn ? "সংযুক্ত নথি রেফারেন্স (কমা দিয়ে)" : "Document Refs (comma-separated)"}</label><input id="rptDocRefs" value="${esc((draft.attachmentRefs || []).join(", "))}" /></div>
            </div>
          </div>` : ""}

          ${hasSection("SIGNATURES") ? `
          <div class="list-item">
            <div class="list-head">
              <strong>${bn ? "স্বাক্ষর ব্যবস্থাপনা (কনফিগারেবল)" : "Configurable Signature Sections"}</strong>
              <button type="button" class="btn btn-outline btn-sm" id="btnAddSigEntry">+ ${bn ? "স্বাক্ষর ঘর যোগ" : "Add Signatory"}</button>
            </div>
            ${(draft.signatureConfigs || []).map((sig, idx) => `
              <div class="form-grid" style="border-top:1px solid var(--border);padding-top:8px;">
                <input data-sig-field="designationLabel" data-idx="${idx}" value="${esc(sig.designationLabel)}" placeholder="Designation" />
                <input data-sig-field="authorizedSignatory" data-idx="${idx}" value="${esc(sig.authorizedSignatory)}" placeholder="Authorized Name" />
                <input data-sig-field="signedDate" data-idx="${idx}" type="date" value="${esc(sig.signedDate)}" />
                <select data-sig-field="approvalStatus" data-idx="${idx}">
                  ${["PENDING", "APPROVED", "REJECTED"].map((s) => `<option value="${s}" ${sig.approvalStatus === s ? "selected" : ""}>${s}</option>`).join("")}
                </select>
                <label class="btn btn-outline btn-sm" style="margin:0;cursor:pointer;">
                  ${sig.signatureImageRef ? (bn ? "ছবি পরিবর্তন ✓" : "Change Img ✓") : (bn ? "স্বাক্ষর ছবি" : "Sig Image")}
                  <input type="file" accept="image/png,image/jpeg" data-sig-file="${idx}" style="display:none;" />
                </label>
                <button type="button" class="btn btn-danger btn-sm" data-sig-del="${idx}">✕</button>
              </div>`).join("")}
          </div>` : ""}

          <div class="list-item" id="reportQualityControlCard" style="border-left:4px solid ${qc.isReadyForSubmission ? "var(--success)" : "var(--warning)"};">
            <div class="list-head" style="align-items:center;">
              <strong>${bn ? "প্রতিবেদন মান নিয়ন্ত্রণ (Report Quality Control)" : "Report Quality Control"}</strong>
              <div style="display:flex;gap:6px;flex-wrap:wrap;">
                <span class="badge ${qc.qualityScore >= 75 ? "badge-success" : "badge-warn"}">Quality: ${qc.qualityScore}/100</span>
                <span class="badge">${bn ? "পূর্ণতা" : "Completeness"}: ${qc.completenessPercent}%</span>
              </div>
            </div>
            ${qc.blockingErrors.length > 0 ? `<div class="banner warn" style="margin:4px 0;"><div>${qc.blockingErrors.map((err) => `<div>• ${esc(err)}</div>`).join("")}</div></div>` : ""}
            ${qc.warnings.length > 0 ? `<div class="muted">${qc.warnings.map((w) => `• ${esc(w)}`).join("<br/>")}</div>` : ""}
            ${qc.missingSections.length > 0 ? `<div class="muted">${bn ? "অসম্পূর্ণ বিভাগ:" : "Missing sections:"} ${esc(qc.missingSections.join(", "))}</div>` : `<div class="muted" style="color:var(--success);">${bn ? "সকল আবশ্যিক ও মান যাচাই সম্পন্ন ✓" : "All required & quality checks passed ✓"}</div>`}
          </div>

          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <button type="submit" class="btn btn-primary">${bn ? "প্রতিবেদন সংরক্ষণ করুন" : "Save Report"}</button>
            ${["SUBMITTED", "UNDER_REVIEW", "RETURNED_FOR_CORRECTION", "APPROVED"].map((target) => {
              if (target === draft.status) return "";
              const allowed = isValidWorkflowTransition(draft.status, target, actorRole);
              if (!allowed) return "";
              return `<button type="button" class="btn ${target === "APPROVED" ? "btn-gold" : "btn-outline"} btn-sm" data-rpt-transition="${target}">${esc(target)}</button>`;
            }).join("")}
          </div>
        </form>
      </section>` : ""}

      <section class="card no-print">
        <h3 style="margin-top:0;">${bn ? `সংরক্ষিত প্রতিবেদন তালিকা (${reports.length})` : `Saved Reports (${reports.length})`}</h3>
        ${reports.length === 0
          ? `<p class="muted">${bn ? "কোনো প্রতিবেদন তৈরি করা হয়নি।" : "No reports saved yet."}</p>`
          : `<div class="grid">${reports.map((r) => `
              <div class="list-item">
                <div class="list-head">
                  <div>
                    <strong>${esc(r.title)} (${esc(r.refNumber)})</strong>
                    <div class="muted">${esc(r.periodType)} • ${esc(r.startDate || r.periodLabel || "")} .. ${esc(r.endDate || "")}</div>
                  </div>
                  <div style="display:flex;gap:6px;flex-wrap:wrap;">
                    <span class="badge ${r.status === "APPROVED" ? "badge-success" : "badge-warn"}">${esc(r.status)}</span>
                    <button type="button" class="btn btn-outline btn-sm" data-rpt-select="${esc(r.id)}">${bn ? "প্রিভিউ / প্রিন্ট" : "Preview / Print"}</button>
                    ${editable ? `<button type="button" class="btn btn-outline btn-sm" data-rpt-edit="${esc(r.id)}">${bn ? "সম্পাদনা" : "Edit"}</button>` : ""}
                  </div>
                </div>
              </div>`).join("")}</div>`}
      </section>

      <section class="print-sheet">
        <div style="text-align:center;border-bottom:2px solid #0C3468;padding-bottom:8px;margin-bottom:12px;">
          <h2 style="margin:0;color:#0C3468;">E-Register — ${esc(selectedReport.title || (bn ? "প্রশাসনিক প্রতিবেদন" : "Administrative Report"))}</h2>
          <div style="font-size:0.86rem;">${esc(selectedReport.refNumber || "")} • ${esc(selectedReport.workspaceName || "")} • ${esc(selectedReport.periodType || "MONTHLY")} (${esc(selectedReport.startDate || "")} .. ${esc(selectedReport.endDate || "")}) • ${esc(selectedReport.status || "DRAFT")}</div>
        </div>
        <table class="print-table">
          <thead><tr><th>#</th><th>${bn ? "বিভাগ" : "Section"}</th><th>${bn ? "পরিমাপ / টাকা" : "Metric / Amount"}</th><th>${bn ? "বিস্তারিত" : "Details"}</th></tr></thead>
          <tbody>
            <tr><td>1</td><td>${bn ? "সভা ও উপস্থিতি" : "Meetings & Attendance"}</td><td>${Number(selectedReport.meetingsCount || 0)} / ${Number(selectedReport.totalAggregateAttendance || 0)}</td><td>${esc(selectedReport.meetingHighlights || "-")}</td></tr>
            <tr><td>2</td><td>${bn ? "শিক্ষা কার্যক্রম" : "Education"}</td><td>${Number(selectedReport.eduSessionsCount || 0)} (${Number(selectedReport.eduAchieved || 0)}/${Number(selectedReport.eduTarget || 0)})</td><td>${esc(selectedReport.eduNotes || "-")}</td></tr>
            <tr><td>3</td><td>${bn ? "পাঠাগার সারসংক্ষেপ" : "Library"}</td><td>${Number(selectedReport.booksAvailable || 0)} avail / ${Number(selectedReport.booksIssued || 0)} issued</td><td>Ret: ${Number(selectedReport.booksReturned || 0)} | Dam/Miss: ${Number(selectedReport.damagedOrMissingBooks || 0)}</td></tr>
            <tr><td>4</td><td>${bn ? "আয় ও বাজেট" : "Income & Budget"}</td><td>${fmtBdt(pFin.totalIncomePaisa)} BDT</td><td>Budget: ${fmtBdt(pFin.totalBudgetAllocationPaisa)} | Outst: ${fmtBdt(pFin.totalOutstandingPaisa)} | Open: ${fmtBdt(pFin.openingBalancePaisa)}</td></tr>
            <tr><td>5</td><td>${bn ? "ব্যয় ও উদ্বৃত্ত/ঘাটতি" : "Expense & Surplus/Deficit"}</td><td>${fmtBdt(pFin.totalExpensePaisa)} BDT</td><td>${pFin.surplusOrDeficitPaisa < 0 ? "Deficit" : "Surplus"}: ${fmtBdt(pFin.surplusOrDeficitPaisa)} | Closing: ${fmtBdt(pFin.closingBalancePaisa)} BDT</td></tr>
            <tr><td>6</td><td>${bn ? "কল্যাণ ও সফর" : "Welfare & Admin Travel"}</td><td>${Number(selectedReport.travelTripsCount || 0)} trips / ${Number(selectedReport.travelDaysCount || 0)}d</td><td>Travel: ${fmtBdt(selectedReport.travelExpensePaisa)} BDT | Welfare: ${fmtBdt(selectedReport.welfareAllocationPaisa)} BDT</td></tr>
            <tr><td>7</td><td>${bn ? "সারসংক্ষেপ ও সুপারিশ" : "Summary & Notes"}</td><td>${selectedReport.isRevision ? "Revision" : "Original"}</td><td>${esc(selectedReport.generalSummary || "")} ${esc(selectedReport.challengesFaced || "")} ${esc(selectedReport.proposedActions || "")}</td></tr>
          </tbody>
        </table>
        <div class="sig-grid">
          ${(selectedReport.signatureConfigs || defaultWebSignatures(state.lang)).map((sig) => `
            <div class="sig-box">
              ${sig.signatureImageRef && sig.signatureImageRef.startsWith("data:image/")
                ? `<img src="${sig.signatureImageRef}" alt="Signature" class="sig-img" />`
                : `<div class="sig-line"></div>`}
              <strong>${esc(sig.designationLabel)}</strong>
              <div>${esc(sig.authorizedSignatory || "____________________")}</div>
              <div class="muted">${esc(sig.approvalStatus || "PENDING")} ${sig.signedDate ? `• ${esc(sig.signedDate)}` : ""}</div>
            </div>`).join("")}
        </div>
        <div class="print-footer">E-Register v${APP_VERSION} • Generated ${new Date().toISOString().slice(0, 10)}</div>
      </section>
    </div>
  `;
}

export function renderLibraryInventoryView({ state, editable }) {
  const bn = state.lang === "bn";
  const ui = state.libraryUi;
  const allBooks = state.data.libraryBooks || [];
  const filtered = filterLibraryBooks(allBooks, {
    query: ui.search,
    category: ui.categoryFilter,
    stockFilter: ui.stockFilter
  });
  const totalCopies = allBooks.filter((b) => !b.archived).reduce((s, b) => s + Number(b.totalCopies || 0), 0);
  const availCopies = allBooks.filter((b) => !b.archived).reduce((s, b) => s + Number(b.availableCopies || 0), 0);
  const issuedCopies = allBooks.filter((b) => !b.archived).reduce((s, b) => s + Number(b.issuedCopies || 0), 0);
  const damagedCopies = allBooks.filter((b) => !b.archived).reduce((s, b) => s + Number(b.damagedOrMissingCopies || 0), 0);
  const bDraft = ui.draft;
  const countCheck = validateLibraryBookCounts(bDraft);

  return `
    <div class="grid">
      <section class="card hero-banner no-print">
        <div class="list-head" style="align-items:center;">
          <div>
            <h2 style="margin:0;color:#fff;">${bn ? "পাঠাগার ও বইয়ের তালিকা ব্যবস্থাপনা" : "Library & Book Inventory Management"}</h2>
            <p class="muted" style="margin:4px 0 0;">${bn ? "কপি হিসাব যাচাই • অনুসন্ধান ও ফিল্টার • Excel/CSV ও প্রিন্ট" : "Copy balance guard • Search & filters • Excel/CSV & Print"}</p>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="btn btn-gold btn-sm" id="btnExportLibXls">Excel (.xls)</button>
            <button type="button" class="btn btn-outline btn-sm" style="background:#fff;color:#0C3468;" id="btnExportLibCsv">CSV</button>
            <button type="button" class="btn btn-outline btn-sm" style="background:#fff;color:#0C3468;" id="btnPrintLib">${bn ? "প্রিন্ট" : "Print"}</button>
          </div>
        </div>
        <div class="stat-pills" style="margin-top:12px;">
          <div class="stat-pill"><div class="muted">${bn ? "মোট শিরোনাম" : "Titles"}</div><strong>${allBooks.length}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "মোট কপি" : "Total Copies"}</div><strong>${totalCopies}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "উপলব্ধ" : "Available"}</div><strong>${availCopies}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "ইস্যুকৃত" : "Issued"}</div><strong>${issuedCopies}</strong></div>
          <div class="stat-pill"><div class="muted">${bn ? "ক্ষতিগ্রস্ত/হারানো" : "Damaged/Missing"}</div><strong>${damagedCopies}</strong></div>
        </div>
      </section>

      ${editable ? `
      <section class="card card-accent no-print">
        <div class="list-head">
          <h3 style="margin:0;">${bDraft.id ? (bn ? "বইয়ের তথ্য হালনাগাদ" : "Edit Book Record") : (bn ? "নতুন বই যোগ করুন" : "Add Book to Inventory")}</h3>
          ${bDraft.id ? `<button type="button" class="btn btn-outline btn-sm" id="btnResetLibDraft">${bn ? "নতুন ফর্ম" : "Reset"}</button>` : ""}
        </div>
        ${!countCheck.valid ? `<div class="banner warn" style="margin:8px 0;"><span>${esc(bn ? countCheck.reasonBn : countCheck.reasonEn)}</span></div>` : ""}
        <form id="libraryBookForm" class="grid" style="margin-top:8px;">
          <div class="form-grid">
            <div><label for="libTitle">${bn ? "বইয়ের নাম *" : "Book Title *"}</label><input id="libTitle" required value="${esc(bDraft.title)}" /></div>
            <div><label for="libRefCode">${bn ? "রেফারেন্স কোড *" : "Reference Code *"}</label><input id="libRefCode" required value="${esc(bDraft.refCode)}" placeholder="BK-101" /></div>
            <div>
              <label for="libCategory">${bn ? "বিভাগ" : "Category"}</label>
              <select id="libCategory">
                ${LIBRARY_CATEGORIES.map((c) => `<option value="${esc(c)}" ${bDraft.category === c ? "selected" : ""}>${esc(c)}</option>`).join("")}
              </select>
            </div>
            <div><label for="libTotal">${bn ? "মোট কপি" : "Total Copies"}</label><input id="libTotal" type="number" min="0" value="${Number(bDraft.totalCopies || 0)}" /></div>
            <div><label for="libAvail">${bn ? "উপলব্ধ কপি" : "Available"}</label><input id="libAvail" type="number" min="0" value="${Number(bDraft.availableCopies || 0)}" /></div>
            <div><label for="libIssued">${bn ? "ইস্যুকৃত" : "Issued"}</label><input id="libIssued" type="number" min="0" value="${Number(bDraft.issuedCopies || 0)}" /></div>
            <div><label for="libReturned">${bn ? "ফেরত কপি" : "Returned"}</label><input id="libReturned" type="number" min="0" value="${Number(bDraft.returnedCopies || 0)}" /></div>
            <div><label for="libDamaged">${bn ? "ক্ষতিগ্রস্ত / হারানো" : "Damaged / Missing"}</label><input id="libDamaged" type="number" min="0" value="${Number(bDraft.damagedOrMissingCopies || 0)}" /></div>
          </div>
          <div><label for="libNotes">${bn ? "লেখক / তাক / মন্তব্য" : "Author / Shelf / Notes"}</label><input id="libNotes" value="${esc(bDraft.notes)}" /></div>
          <div><button type="submit" class="btn btn-primary">${bn ? "বই সংরক্ষণ করুন" : "Save Book"}</button></div>
        </form>
      </section>` : ""}

      <section class="card no-print">
        <div class="form-grid">
          <input id="libSearchInput" value="${esc(ui.search)}" placeholder="${bn ? "বই, রেফারেন্স বা নোট খুঁজুন..." : "Search title, ref code, notes..."}" />
          <select id="libCatFilter">
            <option value="ALL">${bn ? "সকল বিভাগ" : "All Categories"}</option>
            ${LIBRARY_CATEGORIES.map((c) => `<option value="${esc(c)}" ${ui.categoryFilter === c ? "selected" : ""}>${esc(c)}</option>`).join("")}
          </select>
        </div>
        <div class="chip-row" style="margin-top:10px;">
          ${["ALL", "AVAILABLE", "ISSUED", "DAMAGED", "ARCHIVED"].map((stk) => `
            <button type="button" class="chip ${ui.stockFilter === stk ? "active" : ""}" data-lib-stock="${stk}">${esc(stk)}</button>
          `).join("")}
        </div>
      </section>

      <section class="print-sheet">
        <h3 style="margin-top:0;">E-Register — ${bn ? "পাঠাগার তালিকা" : "Library Inventory"} (${filtered.length})</h3>
        <table class="print-table">
          <thead>
            <tr>
              <th>${bn ? "রেফারেন্স" : "Ref"}</th>
              <th>${bn ? "বইয়ের নাম" : "Title"}</th>
              <th>${bn ? "বিভাগ" : "Category"}</th>
              <th>${bn ? "মোট" : "Total"}</th>
              <th>${bn ? "উপলব্ধ" : "Avail"}</th>
              <th>${bn ? "ইস্যু" : "Issued"}</th>
              <th>${bn ? "ক্ষতিগ্রস্ত" : "Damaged"}</th>
              ${editable ? `<th class="no-print">${bn ? "কার্যক্রম" : "Actions"}</th>` : ""}
            </tr>
          </thead>
          <tbody>
            ${filtered.length === 0
              ? `<tr><td colspan="${editable ? 8 : 7}" style="text-align:center;">${bn ? "কোনো বই পাওয়া যায়নি।" : "No books found."}</td></tr>`
              : filtered.map((b) => `
                  <tr>
                    <td>${esc(b.refCode || b.referenceCode || "-")}</td>
                    <td><strong>${esc(b.title)}</strong>${b.notes ? `<div class="muted">${esc(b.notes)}</div>` : ""}</td>
                    <td>${esc(b.category)}</td>
                    <td>${Number(b.totalCopies || 0)}</td>
                    <td>${Number(b.availableCopies || 0)}</td>
                    <td>${Number(b.issuedCopies || 0)}</td>
                    <td>${Number(b.damagedOrMissingCopies || 0)}</td>
                    ${editable ? `
                      <td class="no-print">
                        <div style="display:flex;gap:4px;">
                          <button type="button" class="btn btn-outline btn-sm" data-lib-edit="${esc(b.id)}">${bn ? "সম্পাদনা" : "Edit"}</button>
                          <button type="button" class="btn btn-danger btn-sm" data-lib-del="${esc(b.id)}">✕</button>
                        </div>
                      </td>` : ""}
                  </tr>`).join("")}
          </tbody>
        </table>
      </section>
    </div>
  `;
}
