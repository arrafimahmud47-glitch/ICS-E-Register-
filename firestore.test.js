const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_admin_01";
const BOB_UID = "bob_other_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any register collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").doc("n1").set({
      userId: ALICE_UID,
      title: "Hack",
      content: "Test",
      category: "General",
      tags: [],
      templateName: "Blank",
      highlighted: false,
      favorite: false,
      archived: false,
      dateLabel: "2026-12-04",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User profile settings: owner create/update succeeds, cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Arrafi",
      email: "arrafi@example.com",
      role: "ADMIN",
      workspaceName: "ICS Central Register",
      language: "bn",
      themeMode: "LIGHT",
      openingBalancePaisa: 500000,
      mfaEnabled: true,
      notifyTasks: true,
      notifyDeadlines: true,
      notifyBackup: true,
      notifySync: true,
      notifyDocs: true,
      retentionDays: 365,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "en",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Digital Notebook & Meeting & Activity & Decision & Document CRUD with strict schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Note create & partial update (no @DocumentId 'id' field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Administrative Memo",
      content: "# Heading\n- Action item",
      category: "Administration",
      tags: ["memo", "office"],
      templateName: "Formal Memo",
      highlighted: true,
      favorite: false,
      archived: false,
      dateLabel: "2026-12-04",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      favorite: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject ghost 'id' field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_2").set({
      id: "note_2",
      userId: ALICE_UID,
      title: "Bad Note",
      content: "Body",
      category: "General",
      tags: [],
      templateName: "Blank",
      highlighted: false,
      favorite: false,
      archived: false,
      dateLabel: "2026-12-04",
      createdAt: now,
      updatedAt: now,
    })
  );
  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());

  // Meeting create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("meetings").doc("mtg_1").set({
      userId: ALICE_UID,
      refNumber: "MTG-2026-001",
      title: "Quarterly Review",
      meetingDate: "2026-12-04",
      startTime: "10:00",
      endTime: "11:30",
      location: "Conference Room A",
      category: "Executive",
      agenda: "Budget & Q4 archive",
      summary: "Reviewed register backups.",
      decisions: "Adopt A4 print format.",
      followUpTasks: "Publish annual summary.",
      attachments: [],
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Activity create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activities").doc("act_1").set({
      userId: ALICE_UID,
      title: "Archive Digitization",
      activityDate: "2026-12-04",
      category: "Operations",
      description: "Scan physical registers.",
      location: "Main Office",
      relatedDocs: "DOC-01",
      budgetRef: "BUD-2026",
      status: "IN_PROGRESS",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Decision create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("decisions").doc("dec_1").set({
      userId: ALICE_UID,
      itemType: "DECISION",
      refNumber: "DEC-2026-01",
      title: "Standardize BDT Ledger",
      decisionDate: "2026-12-04",
      description: "Use decimal-safe paisa tracking.",
      responsibleRole: "Treasurer",
      deadline: "2026-12-15",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Document create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_1").set({
      userId: ALICE_UID,
      title: "Annual Budget Sheet",
      category: "Finance",
      refNumber: "DOC-2026-01",
      fileType: "PDF",
      fileSizeBytes: 102400,
      uploadDate: "2026-12-04",
      uriString: "content://docs/budget.pdf",
      sharedScope: "EDITOR",
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Financial transactions enforce audit integrity (immutable amount/type, no silent delete)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("financial_transactions").doc("tx_1").set({
      userId: ALICE_UID,
      txType: "INCOME",
      txDate: "2026-12-04",
      reference: "TX-2026-001",
      category: "Grant",
      amountPaisa: 150000,
      description: "Monthly allocation",
      receiptName: "receipt_01.pdf",
      correctionNote: "",
      revisionCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Allowed audited description/correction update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("financial_transactions").doc("tx_1").update({
      description: "Monthly allocation (verified)",
      correctionNote: "Clarified voucher description",
      revisionCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Forbidden: silently mutating amountPaisa or txType or deleting
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("financial_transactions").doc("tx_1").update({
      amountPaisa: 999999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("financial_transactions").doc("tx_1").delete()
  );
});

test("Audit logs are append-only and cannot be updated or deleted", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1").set({
      userId: ALICE_UID,
      action: "CREATE",
      module: "FINANCE",
      targetRef: "TX-2026-001",
      summary: "Recorded income entry",
      actorEmail: "arrafi@example.com",
      createdAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1").update({
      summary: "Tampered log",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1").delete()
  );
});

test("Phase 2: User profile session timeout & workspaceLabel bounds, plus document hash/compression fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Arrafi",
      email: "arrafi@example.com",
      role: "ADMIN",
      workspaceName: "ICS Central Register",
      workspaceLabel: "Finance Desk",
      language: "bn",
      themeMode: "LIGHT",
      openingBalancePaisa: 0,
      sessionTimeoutMinutes: 30,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid sessionTimeoutMinutes
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      sessionTimeoutMinutes: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Document with compression and SHA-256 hash
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_opt_1").set({
      userId: ALICE_UID,
      title: "Scanned Voucher",
      category: "Finance",
      refNumber: "DOC-2026-09",
      fileType: "JPG",
      fileSizeBytes: 512000,
      compressedSizeBytes: 128000,
      contentHash: "a1b2c3d4e5f600112233445566778899",
      uploadDate: "2026-12-04",
      uriString: "file:///data/user/0/app/files/opt_voucher.jpg",
      sharedScope: "PRIVATE",
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Phase 2: Notebook designs & custom register templates enforce owner isolation and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notebook_designs").doc("des_1").set({
      userId: ALICE_UID,
      presetKey: "CLASSIC_GREEN",
      coverTitle: "Annual Register 2026",
      coverSubtitle: "Administrative Ledger",
      paperSize: "A4",
      orientation: "PORTRAIT",
      pageStyle: "RULED",
      primaryColorHex: "#1B4332",
      accentColorHex: "#C9A227",
      fontSizePt: 11,
      marginPt: 36,
      pageHeading: "General Notes",
      footerText: "ICS Digital Register",
      showDateField: true,
      showPageNumbers: true,
      includeCoverPage: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notebook_designs").doc("des_1").update({
      pageStyle: "GRID",
      fontSizePt: 12,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-range fontSizePt or invalid paperSize or cross-user read
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notebook_designs").doc("des_1").update({
      fontSizePt: 30,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notebook_designs").doc("des_bad").set({
      userId: ALICE_UID,
      presetKey: "ROYAL_DARK",
      coverTitle: "Bad Paper",
      paperSize: "LETTER",
      orientation: "PORTRAIT",
      pageStyle: "BLANK",
      primaryColorHex: "#0F172A",
      accentColorHex: "#D4AF37",
      fontSizePt: 10,
      marginPt: 36,
      showDateField: true,
      showPageNumbers: true,
      includeCoverPage: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notebook_designs").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notebook_designs").doc("des_1").delete()
  );

  // Register templates CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("register_templates").doc("tpl_1").set({
      userId: ALICE_UID,
      baseTemplateType: "CASHBOOK",
      name: "Monthly Cashbook A4",
      subtitle: "Verified Ledger",
      paperSize: "A4",
      orientation: "LANDSCAPE",
      includeSignatures: true,
      footerNote: "ICS Register",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("register_templates").doc("tpl_1").update({
      orientation: "DIAGONAL",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("register_templates").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("register_templates").doc("tpl_1").delete()
  );
});

test("Phase 3: Multi-level workspaces, column engine templates, and 12-module admin reports enforce isolation and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Admin Workspace create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_workspaces").doc("ws_district_1").set({
      userId: ALICE_UID,
      name: "Dhaka North District",
      code: "DIST-DHK-N",
      level: "DISTRICT",
      parentWorkspaceName: "Central Admin",
      deadlineDayOfMonth: 5,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_workspaces").doc("ws_bad").set({
      userId: ALICE_UID,
      name: "Bad Level",
      code: "BAD",
      level: "PERSONAL_RANK",
      deadlineDayOfMonth: 5,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("admin_workspaces").get());

  // Column Engine Template
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("column_templates").doc("col_tpl_1").set({
      userId: ALICE_UID,
      name: "Monthly Activity Table",
      moduleScope: "ADMIN_REPORT",
      columns: [
        { key: "sl", labelBn: "ক্রম", labelEn: "SL", columnType: "SERIAL_NUMBER", required: true, visible: true, formula: "", dropdownOptions: [], sortOrder: 0 },
        { key: "inc", labelBn: "বৃদ্ধি", labelEn: "Increase", columnType: "CALCULATED_FIELD", required: false, visible: true, formula: "CURRENT - PREVIOUS", dropdownOptions: [], sortOrder: 1 }
      ],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("column_templates").get());

  // Admin Report create, status review transition, & cross-user denial
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_reports").doc("rpt_dec_2026").set({
      userId: ALICE_UID,
      workspaceId: "ws_district_1",
      workspaceName: "Dhaka North District",
      reportLevel: "DISTRICT",
      periodType: "MONTHLY",
      periodLabel: "2026-12",
      startDate: "2026-12-01",
      endDate: "2026-12-31",
      submissionDeadline: "2027-01-05",
      title: "Monthly Administrative Report - December 2026",
      refNumber: "RPT-2026-12-01",
      status: "DRAFT",
      includeBismillahHeader: true,
      openingBalancePaisa: 100000,
      incomeEntries: [{ category: "Grant", openingPaisa: 0, receivedPaisa: 50000, outstandingPaisa: 0, receiptRef: "INC-01" }],
      expenseEntries: [{ category: "Printing", amountPaisa: 25000, paymentDate: "2026-12-10", description: "Forms", receiptRef: "EXP-01" }],
      meetingsCount: 4,
      totalAggregateAttendance: 120,
      previousPeriodValue: 10.0,
      currentPeriodValue: 15.0,
      targetValue: 20.0,
      achievementValue: 15.0,
      revisionHistory: ["Created draft"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_reports").doc("rpt_dec_2026").update({
      status: "APPROVED",
      reviewerComments: "Verified and approved.",
      reviewedDateLabel: "2026-12-30",
      revisionHistory: ["Created draft", "APPROVED on 2026-12-30"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field & cross-user access rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_reports").doc("rpt_dec_2026").update({
      ghostField: "hack",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("admin_reports").get());
});

test("Phase 4: Custom register builder schemas & smart report designs enforce owner isolation and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Custom Register create, update (archive + rows), ghost/empty validation, cross-user denial
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_registers").doc("reg_1").set({
      userId: ALICE_UID,
      name: "মাসিক পাঠাগার রেজিস্টার",
      description: "Library book stock and circulation",
      category: "Library",
      workspaceId: "ws_1",
      sharedScope: "EDITOR",
      archived: false,
      columns: [
        { key: "sl", labelBn: "ক্রমিক", labelEn: "SL", fieldType: "SERIAL_NUMBER", widthWeight: 60, required: true, formula: "", dropdownOptions: [], sortOrder: 0 },
        { key: "book", labelBn: "বইয়ের নাম", labelEn: "Book Title", fieldType: "TEXT", widthWeight: 180, required: true, formula: "", dropdownOptions: [], sortOrder: 1 }
      ],
      rows: [
        { sl: "1", book: "Administrative Handbook" }
      ],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_registers").doc("reg_1").update({
      archived: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_registers").doc("reg_bad").set({
      userId: ALICE_UID,
      name: "Empty Columns",
      category: "General",
      workspaceId: "ws_1",
      sharedScope: "PRIVATE",
      archived: false,
      columns: [],
      rows: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("custom_registers").get());

  // Report Designer create, Custom paperSize dimensions, update, invalid bounds, cross-user denial
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("report_designs").doc("rdes_1").set({
      userId: ALICE_UID,
      title: "মাসিক প্রশাসনিক প্রতিবেদন (A4 Landscape)",
      subtitle: "Two-page Original Bengali Form",
      periodType: "MONTHLY",
      periodLabel: "2026-12",
      startDate: "2026-12-01",
      endDate: "2026-12-31",
      workspaceId: "ws_1",
      workspaceCategory: "DISTRICT",
      templateStyle: "ORIGINAL_FORM",
      includedSections: ["GENERAL", "MEETINGS", "ACTIVITIES", "FINANCE", "LIBRARY"],
      columnHeadings: ["ক্রম", "বিবরণ", "সংখ্যা", "মন্তব্য"],
      tableWidthWeights: [10, 35, 25, 30],
      paperSize: "CUSTOM",
      customWidthPt: 842,
      customHeightPt: 595,
      orientation: "LANDSCAPE",
      headerText: "ICS Digital Register",
      footerText: "Page Footer",
      showPageNumbers: true,
      showSignatures: true,
      signatureLabels: ["Prepared By", "Approved By"],
      notesAndRemarks: "Prepared cleanly without PII.",
      includeBismillahOptional: true,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("report_designs").doc("rdes_bad").set({
      userId: ALICE_UID,
      title: "Invalid Width",
      periodType: "MONTHLY",
      workspaceCategory: "DISTRICT",
      templateStyle: "MODERN_PREMIUM",
      paperSize: "CUSTOM",
      customWidthPt: 50, // below min 200
      customHeightPt: 595,
      orientation: "LANDSCAPE",
      showPageNumbers: true,
      showSignatures: true,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("report_designs").get());
});

test("Phase 5 rules: backup_records immutable, audit_logs version refs, WORKFLOW notifications, and workspace fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date();

  // 1. backup_records: create & get succeed; update denied (immutable); invalid backupType rejected; cross-user denied
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backup_records").doc("bkp_1").set({
      userId: ALICE_UID,
      backupType: "MANUAL",
      format: "JSON",
      status: "VERIFIED",
      checksumSha256: "a".repeat(64),
      schemaVersion: 2,
      recordCount: 42,
      sizeBytes: 8192,
      summaryNote: "Manual JSON backup",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backup_records").doc("bkp_1").update({
      recordCount: 99,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backup_records").doc("bkp_bad").set({
      userId: ALICE_UID,
      backupType: "INVALID_TYPE",
      format: "JSON",
      status: "VERIFIED",
      schemaVersion: 2,
      recordCount: 1,
      sizeBytes: 10,
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backup_records").get());

  // 2. audit_logs with previousVersionRef & newVersionRef
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("aud_p5").set({
      userId: ALICE_UID,
      targetRef: "RPT-2026-001",
      action: "REPORT_APPROVED",
      module: "REPORTS",
      summary: "Approved monthly report",
      actorEmail: "alice@example.org",
      previousVersionRef: "RPT-2026-001@UNDER_REVIEW",
      newVersionRef: "RPT-2026-001@APPROVED",
      createdAt: now,
    })
  );

  // 3. notifications supporting WORKFLOW category
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_wf").set({
      userId: ALICE_UID,
      title: "Report Returned",
      body: "Correction requested on Section 8.",
      category: "WORKFLOW",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. admin_workspaces with authorizedEmails, weeklyDeadlineDay, description, archived
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_workspaces").doc("ws_p5").set({
      userId: ALICE_UID,
      name: "Metropolitan North",
      level: "METROPOLITAN",
      code: "METRO-N",
      description: "Metropolitan unit workspace",
      deadlineDayOfMonth: 7,
      weeklyDeadlineDay: "FRIDAY",
      authorizedEmails: ["alice@example.org", "reviewer@example.org"],
      active: true,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 5. documents & register_templates with workspaceId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_p5").set({
      userId: ALICE_UID,
      workspaceId: "ws_p5",
      title: "Circular Dec",
      category: "Circular",
      refNumber: "CIR-2026-12",
      fileType: "PDF",
      fileSizeBytes: 2048,
      uploadDate: "2026-12-06",
      sharedScope: "PRIVATE",
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("register_templates").doc("tmpl_p5").set({
      userId: ALICE_UID,
      workspaceId: "ws_p5",
      baseTemplateType: "Cashbook",
      name: "Branch Cashbook",
      paperSize: "A4",
      orientation: "PORTRAIT",
      includeSignatures: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Phase 6 rules: document versioning/JPEG, public verification get-only lookup, and cross-user denial", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1500);

  // Versioned JPEG document with revisionHistory and documentVersions
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_v2").set({
      userId: ALICE_UID,
      title: "Scanned Meeting Minutes",
      category: "Scanned Documents",
      refNumber: "SCAN-2026-09",
      description: "Multi-page scanned minutes",
      fileType: "JPEG",
      fileSizeBytes: 512000,
      compressedSizeBytes: 184000,
      contentHash: "b".repeat(64),
      uploadDate: "2026-12-06",
      uriString: "file:///docs/scan.pdf",
      workspaceId: "ws_p5",
      sharedScope: "EDITOR",
      languageCode: "bn",
      approvalStatus: "APPROVED",
      verificationCode: "VER-ICS-982341",
      approvedByLabel: "District Admin",
      approvedAtLabel: "2026-12-06",
      versionNumber: 2,
      previousVersionRef: "v1",
      revisionHistory: ["v1 Uploaded", "v2 Approved with QR"],
      documentVersions: [{ versionNumber: 1, title: "Draft Scan", refNumber: "SCAN-2026-09", contentHash: "a".repeat(64), updatedLabel: "2026-12-05", note: "Initial" }],
      isFinancialLocked: false,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_v2").update({
      versionNumber: 3,
      revisionHistory: ["v1 Uploaded", "v2 Approved with QR", "v3 Archived"],
      archived: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Public verification receipt: owner create/update succeeds; unauthenticated get by exact code succeeds; list denied; cross-user tamper denied
  const vCode = "VER_ICS_982341";
  await assertSucceeds(
    aliceDb.collection("public_verifications").doc(vCode).set({
      verificationCode: vCode,
      documentId: "doc_v2",
      ownerUid: ALICE_UID,
      publicTitle: "Scanned Meeting Minutes",
      docVersion: "v2",
      approvalStatus: "APPROVED",
      issueDateLabel: "2026-12-06",
      sha256Hash: "b".repeat(64),
      approvingAccountLabel: "District Admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Public verification page (unauthenticated) can look up exact code
  await assertSucceeds(unauthDb.collection("public_verifications").doc(vCode).get());
  // Enumeration / collection list is strictly denied
  await assertFails(unauthDb.collection("public_verifications").get());
  await assertFails(bobDb.collection("public_verifications").get());
  // Bob cannot tamper with Alice's verification receipt
  await assertFails(
    bobDb.collection("public_verifications").doc(vCode).update({
      approvalStatus: "REVOKED",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  // Short verification code (< 8 chars) rejected
  await assertFails(
    aliceDb.collection("public_verifications").doc("SHORT").set({
      verificationCode: "SHORT",
      documentId: "doc_v2",
      ownerUid: ALICE_UID,
      publicTitle: "Bad",
      docVersion: "v1",
      approvalStatus: "APPROVED",
      issueDateLabel: "2026-12-06",
      sha256Hash: "b".repeat(64),
      approvingAccountLabel: "Admin",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Phase 9 rules: 4-tier RBAC (SUPER_ADMIN), maintenance/automation prefs, dedupKey notifications, and system_logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1500);

  // SUPER_ADMIN profile & optional Phase 9 fields succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Super Admin",
      email: "super@ics.example.org",
      role: "SUPER_ADMIN",
      workspaceName: "Central Operations",
      language: "bn",
      themeMode: "LIGHT",
      openingBalancePaisa: 0,
      notifyMaintenance: true,
      autoBackupEnabled: true,
      autoReportReminderEnabled: true,
      storageSoftLimitMb: 512,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid role rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ROOT_OWNER",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Invalid storageSoftLimitMb rejected (> 1024 MB)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      storageSoftLimitMb: 5000,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Workspace member with SUPER_ADMIN succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workspace_members").doc("mem_super").set({
      userId: ALICE_UID,
      memberName: "Central Supervisor",
      memberEmail: "supervisor@ics.example.org",
      role: "SUPER_ADMIN",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Notification with MAINTENANCE category and dedupKey succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_maint").set({
      userId: ALICE_UID,
      title: "Scheduled Check Complete",
      body: "Automated SHA-256 verification passed.",
      category: "MAINTENANCE",
      dedupKey: "auto_check_2026_12_07",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // system_logs: owner create & retry update succeed; message tampering rejected; cross-user read denied
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("system_logs").doc("log_1").set({
      userId: ALICE_UID,
      module: "AUTOMATION",
      severity: "WARN",
      message: "Backup export delayed — retry pending",
      retryCount: 0,
      resolved: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("system_logs").doc("log_1").update({
      retryCount: 1,
      resolved: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("system_logs").doc("log_1").update({
      message: "Tampered log",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("system_logs").get());
});

test("Phase 11 rules: hashed phone_links ownership, duplicate-account blocking, PII protection, and configurable provider", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const hashA = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90";

  // Owner can initialize profile with masked phone + configurable provider
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Phone Linked Admin",
      email: "alice@example.org",
      role: "ADMIN",
      workspaceName: "Central Register",
      language: "bn",
      themeMode: "LIGHT",
      openingBalancePaisa: 0,
      phoneMasked: "+88017****5678",
      phoneHash: hashA,
      phoneVerified: true,
      authProviders: ["google.com", "phone"],
      phoneAuthProvider: "FIREBASE_PHONE_AUTH",
      smsOtpEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject unsupported phoneAuthProvider
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      phoneAuthProvider: "UNKNOWN_SMS_GW",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Signed-in user can check unclaimed hash before claiming
  await assertSucceeds(aliceDb.collection("phone_links").doc(hashA).get());

  // Claim hashed phone link cleanly (no plaintext phone stored in phone_links)
  await assertSucceeds(
    aliceDb.collection("phone_links").doc(hashA).set({
      phoneHash: hashA,
      ownerUid: ALICE_UID,
      phoneMasked: "+88017****5678",
      countryCode: "+880",
      linkedVia: "EXISTING_LINK",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unauthenticated cannot read or list phone_links
  await assertFails(unauthDb.collection("phone_links").doc(hashA).get());
  await assertFails(unauthDb.collection("phone_links").get());
  await assertFails(bobDb.collection("phone_links").get());

  // Cross-user cannot read, hijack, overwrite, or delete another user's linked phone hash
  await assertFails(bobDb.collection("phone_links").doc(hashA).get());
  await assertFails(
    bobDb.collection("phone_links").doc(hashA).set({
      phoneHash: hashA,
      ownerUid: BOB_UID,
      phoneMasked: "+88017****5678",
      countryCode: "+880",
      linkedVia: "PHONE_LOGIN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("phone_links").doc(hashA).delete());

  // Owner can update metadata and unlink/delete when changing phone
  await assertSucceeds(
    aliceDb.collection("phone_links").doc(hashA).update({
      linkedVia: "PHONE_UPDATE",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(aliceDb.collection("phone_links").doc(hashA).delete());
});

test("Phase 13 rules: backup retention profile bounds, schemaVersion v3 RECOVERY_POINT, and owner-only cleanup", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Backup Owner",
      email: "owner@example.org",
      role: "ADMIN",
      workspaceName: "Central Office",
      language: "bn",
      themeMode: "LIGHT",
      openingBalancePaisa: 0,
      backupScheduleFrequency: "DAILY",
      dailyRetention: 7,
      weeklyRetention: 4,
      monthlyRetention: 12,
      autoPruneBackups: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject out-of-range retention & unsupported schedule frequency
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyRetention: 99,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      backupScheduleFrequency: "HOURLY",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Verified RECOVERY_POINT snapshot with schemaVersion 3
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backup_records").doc("bkp_rec_v3").set({
      userId: ALICE_UID,
      backupType: "RECOVERY_POINT",
      format: "JSON",
      status: "VERIFIED",
      checksumSha256: "c".repeat(64),
      schemaVersion: 3,
      recordCount: 84,
      sizeBytes: 16384,
      summaryNote: "Pre-restore recovery point",
      createdAt: now,
    })
  );

  // Cross-user read & delete strictly blocked; owner delete works for retention pruning
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backup_records").doc("bkp_rec_v3").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backup_records").doc("bkp_rec_v3").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("backup_records").doc("bkp_rec_v3").delete());
});

test("Phase 14 rules: block role privilege self-escalation (VIEWER/EDITOR/ADMIN -> SUPER_ADMIN)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Viewer Bob",
      email: "bob@example.org",
      role: "VIEWER",
      workspaceName: "Local Branch",
      language: "en",
      themeMode: "LIGHT",
      openingBalancePaisa: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // VIEWER cannot escalate self to ADMIN or SUPER_ADMIN
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      role: "SUPER_ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // ADMIN cannot escalate self to SUPER_ADMIN, but can downgrade to EDITOR
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Admin Alice",
      email: "alice@example.org",
      role: "ADMIN",
      workspaceName: "Central Desk",
      language: "bn",
      themeMode: "LIGHT",
      openingBalancePaisa: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "SUPER_ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "EDITOR",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Phase 16 rules: library_books copy balance guard, admin_reports travel/signatures/budget, and report_designs signatures", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // 1. Valid library_books create + update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("library_books").doc("book_1").set({
      userId: ALICE_UID,
      title: "Administrative Rules Handbook",
      refCode: "LIB-2026-01",
      category: "Administration & Policy",
      totalCopies: 10,
      availableCopies: 7,
      issuedCopies: 2,
      returnedCopies: 4,
      damagedOrMissingCopies: 1,
      notes: "Edition 2026",
      workspaceId: "ws_1",
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject copy math imbalance: available (8) + issued (3) + damaged (1) = 12 > total (10)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("library_books").doc("book_bad_sum").set({
      userId: ALICE_UID,
      title: "Imbalanced Book",
      refCode: "LIB-ERR-01",
      category: "General Reference",
      totalCopies: 10,
      availableCopies: 8,
      issuedCopies: 3,
      returnedCopies: 0,
      damagedOrMissingCopies: 1,
      workspaceId: "ws_1",
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject negative copy count
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("library_books").doc("book_neg").set({
      userId: ALICE_UID,
      title: "Negative Count",
      refCode: "LIB-ERR-02",
      category: "General Reference",
      totalCopies: 5,
      availableCopies: -1,
      issuedCopies: 2,
      returnedCopies: 0,
      damagedOrMissingCopies: 0,
      workspaceId: "ws_1",
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("library_books").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("library_books").doc("book_1").update({
      issuedCopies: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 2. admin_reports with Phase 16 budgetAllocationPaisa, damagedOrMissingBooks, travel*, and signatureConfigs
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_reports").doc("rpt_p16").set({
      userId: ALICE_UID,
      workspaceId: "ws_1",
      workspaceName: "E-Register Central",
      reportLevel: "CENTRAL",
      periodType: "MONTHLY",
      periodLabel: "2026-12",
      title: "December Administrative Report",
      refNumber: "RPT-P16-001",
      status: "UNDER_REVIEW",
      damagedOrMissingBooks: 2,
      openingBalancePaisa: 100000,
      incomeEntries: [
        { category: "Monthly Dues", budgetAllocationPaisa: 500000, openingPaisa: 0, receivedPaisa: 450000, outstandingPaisa: 50000, receiptRef: "INC-01" }
      ],
      expenseEntries: [
        { category: "Office Rent", amountPaisa: 200000, paymentDate: "2026-12-05", description: "Office", receiptRef: "EXP-01" }
      ],
      travelTripsCount: 4,
      travelDaysCount: 6,
      travelExpensePaisa: 45000,
      travelNotes: "Regional inspection visits",
      signatureConfigs: [
        { designationLabel: "Prepared By", authorizedSignatory: "Coordinator", signatureImageRef: "", signedDate: "2026-12-11", approvalStatus: "APPROVED" },
        { designationLabel: "Approved By", authorizedSignatory: "Secretary", signatureImageRef: "", signedDate: "2026-12-11", approvalStatus: "PENDING" }
      ],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject negative travelExpensePaisa
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("admin_reports").doc("rpt_p16").update({
      travelExpensePaisa: -100,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // 3. report_designs with signatureConfigs
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("report_designs").doc("rdes_p16").set({
      userId: ALICE_UID,
      title: "E-Register Monthly Form",
      periodType: "MONTHLY",
      workspaceCategory: "DISTRICT",
      templateStyle: "MODERN_PREMIUM",
      paperSize: "A4",
      orientation: "LANDSCAPE",
      headerText: "E-Register",
      showPageNumbers: true,
      showSignatures: true,
      signatureLabels: ["Prepared By", "Approved By"],
      signatureConfigs: [
        { designationLabel: "Prepared By", authorizedSignatory: "Office Secretary", signatureImageRef: "", signedDate: "2026-12-11", approvalStatus: "APPROVED" }
      ],
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Phase 17 rules: AI sessions, approval-before-issue gating, post-issue immutability, versions, append-only logs, and public QR verification", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  const digest = "d".repeat(64);

  // 1. AI Assistant session create & cross-user block
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_assistant_sessions").doc("ai_sess_1").set({
      userId: ALICE_UID,
      title: "Monthly Report Help",
      mode: "REPORT_SUMMARY",
      language: "bn",
      privacyConsentAccepted: true,
      turns: [{ role: "user", text: "Summarize income and expenses", timestampLabel: "2026-12-12" }],
      lastPromptSummary: "Summarize income and expenses",
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ai_assistant_sessions").doc("ai_sess_1").get());

  // 2. Certificate Template & Application (reject any unknown 'roll' field!)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificate_templates").doc("tmpl_1").set({
      userId: ALICE_UID,
      name: "Classic Digital Skills",
      category: "DIGITAL_SKILLS",
      style: "CLASSIC",
      language: "bilingual",
      titleBn: "ডিজিটাল দক্ষতা সনদ",
      titleEn: "Digital Skills Certificate",
      bodyTemplateBn: "সাফল্যের সাথে সম্পন্ন করেছেন",
      bodyTemplateEn: "Has successfully completed",
      primaryColorHex: "#10356B",
      accentColorHex: "#0B6E4F",
      defaultPaperSize: "A4",
      defaultOrientation: "LANDSCAPE",
      requiredApprovalsCount: 1,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificate_applications").doc("app_roll_bad").set({
      userId: ALICE_UID,
      workspaceId: "ws_1",
      templateId: "tmpl_1",
      category: "DIGITAL_SKILLS",
      recipientDisplayName: "Mahmud Hasan",
      roll: "101",
      title: "Digital Skills",
      periodLabel: "2026-12",
      eligibilityScore: 90,
      eligibilityPassed: true,
      requiredApprovalsCount: 1,
      approvalsCompletedCount: 0,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificate_applications").doc("app_1").set({
      userId: ALICE_UID,
      workspaceId: "ws_1",
      templateId: "tmpl_1",
      category: "DIGITAL_SKILLS",
      recipientDisplayName: "Mahmud Hasan",
      recipientOrgUnit: "Dhaka Training Desk",
      title: "Digital Skills Completion",
      achievementSummary: "Completed all monthly digital register workshops.",
      periodLabel: "2026-12",
      eligibilityScore: 92,
      eligibilityPassed: true,
      requiredApprovalsCount: 1,
      approvalsCompletedCount: 0,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot mark application ISSUED without approvalsCompletedCount >= requiredApprovalsCount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificate_applications").doc("app_1").update({
      status: "ISSUED",
      issuedCertificateId: "cert_1",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 3. Approval record
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificate_approvals").doc("appr_1").set({
      userId: ALICE_UID,
      applicationId: "app_1",
      levelIndex: 1,
      approverName: "Coordinator Ahmed",
      approverDesignation: "Director",
      decision: "APPROVED",
      signedDate: "2026-12-12",
      signatureImageData: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Certificates: reject empty approver signatures or PENDING status on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificates").doc("cert_unapproved").set({
      userId: ALICE_UID,
      workspaceId: "ws_1",
      applicationId: "app_1",
      templateId: "tmpl_1",
      certificateNumber: "ER-2026-0001",
      verificationCode: "CERT_TEST_123456",
      category: "DIGITAL_SKILLS",
      recipientDisplayName: "Mahmud Hasan",
      title: "Digital Skills Completion",
      issuingDate: "2026-12-12",
      language: "bilingual",
      issuedFromApprovalCount: 0,
      approverSignatures: [],
      sha256Digest: digest,
      status: "ISSUED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificates").doc("cert_1").set({
      userId: ALICE_UID,
      workspaceId: "ws_1",
      applicationId: "app_1",
      templateId: "tmpl_1",
      certificateNumber: "ER-2026-0001",
      verificationCode: "CERT_VALID_998877",
      category: "DIGITAL_SKILLS",
      recipientDisplayName: "Mahmud Hasan",
      recipientOrgUnit: "Dhaka Training Desk",
      title: "Digital Skills Completion",
      description: "Verified completion of digital reporting track.",
      periodLabel: "2026-12",
      issuingDate: "2026-12-12",
      language: "bilingual",
      issuedFromApprovalCount: 1,
      approverSignatures: [{ levelIndex: 1, approverName: "Coordinator Ahmed", approverDesignation: "Director", signedDate: "2026-12-12" }],
      sha256Digest: digest,
      status: "ISSUED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Post-issue immutability: block editing core recipientDisplayName / issuingDate / approverSignatures
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificates").doc("cert_1").update({
      recipientDisplayName: "Tampered Name",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Allow lifecycle status update (ISSUED -> REVOKED) with revokedReason
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificates").doc("cert_1").update({
      status: "REVOKED",
      revokedReason: "Superseded by corrected cohort spelling",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // 5. Post-issue visual customization stored separately in certificate_versions
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificate_versions").doc("cver_1").set({
      userId: ALICE_UID,
      certificateId: "cert_1",
      versionNumber: 1,
      style: "PREMIUM",
      language: "bilingual",
      paperSize: "A4",
      orientation: "LANDSCAPE",
      primaryColorHex: "#0B3954",
      accentColorHex: "#1E824C",
      borderStyle: "DOUBLE_GOLD",
      fontStyle: "SERIF_CLASSIC",
      sealStyle: "EMBLEM_GOLD",
      customSubtitle: "E-Register Official Edition",
      showQrCode: true,
      showSignatures: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 6. Append-only certificate_audit_logs
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificate_audit_logs").doc("calog_1").set({
      userId: ALICE_UID,
      action: "CERTIFICATE_ISSUED",
      targetType: "CERTIFICATE",
      targetId: "cert_1",
      summary: "Certificate ER-2026-0001 issued after multi-level verification.",
      actorLabel: "Coordinator Ahmed",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificate_audit_logs").doc("calog_1").update({
      summary: "Altered audit entry",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("certificate_audit_logs").doc("calog_1").delete()
  );

  // 7. Public-safe certificate_verification: get allowed publicly, list blocked, core fields immutable, bob cannot modify
  await assertSucceeds(
    aliceDb.collection("certificate_verification").doc("CERT_VALID_998877").set({
      certCode: "CERT_VALID_998877",
      certificateNumber: "ER-2026-0001",
      certificateId: "cert_1",
      ownerUid: ALICE_UID,
      recipientLabel: "Mahmud Hasan",
      category: "DIGITAL_SKILLS",
      title: "Digital Skills Completion",
      issuingDate: "2026-12-12",
      status: "VALID",
      sha256Digest: digest,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(anonDb.collection("certificate_verification").doc("CERT_VALID_998877").get());
  await assertFails(anonDb.collection("certificate_verification").get());
  await assertFails(
    bobDb.collection("certificate_verification").doc("CERT_VALID_998877").update({
      status: "REVOKED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("certificate_verification").doc("CERT_VALID_998877").update({
      recipientLabel: "Forged Name",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("certificate_verification").doc("CERT_VALID_998877").update({
      status: "REVOKED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Phase 18: notifyCertificates profile toggle and CERTIFICATE notification category rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Admin Alice",
      role: "SUPER_ADMIN",
      workspaceName: "E-Register Central",
      language: "bn",
      themeMode: "LIGHT",
      openingBalancePaisa: 100000,
      notifyWorkflow: true,
      notifyMaintenance: true,
      notifyCertificates: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject non-boolean notifyCertificates
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      notifyCertificates: "yes",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      notifyCertificates: false,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Allow CERTIFICATE category notification create & read-status update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_cert_1").set({
      userId: ALICE_UID,
      title: "সার্টিফিকেট ইস্যু সম্পন্ন",
      body: "Certificate ER-2026-0001 issued after verification.",
      category: "CERTIFICATE",
      dedupKey: "cert_issue_1",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject unknown category
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_bad_1").set({
      userId: ALICE_UID,
      title: "Bad Category",
      body: "Should fail",
      category: "PROMOTION",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Allow marking notification as read
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_cert_1").update({
      read: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Block altering immutable category or cross-user read
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_cert_1").update({
      category: "SYSTEM",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_cert_1").get()
  );
});




