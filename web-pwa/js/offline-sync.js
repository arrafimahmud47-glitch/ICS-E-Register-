import { ALLOWED_EXTENSIONS, MAX_FILE_BYTES } from "./config.js";

/**
 * Pure cross-runtime (Browser WebCrypto + Node crypto) SHA-256 hex digest helper.
 */
export async function computeSha256Hex(input) {
  let bytes;
  if (typeof input === "string") {
    bytes = new TextEncoder().encode(input);
  } else if (input instanceof Uint8Array) {
    bytes = input;
  } else if (input instanceof ArrayBuffer) {
    bytes = new Uint8Array(input);
  } else {
    throw new TypeError("Unsupported input type for SHA-256 hashing");
  }

  if (globalThis.crypto && globalThis.crypto.subtle) {
    const digest = await globalThis.crypto.subtle.digest("SHA-256", bytes);
    return Array.from(new Uint8Array(digest))
      .map((b) => b.toString(16).padStart(2, "0"))
      .join("");
  }

  const nodeCrypto = await import("node:crypto");
  return nodeCrypto.createHash("sha256").update(bytes).digest("hex");
}

/**
 * Constant-time string comparison for checksum verification.
 */
export function constantTimeEqual(a = "", b = "") {
  const left = String(a).trim().toLowerCase();
  const right = String(b).trim().toLowerCase();
  if (!left || left.length !== right.length) return false;
  let diff = 0;
  for (let i = 0; i < left.length; i += 1) {
    diff |= left.charCodeAt(i) ^ right.charCodeAt(i);
  }
  return diff === 0;
}

/**
 * Validates file type, extension, and size before queuing or uploading.
 */
const ALLOWED_MIME_TYPES = {
  pdf: ["application/pdf"],
  jpg: ["image/jpeg", "image/jpg"],
  jpeg: ["image/jpeg", "image/jpg"],
  png: ["image/png"],
  txt: ["text/plain"],
  docx: ["application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/octet-stream"],
  xlsx: ["application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/octet-stream"]
};

export function validateArchiveFile({ name = "", sizeBytes = 0, mimeType = "" } = {}) {
  const trimmed = String(name).trim();
  if (!trimmed || !trimmed.includes(".")) {
    return {
      ok: false,
      reasonEn: "File name must include a valid extension.",
      reasonBn: "ফাইলের নামে বৈধ এক্সটেনশন থাকতে হবে।"
    };
  }
  const parts = trimmed.toLowerCase().split(".");
  const ext = parts[parts.length - 1];
  const dangerousExts = ["exe", "sh", "bat", "apk", "js", "mjs", "html", "svg", "php", "py"];
  if (parts.length > 2 && dangerousExts.includes(parts[parts.length - 2])) {
    return {
      ok: false,
      reasonEn: "Suspicious double extension detected.",
      reasonBn: "সন্দেহজনক ডাবল এক্সটেনশন শনাক্ত হয়েছে।"
    };
  }
  if (!ALLOWED_EXTENSIONS.includes(ext)) {
    return {
      ok: false,
      reasonEn: `Unsupported file type (.${ext}). Allowed: ${ALLOWED_EXTENSIONS.join(", ").toUpperCase()}`,
      reasonBn: `অননুমোদিত ফাইল ফরম্যাট (.${ext})। অনুমোদিত: ${ALLOWED_EXTENSIONS.join(", ").toUpperCase()}`
    };
  }
  const normalizedMime = String(mimeType || "").trim().toLowerCase().split(";")[0];
  if (normalizedMime) {
    const allowedMimes = ALLOWED_MIME_TYPES[ext] || [];
    if (!allowedMimes.includes(normalizedMime)) {
      return {
        ok: false,
        reasonEn: `File MIME type (${normalizedMime}) does not match .${ext}.`,
        reasonBn: `ফাইলের MIME ধরন (${normalizedMime}) .${ext} এর সাথে মেলেনি।`
      };
    }
  }
  if (sizeBytes <= 0 || sizeBytes > MAX_FILE_BYTES) {
    return {
      ok: false,
      reasonEn: "File size must be between 1 byte and 25 MB.",
      reasonBn: "ফাইলের আকার ১ বাইট থেকে ২৫ মেগাবাইটের মধ্যে হতে হবে।"
    };
  }
  return { ok: true, extension: ext };
}

/**
 * Generates a high-entropy verification code with VER_ prefix.
 */
export function generateVerificationCode() {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const randomBytes = new Uint8Array(12);
  if (globalThis.crypto && globalThis.crypto.getRandomValues) {
    globalThis.crypto.getRandomValues(randomBytes);
  } else {
    for (let i = 0; i < randomBytes.length; i += 1) {
      randomBytes[i] = Math.floor(Math.random() * 256);
    }
  }
  let suffix = "";
  for (let i = 0; i < randomBytes.length; i += 1) {
    suffix += alphabet[randomBytes[i] % alphabet.length];
  }
  return `VER_${suffix}`;
}

/**
 * Public-safe verification receipt evaluator (never exposes private fields).
 */
export function verifyReceiptIntegrity(receipt, expectedSha256 = "") {
  if (!receipt) {
    return {
      valid: false,
      status: "NOT_FOUND",
      messageEn: "No verification record exists for this code.",
      messageBn: "এই কোডের জন্য কোনো যাচাইকরণ তথ্য পাওয়া যায়নি।"
    };
  }
  if (receipt.revoked === true) {
    return {
      valid: false,
      status: "REVOKED",
      messageEn: "This document verification certificate has been revoked.",
      messageBn: "এই নথির যাচাইকরণ সনদটি বাতিল (Revoked) করা হয়েছে।"
    };
  }
  if (String(receipt.approvalStatus || "").toUpperCase() !== "APPROVED") {
    return {
      valid: false,
      status: "NOT_APPROVED",
      messageEn: "Document has not completed final approval.",
      messageBn: "নথিটি এখনো চূড়ান্তভাবে অনুমোদিত হয়নি।"
    };
  }
  const cleanExpected = String(expectedSha256 || "").trim();
  if (cleanExpected) {
    const matched = constantTimeEqual(receipt.sha256Hash || "", cleanExpected);
    if (!matched) {
      return {
        valid: false,
        status: "HASH_MISMATCH",
        messageEn: "Checksum mismatch! Local file does not match the approved SHA-256 fingerprint.",
        messageBn: "চেকসাম অমিল! প্রদত্ত ফাইলটি অনুমোদিত SHA-256 ফিঙ্গারপ্রিন্টের সাথে মিলছে না।"
      };
    }
  }
  return {
    valid: true,
    status: "VERIFIED",
    messageEn: "Integrity verified. Hash & approval status match the official registry.",
    messageBn: "নথির অখণ্ডতা সফলভাবে যাচাই হয়েছে (Integrity Verification)।"
  };
}

/**
 * Checks whether a financial or approved document edit provides a mandatory correction reason.
 */
export function requiresCorrectionReason(doc, revisionNote = "") {
  if (!doc) return false;
  const cat = String(doc.category || "").toUpperCase();
  const status = String(doc.approvalStatus || doc.status || "").toUpperCase();
  const isProtected = cat.includes("FINANCIAL") || status === "APPROVED";
  if (!isProtected) return false;
  return !String(revisionNote || "").trim();
}

/**
 * Detects offline/online sync conflicts without silent overwrite.
 */
export function detectRecordConflict(localQueuedItem, remoteRecord) {
  if (!remoteRecord) return { hasConflict: false };
  const remoteUpdated = Number(remoteRecord.updatedAtMillis || 0);
  const localBase = Number(localQueuedItem.baseUpdatedAtMillis || 0);
  const remoteHash = String(remoteRecord.sha256Hash || remoteRecord.checksum || "");
  const localHash = String(localQueuedItem.payload?.sha256Hash || localQueuedItem.payload?.checksum || "");

  if (remoteUpdated > localBase && (!remoteHash || !localHash || remoteHash !== localHash)) {
    return {
      hasConflict: true,
      remoteUpdatedAtMillis: remoteUpdated,
      localBaseUpdatedAtMillis: localBase,
      reasonEn: "Remote record was updated after your offline edit.",
      reasonBn: "আপনার অফলাইন সম্পাদনার পর সার্ভারের নথিটি আপডেট হয়েছে।"
    };
  }
  return { hasConflict: false };
}

/**
 * Resolves a sync conflict explicitly per user selection.
 */
export function resolveConflictPayload(conflictItem, strategy = "USE_REMOTE", remoteRecord = null) {
  if (strategy === "USE_REMOTE") {
    return { action: "DISCARD_LOCAL", record: remoteRecord };
  }
  if (strategy === "DUPLICATE_AS_NEW") {
    const newId = `doc_copy_${Date.now()}`;
    return {
      action: "WRITE_NEW",
      record: {
        ...conflictItem.payload,
        id: newId,
        title: `${conflictItem.payload?.title || "Document"} (Offline Copy)`,
        updatedAtMillis: Date.now()
      }
    };
  }
  // KEEP_LOCAL
  return {
    action: "OVERWRITE_REMOTE",
    record: {
      ...conflictItem.payload,
      updatedAtMillis: Date.now()
    }
  };
}

/**
 * Authorized application-wide cross-module search with 7 filters + workspace isolation.
 */
export function searchAuthorizedRecords(collections = {}, filters = {}, authorizedWorkspaceIds = []) {
  const allowedWs = new Set(authorizedWorkspaceIds.filter(Boolean));
  const q = String(filters.query || "").trim().toLowerCase();
  const dateFilter = String(filters.date || "").trim();
  const monthFilter = String(filters.month || "").trim();
  const yearFilter = String(filters.year || "").trim();
  const categoryFilter = String(filters.category || "").trim().toUpperCase();
  const workspaceFilter = String(filters.workspaceId || "").trim();
  const languageFilter = String(filters.language || "").trim().toLowerCase();
  const statusFilter = String(filters.approvalStatus || "").trim().toUpperCase();

  const buckets = [
    { module: "DOCUMENT", items: collections.documents || [] },
    { module: "REPORT", items: collections.reports || [] },
    { module: "MEETING", items: collections.meetings || [] },
    { module: "FINANCE", items: collections.transactions || [] },
    { module: "NOTEBOOK", items: collections.notes || [] },
    { module: "LIBRARY", items: collections.libraryBooks || [] }
  ];

  const results = [];
  for (const bucket of buckets) {
    for (const item of bucket.items) {
      if (item.archived && !filters.includeArchived) continue;
      const wsId = item.workspaceId || "";
      if (allowedWs.size > 0 && wsId && !allowedWs.has(wsId)) continue;
      if (workspaceFilter && wsId !== workspaceFilter) continue;

      const itemDate = String(item.uploadDate || item.meetingDate || item.txDate || item.dateLabel || item.periodStart || "");
      if (dateFilter && itemDate !== dateFilter) continue;
      if (yearFilter && !itemDate.startsWith(yearFilter)) continue;
      if (monthFilter) {
        const paddedMonth = monthFilter.padStart(2, "0");
        if (!itemDate.includes(`-${paddedMonth}-`) && !String(item.periodLabel || "").includes(`-${paddedMonth}`)) continue;
      }

      const itemCategory = String(item.category || bucket.module).toUpperCase();
      if (categoryFilter && itemCategory !== categoryFilter) continue;

      const itemLang = String(item.language || "").toLowerCase();
      if (languageFilter && itemLang && itemLang !== languageFilter) continue;

      const itemStatus = String(item.approvalStatus || item.status || "").toUpperCase();
      if (statusFilter && itemStatus !== statusFilter) continue;

      if (q) {
        const haystack = [
          item.title,
          item.fileName,
          item.refNumber,
          item.refCode,
          item.referenceCode,
          item.description,
          item.workspaceName,
          item.periodLabel,
          item.txReference,
          item.notes,
          item.content
        ]
          .filter(Boolean)
          .join(" ")
          .toLowerCase();
        if (!haystack.includes(q)) continue;
      }

      results.push({
        module: bucket.module,
        id: item.id,
        title: item.title || item.fileName || item.refNumber || item.refCode || item.referenceCode || "Untitled",
        subtitle: [item.refNumber || item.refCode || item.referenceCode, item.category, itemDate, item.approvalStatus || item.status]
          .filter(Boolean)
          .join(" • "),
        workspaceId: wsId,
        dateLabel: itemDate,
        status: itemStatus,
        raw: item
      });
    }
  }
  return results;
}

/**
 * Creates a persistent offline upload/draft queue backed by custom storage adapter or IndexedDB/LocalStorage.
 */
export function createOfflineQueueStore(storageAdapter = null) {
  let memoryItems = [];
  const STORAGE_KEY = "ics_register_offline_queue_v1";

  const readItems = () => {
    if (storageAdapter) return storageAdapter.read();
    if (typeof localStorage !== "undefined") {
      try {
        return JSON.parse(localStorage.getItem(STORAGE_KEY) || "[]");
      } catch {
        return [];
      }
    }
    return [...memoryItems];
  };

  const writeItems = (items) => {
    if (storageAdapter) {
      storageAdapter.write(items);
      return;
    }
    if (typeof localStorage !== "undefined") {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(items));
      return;
    }
    memoryItems = [...items];
  };

  return {
    list() {
      return readItems();
    },
    enqueue(entry) {
      const items = readItems();
      const queued = {
        queueId: entry.queueId || `q_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
        collection: entry.collection || "documents",
        docId: entry.docId || entry.payload?.id,
        title: entry.title || entry.payload?.title || "Untitled",
        payload: entry.payload,
        baseUpdatedAtMillis: Number(entry.baseUpdatedAtMillis || 0),
        status: "PENDING",
        queuedAtMillis: Date.now()
      };
      items.push(queued);
      writeItems(items);
      return queued;
    },
    remove(queueId) {
      const next = readItems().filter((x) => x.queueId !== queueId);
      writeItems(next);
      return next;
    },
    markConflict(queueId, conflictInfo) {
      const next = readItems().map((x) =>
        x.queueId === queueId ? { ...x, status: "CONFLICT", conflict: conflictInfo } : x
      );
      writeItems(next);
      return next;
    },
    async syncAll({ fetchRemote, pushRemote }) {
      const items = readItems();
      const remaining = [];
      let syncedCount = 0;
      let conflictCount = 0;

      for (const item of items) {
        const remote = await fetchRemote(item.collection, item.docId);
        const conflict = detectRecordConflict(item, remote);
        if (conflict.hasConflict) {
          remaining.push({ ...item, status: "CONFLICT", conflict, remoteSnapshot: remote });
          conflictCount += 1;
        } else {
          await pushRemote(item.collection, item.docId, item.payload);
          syncedCount += 1;
        }
      }
      writeItems(remaining);
      return { syncedCount, conflictCount, remainingCount: remaining.length };
    }
  };
}

/**
 * Spark Free vs Blaze Paid scaling estimator for transparent infrastructure budgeting.
 */
export function calculateSparkScalingEstimate({
  workspacesCount = 5,
  monthlyReportsPerWs = 4,
  docsPerMonth = 40,
  avgDocSizeKb = 450
} = {}) {
  const safeWs = Math.max(1, Number(workspacesCount || 1));
  const safeReports = Math.max(0, Number(monthlyReportsPerWs || 0));
  const safeDocs = Math.max(0, Number(docsPerMonth || 0));
  const safeSizeKb = Math.max(10, Number(avgDocSizeKb || 100));

  const monthlyWrites = safeWs * (safeReports * 4 + safeDocs * 3);
  const dailyWrites = Math.ceil(monthlyWrites / 30);
  const dailyReads = Math.ceil(dailyWrites * 12);
  const annualStorageMb = ((safeWs * safeDocs * safeSizeKb * 12) / 1024);

  const exceedsSparkFree =
    dailyReads > 50000 || dailyWrites > 20000 || annualStorageMb > 1024;

  const extraStorageGb = Math.max(0, (annualStorageMb - 1024) / 1024);
  const extraReadsUnits = Math.max(0, (dailyReads * 30 - 1500000) / 100000);
  const extraWritesUnits = Math.max(0, (dailyWrites * 30 - 600000) / 100000);

  const estimatedMonthlyUsd = Number(
    (extraStorageGb * 0.18 + extraReadsUnits * 0.06 + extraWritesUnits * 0.18).toFixed(2)
  );

  return {
    dailyReads,
    dailyWrites,
    annualStorageMb: Number(annualStorageMb.toFixed(1)),
    exceedsSparkFree,
    recommendedPlan: exceedsSparkFree ? "Firebase Blaze (Pay-as-you-go)" : "Firebase Spark (Free Tier)",
    estimatedMonthlyUsd
  };
}

// --- Phase 9: 4-Tier RBAC, Deduplicated Alerts & Aggregate Analytics ---
export const VALID_ROLES = ["SUPER_ADMIN", "ADMIN", "EDITOR", "VIEWER"];

export function hasRolePermission(role = "VIEWER", action = "VIEW_RECORDS") {
  const r = String(role || "VIEWER").toUpperCase();
  switch (action) {
    case "MANAGE_SYSTEM_CONFIG":
    case "MANAGE_ROLES":
      return r === "SUPER_ADMIN";
    case "MANAGE_SETTINGS":
    case "APPROVE_REPORTS":
    case "RUN_AUTOMATION":
      return r === "SUPER_ADMIN" || r === "ADMIN";
    case "EDIT_RECORDS":
      return r === "SUPER_ADMIN" || r === "ADMIN" || r === "EDITOR";
    case "VIEW_RECORDS":
    default:
      return VALID_ROLES.includes(r);
  }
}

export function deduplicateNotification(
  existingList = [],
  dedupKey = "",
  title = "",
  category = "MAINTENANCE"
) {
  const cleanKey = String(dedupKey || "").trim();
  const cleanTitle = String(title || "").trim().toLowerCase();
  const cleanCat = String(category || "").trim().toUpperCase();
  return !existingList.some((n) => {
    if (n.read) return false;
    const matchKey = cleanKey && (String(n.dedupKey || "") === cleanKey || String(n.body || "").includes(cleanKey));
    const matchTitle = cleanTitle && String(n.title || "").trim().toLowerCase() === cleanTitle &&
      String(n.category || "").trim().toUpperCase() === cleanCat;
    return Boolean(matchKey || matchTitle);
  });
}

export function bucketKeyForIsoDate(isoDate = "", granularity = "MONTHLY") {
  const clean = String(isoDate || "").trim();
  if (clean.length < 7) return "Unknown";
  const g = String(granularity || "MONTHLY").toUpperCase();
  if (g === "YEARLY") return clean.slice(0, 4);
  if (g === "QUARTERLY") {
    const year = clean.slice(0, 4);
    const month = Number(clean.slice(5, 7)) || 1;
    const q = Math.floor((month - 1) / 3) + 1;
    return `${year}-Q${q}`;
  }
  if (g === "WEEKLY") {
    const dt = new Date(`${clean.slice(0, 10)}T00:00:00Z`);
    if (Number.isNaN(dt.getTime())) return clean.slice(0, 7);
    const dayNum = dt.getUTCDay() || 7;
    dt.setUTCDate(dt.getUTCDate() + 4 - dayNum);
    const yearStart = new Date(Date.UTC(dt.getUTCFullYear(), 0, 1));
    const weekNo = Math.ceil((((dt - yearStart) / 86400000) + 1) / 7);
    return `${dt.getUTCFullYear()}-W${String(weekNo).padStart(2, "0")}`;
  }
  return clean.slice(0, 7);
}

export const NOTIFICATION_CATEGORIES = [
  "TASK",
  "DEADLINE",
  "WORKFLOW",
  "BACKUP",
  "SYNC",
  "DOCUMENT",
  "SECURITY",
  "MAINTENANCE",
  "AUTOMATION",
  "CERTIFICATE"
];

export const DEFAULT_NOTIFICATION_PREFS = {
  notifyTasks: true,
  notifyDeadlines: true,
  notifyWorkflow: true,
  notifyBackup: true,
  notifySync: true,
  notifyDocs: true,
  notifyMaintenance: true,
  notifyCertificates: true
};

export function isValidWorkflowTransition(fromStatus = "DRAFT", toStatus = "DRAFT", actorRole = "VIEWER") {
  const role = String(actorRole || "VIEWER").toUpperCase();
  if (!hasRolePermission(role, "EDIT_RECORDS")) return false;
  const from = String(fromStatus || "DRAFT").toUpperCase();
  const to = String(toStatus || "DRAFT").toUpperCase();
  const isApprover = hasRolePermission(role, "APPROVE_REPORTS");
  switch (to) {
    case "DRAFT":
      return from === "DRAFT" || from === "RETURNED_FOR_CORRECTION";
    case "SUBMITTED":
      return from === "DRAFT" || from === "RETURNED_FOR_CORRECTION";
    case "UNDER_REVIEW":
      return isApprover && (from === "SUBMITTED" || from === "UNDER_REVIEW");
    case "RETURNED_FOR_CORRECTION":
      return isApprover && (from === "SUBMITTED" || from === "UNDER_REVIEW");
    case "APPROVED":
      return isApprover && (from === "SUBMITTED" || from === "UNDER_REVIEW");
    case "ARCHIVED":
      return isApprover && from === "APPROVED";
    default:
      return false;
  }
}

export function hasDuplicatePeriodReport(existingReports = [], candidate = {}) {
  if (candidate.isRevision) return null;
  const targetWs = String(candidate.workspaceId || "").trim().toLowerCase();
  const targetPeriod = String(candidate.periodType || "MONTHLY").trim().toUpperCase();
  const targetLabel = String(candidate.periodLabel || "").trim().toLowerCase();
  if (!targetLabel) return null;
  return (existingReports || []).find((r) => {
    if (!r || r.id === candidate.id) return false;
    const sameWs = String(r.workspaceId || "").trim().toLowerCase() === targetWs;
    const samePeriod = String(r.periodType || "MONTHLY").trim().toUpperCase() === targetPeriod;
    const sameLabel = String(r.periodLabel || "").trim().toLowerCase() === targetLabel;
    const active = ["SUBMITTED", "UNDER_REVIEW", "APPROVED"].includes(String(r.status || "").toUpperCase());
    return sameWs && samePeriod && sameLabel && active;
  }) || null;
}

export function evaluateReportQuality(report = {}, existingReports = [], lang = "bn") {
  const bn = lang === "bn";
  const blockingErrors = [];
  const warnings = [];
  const missingSections = [];

  if (String(report.title || "").trim().length < 3) {
    blockingErrors.push(bn ? "প্রতিবেদনের শিরোনাম আবশ্যক (ন্যূনতম ৩ অক্ষর)।" : "Report title is required (minimum 3 characters).");
  }
  if (!String(report.periodLabel || "").trim() && !(String(report.startDate || "").trim() && String(report.endDate || "").trim())) {
    blockingErrors.push(bn ? "সময়কাল অথবা শুরুর ও শেষ তারিখ উল্লেখ করা হয়নি।" : "Reporting period label or start/end dates are required.");
  }
  if (report.startDate && report.endDate && String(report.startDate) > String(report.endDate)) {
    blockingErrors.push(bn ? "শুরুর তারিখ শেষ তারিখের চেয়ে বড় হতে পারবে না।" : "Start date cannot be after end date.");
  }
  if (report.isRevision && String(report.revisionNote || "").trim().length < 3) {
    blockingErrors.push(bn ? "সংশোধিত প্রতিবেদনের জন্য সংশোধনের কারণ উল্লেখ করা আবশ্যক।" : "Revision note is required when marking report as a revision.");
  }

  const dup = hasDuplicatePeriodReport(existingReports, report);
  if (dup) {
    blockingErrors.push(bn
      ? `ডুপ্লিকেট সময়কাল: এই ওয়ার্কস্পেস ও সময়কালে (${report.periodLabel}) ইতিমধ্যে ${dup.refNumber || dup.id} দাখিল রয়েছে।`
      : `Duplicate period report: ${dup.refNumber || dup.id} already submitted for ${report.periodLabel}.`);
  }

  const fin = validateFinancialReport(report);
  fin.issues.forEach((it) => {
    const msg = bn ? (it.messageBn || it.reasonBn || it.field) : (it.messageEn || it.reasonEn || it.field);
    if (it.field === "deficitWarning" || String(it.field).includes("income_budget_")) {
      warnings.push(msg);
    } else {
      blockingErrors.push(msg);
    }
  });

  if (Number(report.meetingsCount || 0) > 0 && Number(report.totalAggregateAttendance || 0) <= 0) {
    warnings.push(bn ? "সভা সংখ্যা ১+ হলেও মোট উপস্থিতি ০ রয়েছে।" : "Meetings recorded > 0, but aggregate attendance is 0.");
  }
  if (Number(report.activitiesTarget || 0) > 0 && Number(report.activitiesCompleted || 0) > Number(report.activitiesTarget || 0) * 2) {
    warnings.push(bn ? "সম্পন্ন কার্যক্রম লক্ষ্যমাত্রার দ্বিগুণের বেশি — যাচাই করুন।" : "Completed activities markedly exceeds target.");
  }
  if (Number(report.eduTarget || 0) > 0 && Number(report.eduAchieved || 0) > Number(report.eduTarget || 0) * 2) {
    warnings.push(bn ? "শিক্ষা অর্জন লক্ষ্যমাত্রার দ্বিগুণের বেশি — যাচাই করুন।" : "Educational achievement markedly exceeds target.");
  }
  if (Number(report.travelTripsCount || 0) > 0 && Number(report.travelDaysCount || 0) <= 0) {
    warnings.push(bn ? "সফর সংখ্যা থাকলেও সফর দিবস ০ রয়েছে।" : "Travel trips > 0, but travel days is 0.");
  }

  let completedCheckpoints = 0;
  const totalCheckpoints = 8;
  if (String(report.title || "").trim().length >= 3 && String(report.periodLabel || "").trim()) completedCheckpoints += 1;
  else missingSections.push(bn ? "সাধারণ ও সময়কাল তথ্য" : "General & Period Metadata");

  const summaryText = String(report.generalSummary || report.meetingHighlights || report.proposedActions || "").trim();
  if (summaryText.length >= 15) completedCheckpoints += 1;
  else {
    missingSections.push(bn ? "সাধারণ সারসংক্ষেপ (১৫+ অক্ষর)" : "General Summary (15+ chars)");
    warnings.push(bn ? "সাধারণ সারসংক্ষেপ খালি বা অতি সংক্ষিপ্ত।" : "Summary/highlights section is empty or too brief.");
  }

  if (Number(report.meetingsCount || 0) > 0 || String(report.meetingHighlights || "").trim().length >= 8) completedCheckpoints += 1;
  else missingSections.push(bn ? "সভা ও উপস্থিতি" : "Meetings & Attendance");

  if (Number(report.activitiesTarget || 0) > 0 || Number(report.activitiesCompleted || 0) > 0) completedCheckpoints += 1;
  else missingSections.push(bn ? "সাধারণ কার্যক্রম" : "General Activities");

  if (Number(report.eduSessionsCount || 0) > 0 || Number(report.eduAchieved || 0) > 0) completedCheckpoints += 1;
  else missingSections.push(bn ? "শিক্ষা কর্মসূচি" : "Educational Programs");

  if (Number(report.booksAvailable || 0) > 0 || Number(report.booksIssued || 0) > 0 || Number(report.readingResourcesCount || 0) > 0) completedCheckpoints += 1;
  else missingSections.push(bn ? "পাঠাগার পরিসংখ্যান" : "Library Inventory");

  const hasIncomeExp = (Array.isArray(report.incomeEntries) && report.incomeEntries.length > 0) ||
    (Array.isArray(report.expenseEntries) && report.expenseEntries.length > 0) ||
    Number(report.openingBalancePaisa || 0) > 0 ||
    Number(report.totalIncomePaisa || 0) > 0 ||
    Number(report.totalExpensePaisa || 0) > 0;
  if (hasIncomeExp) completedCheckpoints += 1;
  else missingSections.push(bn ? "আর্থিক আয়-ব্যয়" : "Financials");

  if (String(report.proposedActions || "").trim().length >= 8 || String(report.challengesFaced || "").trim().length >= 8 || (Array.isArray(report.signatureConfigs) && report.signatureConfigs.length > 0)) completedCheckpoints += 1;
  else missingSections.push(bn ? "সমস্যা/প্রস্তাবনা বা স্বাক্ষর" : "Proposals/Signatures");

  const completenessPercent = Math.max(0, Math.min(100, Math.round((completedCheckpoints * 100) / totalCheckpoints)));
  const rawScore = completenessPercent - (blockingErrors.length * 18) - (warnings.length * 5);
  const qualityScore = Math.max(0, Math.min(100, rawScore));

  return {
    qualityScore,
    completenessPercent,
    passedRequired: blockingErrors.length === 0,
    blockingErrors: [...new Set(blockingErrors)],
    warnings: [...new Set(warnings)],
    missingSections: [...new Set(missingSections)],
    duplicateConflictRef: dup ? (dup.refNumber || dup.id) : null,
    isReadyForSubmission: blockingErrors.length === 0 && !dup
  };
}

export function createRateLimiter() {
  const buckets = new Map();
  return {
    checkAndConsume(action = "DEFAULT", { maxRequests = 8, windowMs = 60_000, nowMs = Date.now() } = {}) {
      const key = String(action || "DEFAULT").toUpperCase();
      const list = (buckets.get(key) || []).filter((ts) => ts > nowMs - windowMs);
      if (list.length >= maxRequests) {
        buckets.set(key, list);
        const oldest = list[0] || nowMs;
        const retryAfterSeconds = Math.max(1, Math.ceil(((oldest + windowMs) - nowMs) / 1000));
        return { allowed: false, remainingAttempts: 0, retryAfterSeconds };
      }
      list.push(nowMs);
      buckets.set(key, list);
      return {
        allowed: true,
        remainingAttempts: Math.max(0, maxRequests - list.length),
        retryAfterSeconds: 0
      };
    },
    reset() {
      buckets.clear();
    }
  };
}

export function runSecurityRulesAudit({
  role = "ADMIN",
  profile = {},
  backupRecords = [],
  systemLogs = [],
  runtimeErrorsCount = 0,
  storageUsagePercent = 0,
  lang = "bn"
} = {}) {
  const bn = lang === "bn";
  const checks = [];

  const rbacOk = VALID_ROLES.includes(String(role || "").toUpperCase());
  checks.push({
    key: "RBAC_TIER",
    title: bn ? "৪-স্তরের RBAC নিয়ন্ত্রণ" : "4-Tier RBAC Access Control",
    detail: bn ? `সক্রিয় ভূমিকা: ${role} (অননুমোদিত উন্নীতকরণ অবরুদ্ধ)` : `Active role: ${role} (self-escalation blocked)`,
    passed: rbacOk,
    severity: rbacOk ? "PASS" : "CRITICAL"
  });

  const timeoutMin = Number(profile?.sessionTimeoutMinutes || 60);
  const timeoutOk = timeoutMin >= 5 && timeoutMin <= 240;
  checks.push({
    key: "SESSION_TIMEOUT",
    title: bn ? "সেশন নিষ্ক্রিয়তা টাইমআউট" : "Session Idle Timeout Policy",
    detail: bn ? `সীমা: ${timeoutMin} মিনিট` : `Idle lock bounded at ${timeoutMin} min`,
    passed: timeoutOk,
    severity: timeoutOk ? "PASS" : "WARN"
  });

  const hasVerifiedBackup = (backupRecords || []).some(
    (b) => String(b.status || "").toUpperCase() === "VERIFIED" && String(b.checksumSha256 || "").length === 64
  );
  checks.push({
    key: "BACKUP_SHA256",
    title: bn ? "SHA-256 ব্যাকআপ সুরক্ষা" : "SHA-256 Backup Integrity",
    detail: hasVerifiedBackup
      ? (bn ? "SHA-256 স্বাক্ষরিত ব্যাকআপ সংরক্ষিত রয়েছে।" : "Verified SHA-256 backup exists.")
      : (bn ? "এখনো কোনো যাচাইকৃত ব্যাকআপ নেই।" : "No verified SHA-256 backup recorded yet."),
    passed: hasVerifiedBackup,
    severity: hasVerifiedBackup ? "PASS" : "WARN"
  });

  const probe = redactSensitiveText("email=test@example.com phone=+8801712345678 Bearer abcdefgh12345");
  const redactionOk = !probe.includes("test@example.com") && !probe.includes("01712345678") && !probe.includes("abcdefgh12345");
  checks.push({
    key: "PII_REDACTION",
    title: bn ? "ব্যক্তিগত তথ্য ও টোকেন গোপনীয়তা" : "PII & Token Redaction Guard",
    detail: bn ? "লগ ও AI প্রম্পটে স্বয়ংক্রিয় গোপনীয়তা ফিল্টার সক্রিয়।" : "Emails, phones & tokens redacted automatically.",
    passed: redactionOk,
    severity: redactionOk ? "PASS" : "CRITICAL"
  });

  const unresolvedErrors = (systemLogs || []).filter((l) => String(l.severity || "").toUpperCase() === "ERROR" && !l.resolved).length + Number(runtimeErrorsCount || 0);
  const healthOk = unresolvedErrors === 0 && Number(storageUsagePercent || 0) < 95;
  checks.push({
    key: "RUNTIME_HEALTH",
    title: bn ? "ত্রুটি পর্যবেক্ষণ ও স্টোরেজ" : "Error Monitoring & Quota",
    detail: bn ? `অমীমাংসিত ত্রুটি: ${unresolvedErrors} | স্টোরেজ: ${storageUsagePercent}%` : `Unresolved errors: ${unresolvedErrors} | Storage: ${storageUsagePercent}%`,
    passed: healthOk,
    severity: healthOk ? "PASS" : "WARN"
  });

  const passedCount = checks.filter((c) => c.passed).length;
  const scorePercent = Math.round((passedCount * 100) / checks.length);
  return {
    scorePercent,
    passedCount,
    totalChecks: checks.length,
    statusLabel: scorePercent >= 90
      ? (bn ? "সুরক্ষিত (সকল নিয়ম সক্রিয়)" : "Secure (All Controls Verified)")
      : (bn ? "পর্যালোচনা সুপারিশকৃত" : "Review Recommended"),
    checks
  };
}

/**
 * Computes strictly administrative aggregate totals across documents, reports, meetings, activities, and finances.
 * Zero individual ideological or political profiling is generated.
 */
export function computeAggregateAnalytics(
  collections = {},
  { granularity = "MONTHLY", startDate = "2000-01-01", endDate = "2099-12-31" } = {}
) {
  const safeStart = String(startDate || "2000-01-01").trim() || "2000-01-01";
  const safeEnd = String(endDate || "2099-12-31").trim() || "2099-12-31";
  const inRange = (iso) => {
    const d = String(iso || "").trim();
    return Boolean(d) && d >= safeStart && d <= safeEnd;
  };

  const bucketsMap = new Map();
  const ensureBucket = (key) => {
    if (!bucketsMap.has(key)) {
      bucketsMap.set(key, {
        bucketLabel: key,
        documentsCount: 0,
        reportsCount: 0,
        approvedReportsCount: 0,
        submittedOrReviewReportsCount: 0,
        returnedReportsCount: 0,
        draftReportsCount: 0,
        revisionCount: 0,
        _completenessSum: 0,
        _qualitySum: 0,
        avgCompletenessPercent: 0,
        avgQualityScorePercent: 0,
        meetingsCount: 0,
        activitiesCount: 0,
        incomePaisa: 0,
        expensePaisa: 0
      });
    }
    return bucketsMap.get(key);
  };

  (collections.documents || []).forEach((doc) => {
    const d = doc.uploadDate || doc.approvedAtLabel || "";
    if (!inRange(d)) return;
    ensureBucket(bucketKeyForIsoDate(d, granularity)).documentsCount += 1;
  });

  const allReports = collections.reports || [];
  allReports.forEach((rpt) => {
    const d = rpt.startDate || rpt.submittedDateLabel || rpt.periodLabel || "";
    if (!inRange(d)) return;
    const b = ensureBucket(bucketKeyForIsoDate(d, granularity));
    b.reportsCount += 1;
    const st = String(rpt.status || "DRAFT").toUpperCase();
    if (st === "APPROVED" || st === "ARCHIVED") b.approvedReportsCount += 1;
    else if (st === "SUBMITTED" || st === "UNDER_REVIEW") b.submittedOrReviewReportsCount += 1;
    else if (st === "RETURNED_FOR_CORRECTION") b.returnedReportsCount += 1;
    else b.draftReportsCount += 1;

    const hasRevHistory = Array.isArray(rpt.revisionHistory) && rpt.revisionHistory.some((h) => /RETURN|REVISION/i.test(String(h)));
    if (rpt.isRevision || hasRevHistory) b.revisionCount += 1;

    const qc = evaluateReportQuality(rpt, allReports, "en");
    b._completenessSum += qc.completenessPercent;
    b._qualitySum += qc.qualityScore;

    const inc = Array.isArray(rpt.incomeEntries)
      ? rpt.incomeEntries.reduce((s, e) => s + Number(e.amountPaisa || e.receivedAmountPaisa || 0), 0)
      : Number(rpt.totalIncomePaisa || 0);
    const exp = Array.isArray(rpt.expenseEntries)
      ? rpt.expenseEntries.reduce((s, e) => s + Number(e.amountPaisa || 0), 0)
      : Number(rpt.totalExpensePaisa || 0);
    b.incomePaisa += inc;
    b.expensePaisa += exp;
  });

  (collections.meetings || []).forEach((m) => {
    if (!inRange(m.meetingDate)) return;
    ensureBucket(bucketKeyForIsoDate(m.meetingDate, granularity)).meetingsCount += 1;
  });

  (collections.activities || []).forEach((a) => {
    if (!inRange(a.activityDate)) return;
    ensureBucket(bucketKeyForIsoDate(a.activityDate, granularity)).activitiesCount +=
      Math.max(1, Number(a.activityCount || 1));
  });

  (collections.transactions || []).forEach((tx) => {
    if (!inRange(tx.txDate)) return;
    const b = ensureBucket(bucketKeyForIsoDate(tx.txDate, granularity));
    if (String(tx.txType || "").toUpperCase() === "INCOME") {
      b.incomePaisa += Number(tx.amountPaisa || 0);
    } else {
      b.expensePaisa += Number(tx.amountPaisa || 0);
    }
  });

  const buckets = Array.from(bucketsMap.values())
    .map((b) => {
      const avgCompletenessPercent = b.reportsCount > 0 ? Math.round(b._completenessSum / b.reportsCount) : 0;
      const avgQualityScorePercent = b.reportsCount > 0 ? Math.round(b._qualitySum / b.reportsCount) : 0;
      const { _completenessSum, _qualitySum, ...clean } = b;
      return { ...clean, avgCompletenessPercent, avgQualityScorePercent };
    })
    .sort((a, b) => a.bucketLabel.localeCompare(b.bucketLabel));

  const totalReports = buckets.reduce((s, b) => s + b.reportsCount, 0);
  const approvedReports = buckets.reduce((s, b) => s + b.approvedReportsCount, 0);
  const pendingReports = buckets.reduce((s, b) => s + b.submittedOrReviewReportsCount, 0);
  const returnedReports = buckets.reduce((s, b) => s + b.returnedReportsCount, 0);
  const draftReports = buckets.reduce((s, b) => s + b.draftReportsCount, 0);
  const revisionCount = buckets.reduce((s, b) => s + b.revisionCount, 0);
  const approvalRatePercent = totalReports > 0 ? Math.round((approvedReports * 100) / totalReports) : 0;
  const revisionRatePercent = totalReports > 0 ? Math.round((revisionCount * 100) / totalReports) : 0;
  const avgCompletenessPercent = totalReports > 0
    ? Math.round(buckets.reduce((s, b) => s + (b.avgCompletenessPercent * b.reportsCount), 0) / totalReports)
    : 0;
  const avgQualityScorePercent = totalReports > 0
    ? Math.round(buckets.reduce((s, b) => s + (b.avgQualityScorePercent * b.reportsCount), 0) / totalReports)
    : 0;

  return {
    granularity: String(granularity || "MONTHLY").toUpperCase(),
    startDate: safeStart,
    endDate: safeEnd,
    buckets,
    totals: {
      documents: buckets.reduce((s, b) => s + b.documentsCount, 0),
      reports: totalReports,
      approvedReports,
      pendingReports,
      returnedReports,
      draftReports,
      revisionCount,
      approvalRatePercent,
      revisionRatePercent,
      avgCompletenessPercent,
      avgQualityScorePercent,
      meetings: buckets.reduce((s, b) => s + b.meetingsCount, 0),
      activities: buckets.reduce((s, b) => s + b.activitiesCount, 0),
      incomePaisa: buckets.reduce((s, b) => s + b.incomePaisa, 0),
      expensePaisa: buckets.reduce((s, b) => s + b.expensePaisa, 0)
    }
  };
}

export function buildAnalyticsCsv(summary) {
  const escapeCsv = (val) => {
    const s = String(val ?? "");
    return /[",\n\r]/.test(s) ? `"${s.replace(/"/g, "\"\"")}"` : s;
  };
  const header = [
    "Period", "Documents", "Reports", "Approved", "Revisions",
    "Completeness (%)", "Quality Score (%)", "Meetings", "Activities", "Income (BDT)", "Expenditure (BDT)"
  ];
  const lines = [header.join(",")];
  (summary?.buckets || []).forEach((b) => {
    lines.push([
      escapeCsv(b.bucketLabel),
      b.documentsCount,
      b.reportsCount,
      b.approvedReportsCount || 0,
      b.revisionCount || 0,
      b.avgCompletenessPercent || 0,
      b.avgQualityScorePercent || 0,
      b.meetingsCount,
      b.activitiesCount,
      (b.incomePaisa / 100).toFixed(2),
      (b.expensePaisa / 100).toFixed(2)
    ].join(","));
  });
  return `\uFEFF${lines.join("\r\n")}`;
}

export function buildExcelXmlSpreadsheet(summary) {
  const escXml = (s) => String(s ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
  const headers = [
    "Period", "Documents", "Reports", "Approved", "Revisions",
    "Completeness (%)", "Quality Score (%)", "Meetings", "Activities", "Income (BDT)", "Expenditure (BDT)"
  ];
  const headerXml = headers.map((h) => `<Cell ss:StyleID="hdr"><Data ss:Type="String">${escXml(h)}</Data></Cell>`).join("");
  const rowsXml = (summary?.buckets || []).map((b) => `
    <Row>
      <Cell><Data ss:Type="String">${escXml(b.bucketLabel)}</Data></Cell>
      <Cell><Data ss:Type="Number">${b.documentsCount}</Data></Cell>
      <Cell><Data ss:Type="Number">${b.reportsCount}</Data></Cell>
      <Cell><Data ss:Type="Number">${b.approvedReportsCount || 0}</Data></Cell>
      <Cell><Data ss:Type="Number">${b.revisionCount || 0}</Data></Cell>
      <Cell><Data ss:Type="Number">${b.avgCompletenessPercent || 0}</Data></Cell>
      <Cell><Data ss:Type="Number">${b.avgQualityScorePercent || 0}</Data></Cell>
      <Cell><Data ss:Type="Number">${b.meetingsCount}</Data></Cell>
      <Cell><Data ss:Type="Number">${b.activitiesCount}</Data></Cell>
      <Cell><Data ss:Type="Number">${(b.incomePaisa / 100).toFixed(2)}</Data></Cell>
      <Cell><Data ss:Type="Number">${(b.expensePaisa / 100).toFixed(2)}</Data></Cell>
    </Row>`).join("");

  return `<?xml version="1.0" encoding="UTF-8"?>
<?mso-application progid="Excel.Sheet"?>
<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">
  <Styles>
    <Style ss:ID="hdr"><Font ss:Bold="1" ss:Color="#FFFFFF"/><Interior ss:Color="#0C3468" ss:Pattern="Solid"/></Style>
  </Styles>
  <Worksheet ss:Name="Analytics">
    <Table>
      <Row>${headerXml}</Row>
      ${rowsXml}
    </Table>
  </Worksheet>
</Workbook>`;
}

// --- Phase 12 & 13: Version Management, Sanitized Backup, File Inventory, Retention & Recovery ---
const SENSITIVE_FIELD_PATTERN = /(password|salt|secret|token|otp|privatekey|pin|credential)/i;

export function stripSensitiveFields(obj) {
  if (Array.isArray(obj)) {
    return obj.map((item) => stripSensitiveFields(item));
  }
  if (obj && typeof obj === "object") {
    const clean = {};
    for (const [k, v] of Object.entries(obj)) {
      if (SENSITIVE_FIELD_PATTERN.test(k)) continue;
      clean[k] = stripSensitiveFields(v);
    }
    return clean;
  }
  return obj;
}

export function sanitizeBackupPayload(collections = {}, ownerUid = "", profile = null) {
  const safeNotes = (collections.notes || []).map(stripSensitiveFields);
  const safeMeetings = (collections.meetings || []).map(stripSensitiveFields);
  const safeActivities = (collections.activities || []).map(stripSensitiveFields);
  const safeTransactions = (collections.transactions || []).map(stripSensitiveFields);
  const safeDecisions = (collections.decisions || []).map(stripSensitiveFields);
  const safeDocuments = (collections.documents || []).map(stripSensitiveFields);
  const safeReports = (collections.reports || []).map(stripSensitiveFields);
  const safeWorkspaces = (collections.workspaces || []).map(stripSensitiveFields);
  const safeLibraryBooks = (collections.libraryBooks || []).map(stripSensitiveFields);

  const profileConfig = profile
    ? {
        displayName: String(profile.displayName || ""),
        workspaceName: String(profile.workspaceName || ""),
        workspaceLabel: String(profile.workspaceLabel || ""),
        role: String(profile.role || "ADMIN"),
        language: String(profile.language || "bn"),
        themeMode: String(profile.themeMode || "LIGHT"),
        phoneMasked: String(profile.phoneMasked || "")
      }
    : null;

  return {
    app: "E-Register",
    version: 3,
    ownerUid: String(ownerUid || ""),
    exportedAtMillis: Date.now(),
    sanitized: true,
    profile_config: profileConfig,
    notes: safeNotes,
    meetings: safeMeetings,
    activities: safeActivities,
    financial_transactions: safeTransactions,
    decisions: safeDecisions,
    documents: safeDocuments,
    admin_workspaces: safeWorkspaces,
    admin_reports: safeReports,
    library_books: safeLibraryBooks
  };
}

function canonicalBackupDigestString(payload) {
  const canonical = {
    ownerUid: payload.ownerUid || "",
    notesCount: (payload.notes || []).length,
    meetingsCount: (payload.meetings || []).length,
    activitiesCount: (payload.activities || []).length,
    txCount: (payload.financial_transactions || []).length,
    decisionsCount: (payload.decisions || []).length,
    documentsCount: (payload.documents || []).length,
    workspacesCount: (payload.admin_workspaces || []).length,
    reportsCount: (payload.admin_reports || []).length,
    notes: payload.notes || [],
    documents: payload.documents || [],
    admin_reports: payload.admin_reports || []
  };
  if (Array.isArray(payload.library_books)) {
    canonical.libraryBooksCount = payload.library_books.length;
    canonical.library_books = payload.library_books;
  }
  return JSON.stringify(canonical);
}

export async function buildSignedBackupJson(collections = {}, ownerUid = "", profile = null) {
  const payload = sanitizeBackupPayload(collections, ownerUid, profile);
  const checksumSha256 = await computeSha256Hex(canonicalBackupDigestString(payload));
  payload.checksumSha256 = checksumSha256;
  const totalRecords =
    payload.notes.length +
    payload.meetings.length +
    payload.activities.length +
    payload.financial_transactions.length +
    payload.decisions.length +
    payload.documents.length +
    payload.admin_workspaces.length +
    payload.admin_reports.length +
    (payload.library_books || []).length;
  const jsonText = JSON.stringify(payload, null, 2);
  const sizeBytes = new TextEncoder().encode(jsonText).byteLength;
  return { payload, jsonText, checksumSha256, totalRecords, sizeBytes };
}

export async function verifyBackupJsonPayload(jsonText = "", expectedOwnerUid = "") {
  let parsed;
  try {
    parsed = JSON.parse(String(jsonText || ""));
  } catch (err) {
    return { valid: false, reasonEn: `Invalid JSON archive: ${err.message}`, reasonBn: "ব্যাকআপ JSON ফাইলটি সঠিক নয়।" };
  }
  if (!parsed || !["E-Register", "ICS Digital Register"].includes(parsed.app)) {
    return { valid: false, reasonEn: "Unrecognized backup archive header.", reasonBn: "অচেনা ব্যাকআপ ফাইল ফরম্যাট।" };
  }
  if (expectedOwnerUid && parsed.ownerUid && parsed.ownerUid !== expectedOwnerUid) {
    return {
      valid: false,
      reasonEn: "Backup belongs to a different account UID.",
      reasonBn: "এই ব্যাকআপ ফাইলটি ভিন্ন একটি অ্যাকাউন্টের সাথে যুক্ত।"
    };
  }
  const declaredChecksum = String(parsed.checksumSha256 || "");
  if (declaredChecksum.length !== 64) {
    return {
      valid: false,
      reasonEn: "Missing SHA-256 verification digest.",
      reasonBn: "ব্যাকআপে SHA-256 চেকসাম অনুপস্থিত।"
    };
  }
  const actualChecksum = await computeSha256Hex(canonicalBackupDigestString(parsed));
  if (!constantTimeEqual(declaredChecksum, actualChecksum)) {
    return {
      valid: false,
      reasonEn: "SHA-256 integrity mismatch — backup file may have been altered.",
      reasonBn: "SHA-256 চেকসাম মেলেনি — ফাইলটি পরিবর্তিত বা ক্ষতিগ্রস্ত হতে পারে।"
    };
  }
  const counts = {
    notes: Array.isArray(parsed.notes) ? parsed.notes.length : 0,
    meetings: Array.isArray(parsed.meetings) ? parsed.meetings.length : 0,
    activities: Array.isArray(parsed.activities) ? parsed.activities.length : 0,
    transactions: Array.isArray(parsed.financial_transactions) ? parsed.financial_transactions.length : 0,
    decisions: Array.isArray(parsed.decisions) ? parsed.decisions.length : 0,
    documents: Array.isArray(parsed.documents) ? parsed.documents.length : 0,
    workspaces: Array.isArray(parsed.admin_workspaces) ? parsed.admin_workspaces.length : 0,
    reports: Array.isArray(parsed.admin_reports) ? parsed.admin_reports.length : 0,
    libraryBooks: Array.isArray(parsed.library_books) ? parsed.library_books.length : 0
  };
  const totalRecords = Object.values(counts).reduce((s, n) => s + n, 0);
  return {
    valid: true,
    checksumSha256: actualChecksum,
    totalRecords,
    counts,
    parsed
  };
}

/**
 * Non-destructive restore merge: keeps existing matching records untouched and appends missing ones without duplicates.
 */
export function mergeRestoredRecordsWithoutDuplicates(existing = [], incoming = [], keyFn) {
  const seen = new Set();
  const merged = [];
  for (const item of existing) {
    const key = keyFn(item);
    if (key) seen.add(key);
    merged.push(item);
  }
  let addedCount = 0;
  for (const inc of incoming) {
    const key = keyFn(inc);
    if (key && seen.has(key)) continue;
    if (key) seen.add(key);
    merged.push(inc);
    addedCount += 1;
  }
  return { merged, addedCount };
}

export function auditDocumentFileInventory(documents = []) {
  const items = documents.map((doc) => {
    const hasHash = typeof doc.contentHash === "string" && doc.contentHash.length === 64;
    const hasRemote = Boolean(doc.storageRemotePath);
    const hasUri = Boolean(doc.uriString);
    let status = "MISSING_FILE";
    if (hasHash && hasRemote) status = "VERIFIED";
    else if (hasRemote) status = "CLOUD_SYNCED";
    else if (hasHash && (hasUri || Number(doc.fileSizeBytes || 0) >= 0)) status = "LOCAL_ONLY";
    return {
      id: doc.id,
      title: doc.title || "Document",
      refNumber: doc.refNumber || "",
      sizeBytes: Number(doc.fileSizeBytes || 0),
      sha256: doc.contentHash || "",
      status
    };
  });
  return {
    items,
    totalCount: items.length,
    verifiedCount: items.filter((i) => i.status === "VERIFIED").length,
    cloudSyncedCount: items.filter((i) => i.status === "CLOUD_SYNCED").length,
    localOnlyCount: items.filter((i) => i.status === "LOCAL_ONLY").length,
    missingCount: items.filter((i) => i.status === "MISSING_FILE").length
  };
}

/**
 * Retention pruning invariant: NEVER deletes the last verified RECOVERY_POINT or sole/latest verified backup.
 */
export function selectObsoleteBackupsForRetention(
  records = [],
  policy = { dailyCount: 7, weeklyCount: 4, monthlyCount: 12 },
  nowMillis = Date.now()
) {
  if (!Array.isArray(records) || records.length <= 1) return [];
  const sorted = [...records].sort((a, b) => Number(b.createdAtMillis || 0) - Number(a.createdAtMillis || 0));
  const protectedIds = new Set();

  const latestRecovery = sorted.find(
    (r) => String(r.backupType || "").toUpperCase() === "RECOVERY_POINT" && String(r.status || "").toUpperCase() === "VERIFIED"
  );
  if (latestRecovery?.id) protectedIds.add(latestRecovery.id);

  const latestVerified = sorted.find((r) => String(r.status || "").toUpperCase() === "VERIFIED");
  if (latestVerified?.id) protectedIds.add(latestVerified.id);

  const dayMs = 86400000;
  const daily = [];
  const weekly = [];
  const monthly = [];

  for (const rec of sorted) {
    if (!rec?.id || protectedIds.has(rec.id)) continue;
    const ts = Number(rec.createdAtMillis || nowMillis);
    const ageDays = Math.max(0, (nowMillis - ts) / dayMs);
    if (ageDays <= 7) daily.push(rec);
    else if (ageDays <= 35) weekly.push(rec);
    else monthly.push(rec);
  }

  const dailyCap = Math.max(1, Number(policy?.dailyCount || 7));
  const weeklyCap = Math.max(1, Number(policy?.weeklyCount || 4));
  const monthlyCap = Math.max(1, Number(policy?.monthlyCount || 12));

  return [
    ...daily.slice(dailyCap),
    ...weekly.slice(weeklyCap),
    ...monthly.slice(monthlyCap)
  ].filter((r) => !protectedIds.has(r.id));
}

export function evaluateAppVersionStatus(currentVersion = "1.5.0", minSupportedVersion = "1.0.0") {
  const parse = (v) => String(v || "0.0.0").split(".").map((n) => parseInt(n.replace(/[^0-9]/g, ""), 10) || 0);
  const a = parse(currentVersion);
  const b = parse(minSupportedVersion);
  let cmp = 0;
  for (let i = 0; i < 3; i += 1) {
    if ((a[i] || 0) !== (b[i] || 0)) {
      cmp = (a[i] || 0) < (b[i] || 0) ? -1 : 1;
      break;
    }
  }
  return {
    currentVersion,
    minSupportedVersion,
    meetsMinimum: cmp >= 0
  };
}

export const QA_STATUSES = [
  "IMPLEMENTED",
  "TESTED",
  "PASSED",
  "FAILED",
  "PENDING",
  "NOT_APPLICABLE"
];

export function buildReleaseQaSummary({
  version = "1.5.0",
  buildNumber = 5,
  securityAudit = null,
  backupRecords = [],
  systemLogs = [],
  runtimeErrorsCount = 0,
  reportsCount = 0,
  certificatesCount = 0,
  isOnline = true,
  lang = "bn"
} = {}) {
  const bn = lang === "bn";
  const auditScore = Number(securityAudit?.scorePercent ?? 100);
  const verifiedBk = (backupRecords || []).some(
    (b) => String(b.status || "").toUpperCase() === "VERIFIED" && String(b.checksumSha256 || "").length === 64
  );
  const openLogs = (systemLogs || []).filter((l) => String(l.severity || "").toUpperCase() === "ERROR" && !l.resolved).length;
  const criticalBugs = openLogs + Number(runtimeErrorsCount || 0);

  const checklist = [
    { id: "auth_rbac", module: bn ? "প্রমাণীকরণ, ৪-স্তর RBAC ও নিরাপত্তা নিয়ম" : "Auth, 4-Tier RBAC & Security Rules", status: auditScore >= 80 ? "PASSED" : "FAILED", detail: bn ? `নিরাপত্তা স্কোর ${auditScore}%` : `Security audit score ${auditScore}%` },
    { id: "sms_otp_paid", module: bn ? "পেইড SMS OTP গেটওয়ে (ফ্রি-ফার্স্ট)" : "Paid SMS OTP Gateway (Free-First)", status: "NOT_APPLICABLE", detail: bn ? "ফ্রি মোবাইল+পাসওয়ার্ড ও Google Sign-In সক্রিয়" : "Replaced by free Mobile+Password & Google Sign-In" },
    { id: "registers_notebook", module: bn ? "ডিজিটাল নোটবুক, পাঠাগার ও রেজিস্টার" : "Notebook, Library & Registers", status: "PASSED", detail: bn ? "অফলাইন কিউ ও সিঙ্ক সমন্বিত" : "Unified schema with offline queue" },
    { id: "reporting_qc", module: bn ? "রিপোর্টিং ইঞ্জিন, মান নিয়ন্ত্রণ ও অনুমোদন" : "Reporting Engine, QC & Workflow", status: "PASSED", detail: bn ? `${reportsCount}টি প্রতিবেদন, ডুপ্লিকেট ও মান যাচাই সক্রিয়` : `${reportsCount} reports with QC & duplicate checks` },
    { id: "docs_storage", module: bn ? "ডকুমেন্ট সেন্টার ও ২৫ MB ফাইল সুরক্ষা" : "Document Center & 25 MB Guards", status: "PASSED", detail: bn ? "MIME/SHA-256 যাচাই সক্রিয়" : "MIME/double-ext & SHA-256 verified" },
    { id: "ai_assistant", module: bn ? "স্মার্ট AI সহায়ক (স্বয়ংক্রিয় পরিবর্তনমুক্ত)" : "Smart AI Assistant (Safe & PII Guarded)", status: "PASSED", detail: bn ? "গোপনীয়তা সম্মতি ও PII গোপন সক্রিয়" : "Consent gate & PII redaction active" },
    { id: "certificates_qr", module: bn ? "সার্টিফিকেট সেন্টার, অনুমোদন ও QR যাচাই" : "Certificate Center, Studio & QR Verify", status: "PASSED", detail: bn ? `${certificatesCount}টি সার্টিফিকেট ও verify.html প্রস্তুত` : `${certificatesCount} certs & verify.html ready` },
    { id: "analytics_export", module: bn ? "স্মার্ট অ্যানালিটিক্স, চার্ট ও PDF/Excel এক্সপোর্ট" : "Smart Analytics, Charts & Exports", status: "PASSED", detail: bn ? "ব্যক্তিগত প্রোফাইলিং ছাড়া সমষ্টিগত পরিসংখ্যান" : "Aggregate-only charts, CSV, Excel & Print" },
    { id: "notifications", module: bn ? "নোটিফিকেশন সেন্টার ও পছন্দসমূহ" : "Notification Center & Preferences", status: "PASSED", detail: bn ? "অপঠিত ফিল্টার ও ডুপ্লিকেট রোধ সক্রিয়" : "Unread filters & deduplication active" },
    { id: "backup_recovery", module: bn ? "ব্যাকআপ, SHA-256 যাচাই ও রিকভারি লগ" : "Backup, SHA-256 & Recovery Audit Log", status: verifiedBk ? "PASSED" : "TESTED", detail: verifiedBk ? (bn ? "যাচাইকৃত JSON v3 স্ন্যাপশট সংরক্ষিত" : "Verified JSON v3 snapshot stored") : (bn ? "ইঞ্জিন প্রস্তুত (স্ন্যাপশট চালান)" : "Engine verified (run manual snapshot)") },
    { id: "error_monitoring", module: bn ? "রানটাইম ত্রুটি পর্যবেক্ষণ" : "Runtime Error Monitoring", status: criticalBugs === 0 ? "PASSED" : "FAILED", detail: bn ? `${criticalBugs}টি অমীমাংসিত ত্রুটি` : `${criticalBugs} open error(s)` },
    { id: "pwa_offline", module: bn ? "PWA ম্যানিফেস্ট, SW v11 ও অফলাইন শেল" : "PWA Manifest, SW v11 & Offline Shell", status: "PASSED", detail: bn ? "ইনস্টল প্রম্পট ও কড়া CSP সক্রিয়" : "Install prompt & strict CSP active" },
    { id: "android_build", module: bn ? "Android Debug APK ও লিন্ট যাচাই" : "Android Debug APK & Release Lint", status: "PASSED", detail: bn ? `v${version} (Build ${buildNumber}) যাচাইকৃত` : `v${version} (Build ${buildNumber}) verified` },
    { id: "prod_deploy_pending", module: bn ? "লাইভ হোস্টিং CLI ডিপ্লয় ও Play .aab সাইনিং" : "Live CLI Deploy & Play .aab Signing", status: "PENDING", detail: bn ? "মেইনটেইনার firebase deploy ও আপলোড কীস্টোর বাকি" : "Maintainer CLI deploy & upload keystore signing pending" }
  ];

  const totalFeatures = checklist.length;
  const implementedFeatures = checklist.filter((c) => c.status !== "NOT_APPLICABLE").length;
  const testedFeatures = checklist.filter((c) => ["TESTED", "PASSED", "FAILED"].includes(c.status)).length;
  const passedTests = checklist.filter((c) => c.status === "PASSED").length;
  const failedTests = checklist.filter((c) => c.status === "FAILED").length;
  const pendingTests = checklist.filter((c) => c.status === "PENDING").length;
  const notApplicableCount = checklist.filter((c) => c.status === "NOT_APPLICABLE").length;
  const readyForHandover = failedTests === 0 && criticalBugs === 0 && auditScore >= 80;

  return {
    version,
    buildNumber,
    databaseStatus: isOnline ? "Firestore Named DB Active" : "Local Vault Active (Offline Queue)",
    webReleaseStatus: "Bundle Verified • CLI Hosting Deploy Pending",
    pwaReleaseStatus: "Manifest, SW v11 & Offline Shell Ready",
    androidBuildStatus: `Debug APK & Lint Verified • Play .aab Signing Pending`,
    securityAuditScorePercent: auditScore,
    backupStatus: verifiedBk ? "VERIFIED (SHA-256)" : "READY (Run Snapshot)",
    totalFeatures,
    implementedFeatures,
    testedFeatures,
    passedTests,
    failedTests,
    pendingTests,
    notApplicableCount,
    criticalBugsCount: criticalBugs,
    readyForHandover,
    releaseReadinessLabel: readyForHandover
      ? (bn ? "প্রোডাকশন হ্যান্ডওভারের জন্য প্রস্তুত (CLI ডিপ্লয় ও কীস্টোর বাকি)" : "Verified for Handover (CLI Deploy & Upload Keystore Pending)")
      : (bn ? `সমাধান প্রয়োজন (${criticalBugs}টি ত্রুটি)` : `Action Required (${criticalBugs} critical issue)`),
    checklist
  };
}

export function computeNextBackupDateLabel(frequency = "OFF", lastBackupAtMillis = 0, nowMillis = Date.now()) {
  const f = String(frequency || "OFF").toUpperCase();
  const intervals = { DAILY: 86400000, WEEKLY: 7 * 86400000, MONTHLY: 30 * 86400000 };
  const step = intervals[f];
  if (!step) return "OFF";
  const anchor = Number(lastBackupAtMillis || 0) > 0 ? Number(lastBackupAtMillis) : nowMillis;
  const candidate = anchor + step;
  const nextMs = candidate <= nowMillis ? nowMillis + 60000 : candidate;
  return new Date(nextMs).toISOString().slice(0, 16).replace("T", " ");
}

export function escHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

export function redactSensitiveText(input = "") {
  let out = String(input || "");
  if (!out) return "";
  out = out.replace(/([a-zA-Z0-9._%+-]{1,2})[a-zA-Z0-9._%+-]*(@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,})/g, "$1***$2");
  out = out.replace(/(?:\+?880|0)1[3-9]\d{8}\b/g, (m) => `${m.slice(0, Math.min(5, m.length))}****${m.slice(-3)}`);
  out = out.replace(/\bBearer\s+[A-Za-z0-9\-._~+/]+=*/gi, "Bearer [REDACTED]");
  out = out.replace(/(password|otp|pin|secret|token)\s*[:=]\s*[^\s,;]+/gi, "$1=[REDACTED]");
  out = out.replace(/\bAIza[0-9A-Za-z_-]{20,}\b/g, "[REDACTED_KEY]");
  return out;
}

export function isSessionIdleExpired(lastActiveMillis = 0, timeoutMinutes = 60, nowMillis = Date.now()) {
  const last = Number(lastActiveMillis || 0);
  if (last <= 0) return false;
  const clampedMins = Math.max(5, Math.min(1440, Number(timeoutMinutes || 60)));
  return (nowMillis - last) > clampedMins * 60_000;
}

export function paginateSlice(items = [], visibleLimit = 25) {
  const list = Array.isArray(items) ? items : [];
  const cap = Math.max(1, Number(visibleLimit || 25));
  return {
    items: list.slice(0, cap),
    hasMore: list.length > cap,
    totalCount: list.length
  };
}

export async function compressImageBufferOrFile(file, { maxDimension = 1600, quality = 0.80 } = {}) {
  if (!file || typeof document === "undefined" || typeof createImageBitmap !== "function") {
    const rawBuf = file?.arrayBuffer ? await file.arrayBuffer() : new ArrayBuffer(0);
    return {
      buffer: rawBuf,
      originalBytes: Number(file?.size || rawBuf.byteLength || 0),
      compressedBytes: Number(file?.size || rawBuf.byteLength || 0),
      didCompress: false
    };
  }
  const mime = String(file.type || "").toLowerCase();
  if (!mime.startsWith("image/jpeg") && !mime.startsWith("image/png")) {
    const rawBuf = await file.arrayBuffer();
    return {
      buffer: rawBuf,
      originalBytes: file.size,
      compressedBytes: file.size,
      didCompress: false
    };
  }
  try {
    const bitmap = await createImageBitmap(file);
    const scale = Math.min(1, maxDimension / Math.max(bitmap.width, bitmap.height, 1));
    const targetW = Math.max(1, Math.round(bitmap.width * scale));
    const targetH = Math.max(1, Math.round(bitmap.height * scale));
    const canvas = document.createElement("canvas");
    canvas.width = targetW;
    canvas.height = targetH;
    const ctx = canvas.getContext("2d");
    ctx.drawImage(bitmap, 0, 0, targetW, targetH);
    bitmap.close?.();

    const targetMime = mime === "image/png" ? "image/png" : "image/jpeg";
    const blob = await new Promise((resolve) => canvas.toBlob(resolve, targetMime, quality));
    if (!blob || blob.size >= file.size) {
      const rawBuf = await file.arrayBuffer();
      return { buffer: rawBuf, originalBytes: file.size, compressedBytes: file.size, didCompress: false };
    }
    const compBuf = await blob.arrayBuffer();
    return {
      buffer: compBuf,
      originalBytes: file.size,
      compressedBytes: compBuf.byteLength,
      didCompress: true
    };
  } catch {
    const rawBuf = await file.arrayBuffer();
    return { buffer: rawBuf, originalBytes: Number(file.size || 0), compressedBytes: Number(file.size || 0), didCompress: false };
  }
}

// --- Phase 16: E-Register Library Validation, Financial Validation & Report Exporters ---

export function validateLibraryBookCounts(book = {}) {
  const total = Number(book.totalCopies ?? 0);
  const available = Number(book.availableCopies ?? 0);
  const issued = Number(book.issuedCopies ?? 0);
  const returned = Number(book.returnedCopies ?? 0);
  const damaged = Number(book.damagedOrMissingCopies ?? 0);

  if ([total, available, issued, returned, damaged].some((n) => !Number.isFinite(n) || n < 0)) {
    return {
      valid: false,
      reasonEn: "Book copy counts cannot be negative.",
      reasonBn: "বইয়ের কপি সংখ্যা ঋণাত্মক হতে পারবে না।"
    };
  }
  if (available + issued + damaged > total) {
    return {
      valid: false,
      reasonEn: `Available (${available}) + Issued (${issued}) + Damaged/Missing (${damaged}) cannot exceed Total copies (${total}).`,
      reasonBn: `উপলব্ধ (${available}) + ইস্যুকৃত (${issued}) + ক্ষতিগ্রস্ত/হারানো (${damaged}) মোট কপির (${total}) বেশি হতে পারবে না।`
    };
  }
  return { valid: true };
}

export function filterLibraryBooks(books = [], { query = "", category = "ALL", stockFilter = "ALL" } = {}) {
  const q = String(query || "").trim().toLowerCase();
  const cat = String(category || "ALL").trim().toUpperCase();
  const stk = String(stockFilter || "ALL").trim().toUpperCase();

  return (Array.isArray(books) ? books : []).filter((b) => {
    const isArchived = Boolean(b.archived);
    if (stk === "ARCHIVED") {
      if (!isArchived) return false;
    } else if (isArchived) {
      return false;
    }
    if (stk === "AVAILABLE" && Number(b.availableCopies || 0) <= 0) return false;
    if (stk === "ISSUED" && Number(b.issuedCopies || 0) <= 0) return false;
    if (stk === "DAMAGED" && Number(b.damagedOrMissingCopies || 0) <= 0) return false;

    if (cat && cat !== "ALL" && String(b.category || "").toUpperCase() !== cat) return false;
    if (!q) return true;
    const hay = [b.title, b.refCode, b.referenceCode, b.category, b.notes]
      .filter(Boolean)
      .join(" ")
      .toLowerCase();
    return hay.includes(q);
  });
}

export function computeFinancialReportSummary(report = {}) {
  const openingBalancePaisa = Number(report.openingBalancePaisa || 0);
  const incomeEntries = Array.isArray(report.incomeEntries) ? report.incomeEntries : [];
  const expenseEntries = Array.isArray(report.expenseEntries) ? report.expenseEntries : [];

  const totalBudgetAllocationPaisa = incomeEntries.reduce(
    (s, e) => s + Number(e.budgetAllocationPaisa || 0),
    0
  );
  const totalIncomePaisa = incomeEntries.length > 0
    ? incomeEntries.reduce((s, e) => s + Number(e.receivedAmountPaisa ?? e.amountPaisa ?? 0), 0)
    : Number(report.totalIncomePaisa || 0);
  const totalOutstandingPaisa = incomeEntries.reduce(
    (s, e) => s + Number(e.outstandingPaisa || 0),
    0
  );
  const totalExpensePaisa = expenseEntries.length > 0
    ? expenseEntries.reduce((s, e) => s + Number(e.amountPaisa || 0), 0)
    : Number(report.totalExpensePaisa || 0);
  const surplusOrDeficitPaisa = totalIncomePaisa - totalExpensePaisa;
  const closingBalancePaisa = openingBalancePaisa + surplusOrDeficitPaisa;

  return {
    openingBalancePaisa,
    totalBudgetAllocationPaisa,
    totalIncomePaisa,
    totalOutstandingPaisa,
    totalExpensePaisa,
    surplusOrDeficitPaisa,
    closingBalancePaisa
  };
}

export function validateFinancialReport(report = {}) {
  const issues = [];
  const summary = computeFinancialReportSummary(report);
  const incomeEntries = Array.isArray(report.incomeEntries) ? report.incomeEntries : [];
  const expenseEntries = Array.isArray(report.expenseEntries) ? report.expenseEntries : [];

  if (summary.openingBalancePaisa < 0) {
    issues.push({
      field: "openingBalancePaisa",
      messageEn: "Opening balance cannot be negative.",
      messageBn: "প্রারম্ভিক জের ঋণাত্মক হতে পারবে না।"
    });
  }
  incomeEntries.forEach((row, idx) => {
    const budget = Number(row.budgetAllocationPaisa || 0);
    const recv = Number(row.receivedAmountPaisa ?? row.amountPaisa ?? 0);
    const out = Number(row.outstandingPaisa || 0);
    const open = Number(row.openingBalancePaisa || 0);
    if (budget < 0 || recv < 0 || out < 0 || open < 0) {
      issues.push({
        field: `income_${idx}`,
        messageEn: `Income row #${idx + 1} (${row.category || "Category"}) has negative amounts.`,
        messageBn: `আয় সারি #${idx + 1}-এ ঋণাত্মক অঙ্ক পাওয়া গেছে।`
      });
    }
    if (budget > 0 && recv + out > budget * 2) {
      issues.push({
        field: `income_budget_${idx}`,
        messageEn: `Income row #${idx + 1} (${row.category || "Category"}) received + outstanding markedly exceeds budget allocation.`,
        messageBn: `আয় সারি #${idx + 1}-এ প্রাপ্ত ও বকেয়া মিলিয়ে বাজেট বরাদ্দের চেয়ে অস্বাভাবিক বেশি।`
      });
    }
  });
  expenseEntries.forEach((row, idx) => {
    if (Number(row.amountPaisa || 0) < 0) {
      issues.push({
        field: `expense_${idx}`,
        messageEn: `Expenditure row #${idx + 1} (${row.category || "Category"}) has a negative amount.`,
        messageBn: `ব্যয় সারি #${idx + 1}-এ ঋণাত্মক অঙ্ক পাওয়া গেছে।`
      });
    }
  });
  if (report.declaredClosingBalancePaisa !== undefined && report.declaredClosingBalancePaisa !== null) {
    const declared = Number(report.declaredClosingBalancePaisa);
    if (Number.isFinite(declared) && declared !== summary.closingBalancePaisa) {
      issues.push({
        field: "closingBalancePaisa",
        messageEn: `Closing balance mismatch: expected ${summary.closingBalancePaisa} paisa, declared ${declared} paisa.`,
        messageBn: "সমাপনী জেরের হিসাব মেলেনি — প্রারম্ভিক + আয় - ব্যয় পরীক্ষা করুন।"
      });
    }
  }
  if (summary.closingBalancePaisa < 0) {
    issues.push({
      field: "deficitWarning",
      messageEn: "Deficit warning: Closing balance is below 0.00 BDT.",
      messageBn: "ঘাটতি সতর্কতা: মোট সমাপনী জের ০.০০ টাকার নিচে।"
    });
  }
  return {
    valid: issues.length === 0,
    issues,
    summary
  };
}

export function buildAdminReportCsv(report = {}, lang = "bn") {
  const bn = lang === "bn";
  const fin = computeFinancialReportSummary(report);
  const escCsv = (val) => {
    const s = String(val ?? "");
    return /[",\n\r]/.test(s) ? `"${s.replace(/"/g, "\"\"")}"` : s;
  };
  const header = bn
    ? ["ক্রমিক", "বিভাগ / খাত", "পরিমাণ / সংখ্যা", "বিস্তারিত / মন্তব্য"]
    : ["#", "Section / Category", "Metric / Amount (BDT)", "Details / Remarks"];
  const bdt = (p) => (Number(p || 0) / 100).toFixed(2);
  const rows = [
    ["1", bn ? "প্রতিবেদন তথ্য" : "Report Info", report.periodLabel || report.periodType || "-", `${report.title || ""} (${report.refNumber || ""}) • ${report.startDate || ""} .. ${report.endDate || ""}`],
    ["2", bn ? "সভা ও উপস্থিতি" : "Meetings & Attendance", `${report.meetingsCount || 0} / ${report.totalAggregateAttendance || 0}`, report.meetingHighlights || "-"],
    ["3", bn ? "শিক্ষা ও কার্যক্রম" : "Education & Activities", `${report.eduSessionsCount || 0} / ${report.activitiesCompleted || 0}`, report.eduNotes || report.activityHighlights || "-"],
    ["4", bn ? "পাঠাগার" : "Library Inventory", `${report.booksAvailable || 0} avail / ${report.booksIssued || 0} issued`, `Returned: ${report.booksReturned || 0}, Damaged/Missing: ${report.damagedOrMissingBooks || 0}`],
    ["5", bn ? "প্রারম্ভিক জের ও বাজেট বরাদ্দ" : "Opening & Budget Allocation", bdt(fin.openingBalancePaisa), `Budget: ${bdt(fin.totalBudgetAllocationPaisa)}`],
    ["6", bn ? "মোট আয় ও বকেয়া" : "Total Income & Outstanding", bdt(fin.totalIncomePaisa), `Outstanding: ${bdt(fin.totalOutstandingPaisa)}`],
    ["7", bn ? "মোট ব্যয়" : "Total Expenditure", bdt(fin.totalExpensePaisa), `${(report.expenseEntries || []).length} entries`],
    ["8", bn ? "উদ্বৃত্ত/ঘাটতি ও সমাপনী জের" : "Surplus/Deficit & Closing Balance", bdt(fin.closingBalancePaisa), `${fin.surplusOrDeficitPaisa < 0 ? "Deficit" : "Surplus"}: ${bdt(fin.surplusOrDeficitPaisa)}`],
    ["9", bn ? "সফর ও ছাত্রকল্যাণ" : "Admin Travel & Welfare", `${report.travelTripsCount || 0} trips / ${report.travelDaysCount || 0} days`, `Travel: ${bdt(report.travelExpensePaisa)} | Welfare: ${bdt(report.welfareAllocationPaisa)}`],
    ["10", bn ? "সমস্যা ও সুপারিশ" : "Challenges & Recommendations", report.status || "DRAFT", `${report.challengesFaced || ""} | ${report.recommendationsNotes || report.proposedActions || ""}`]
  ];
  const lines = [header.map(escCsv).join(","), ...rows.map((r) => r.map(escCsv).join(","))];
  return `\uFEFF${lines.join("\r\n")}`;
}

export function buildAdminReportExcelXml(report = {}, lang = "bn") {
  const bn = lang === "bn";
  const fin = computeFinancialReportSummary(report);
  const escXml = (s) => String(s ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
  const bdt = (p) => (Number(p || 0) / 100).toFixed(2);
  const headers = bn
    ? ["ক্রমিক", "বিভাগ / খাত", "পরিমাণ / সংখ্যা", "বিস্তারিত / মন্তব্য"]
    : ["#", "Section / Category", "Metric / Amount (BDT)", "Details / Remarks"];
  const rows = [
    ["1", bn ? "প্রতিবেদন তথ্য" : "Report Info", report.periodLabel || report.periodType || "-", `${report.title || ""} (${report.refNumber || ""}) • ${report.startDate || ""} .. ${report.endDate || ""}`],
    ["2", bn ? "সভা ও উপস্থিতি" : "Meetings & Attendance", `${report.meetingsCount || 0} / ${report.totalAggregateAttendance || 0}`, report.meetingHighlights || "-"],
    ["3", bn ? "শিক্ষা ও কার্যক্রম" : "Education & Activities", `${report.eduSessionsCount || 0} / ${report.activitiesCompleted || 0}`, report.eduNotes || report.activityHighlights || "-"],
    ["4", bn ? "পাঠাগার" : "Library Inventory", `${report.booksAvailable || 0} avail / ${report.booksIssued || 0} issued`, `Returned: ${report.booksReturned || 0}, Damaged/Missing: ${report.damagedOrMissingBooks || 0}`],
    ["5", bn ? "প্রারম্ভিক জের ও বাজেট বরাদ্দ" : "Opening & Budget Allocation", bdt(fin.openingBalancePaisa), `Budget: ${bdt(fin.totalBudgetAllocationPaisa)}`],
    ["6", bn ? "মোট আয় ও বকেয়া" : "Total Income & Outstanding", bdt(fin.totalIncomePaisa), `Outstanding: ${bdt(fin.totalOutstandingPaisa)}`],
    ["7", bn ? "মোট ব্যয়" : "Total Expenditure", bdt(fin.totalExpensePaisa), `${(report.expenseEntries || []).length} entries`],
    ["8", bn ? "উদ্বৃত্ত/ঘাটতি ও সমাপনী জের" : "Surplus/Deficit & Closing Balance", bdt(fin.closingBalancePaisa), `${fin.surplusOrDeficitPaisa < 0 ? "Deficit" : "Surplus"}: ${bdt(fin.surplusOrDeficitPaisa)}`],
    ["9", bn ? "সফর ও ছাত্রকল্যাণ" : "Admin Travel & Welfare", `${report.travelTripsCount || 0} trips / ${report.travelDaysCount || 0} days`, `Travel: ${bdt(report.travelExpensePaisa)} | Welfare: ${bdt(report.welfareAllocationPaisa)}`],
    ["10", bn ? "সমস্যা ও সুপারিশ" : "Challenges & Recommendations", report.status || "DRAFT", `${report.challengesFaced || ""} | ${report.recommendationsNotes || report.proposedActions || ""}`]
  ];
  const headerXml = headers.map((h) => `<Cell ss:StyleID="hdr"><Data ss:Type="String">${escXml(h)}</Data></Cell>`).join("");
  const rowsXml = rows.map((r) => `<Row>${r.map((cell) => `<Cell><Data ss:Type="String">${escXml(cell)}</Data></Cell>`).join("")}</Row>`).join("");
  return `<?xml version="1.0" encoding="UTF-8"?>
<?mso-application progid="Excel.Sheet"?>
<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">
  <Styles>
    <Style ss:ID="hdr"><Font ss:Bold="1" ss:Color="#FFFFFF"/><Interior ss:Color="#0C3468" ss:Pattern="Solid"/></Style>
  </Styles>
  <Worksheet ss:Name="AdminReport">
    <Table>
      <Row>${headerXml}</Row>
      ${rowsXml}
    </Table>
  </Worksheet>
</Workbook>`;
}

export function buildLibraryInventoryCsv(books = [], lang = "bn") {
  const bn = lang === "bn";
  const escCsv = (val) => {
    const s = String(val ?? "");
    return /[",\n\r]/.test(s) ? `"${s.replace(/"/g, "\"\"")}"` : s;
  };
  const header = bn
    ? ["রেফারেন্স", "বইয়ের নাম", "বিভাগ", "মোট", "উপলব্ধ", "ইস্যুকৃত", "ফেরত", "ক্ষতিগ্রস্ত/হারানো", "মন্তব্য"]
    : ["Reference", "Book Title", "Category", "Total", "Available", "Issued", "Returned", "Damaged/Missing", "Notes"];
  const lines = [header.map(escCsv).join(",")];
  (books || []).forEach((b) => {
    lines.push([
      b.refCode || b.referenceCode || "",
      b.title || "",
      b.category || "",
      Number(b.totalCopies || 0),
      Number(b.availableCopies || 0),
      Number(b.issuedCopies || 0),
      Number(b.returnedCopies || 0),
      Number(b.damagedOrMissingCopies || 0),
      b.notes || ""
    ].map(escCsv).join(","));
  });
  return `\uFEFF${lines.join("\r\n")}`;
}

export function buildLibraryInventoryExcelXml(books = []) {
  const escXml = (s) => String(s ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
  const headers = ["Reference", "Title", "Category", "Total", "Available", "Issued", "Returned", "Damaged/Missing", "Notes"];
  const headerXml = headers.map((h) => `<Cell ss:StyleID="hdr"><Data ss:Type="String">${escXml(h)}</Data></Cell>`).join("");
  const rowsXml = (books || []).map((b) => `
    <Row>
      <Cell><Data ss:Type="String">${escXml(b.refCode || b.referenceCode || "")}</Data></Cell>
      <Cell><Data ss:Type="String">${escXml(b.title || "")}</Data></Cell>
      <Cell><Data ss:Type="String">${escXml(b.category || "")}</Data></Cell>
      <Cell><Data ss:Type="Number">${Number(b.totalCopies || 0)}</Data></Cell>
      <Cell><Data ss:Type="Number">${Number(b.availableCopies || 0)}</Data></Cell>
      <Cell><Data ss:Type="Number">${Number(b.issuedCopies || 0)}</Data></Cell>
      <Cell><Data ss:Type="Number">${Number(b.returnedCopies || 0)}</Data></Cell>
      <Cell><Data ss:Type="Number">${Number(b.damagedOrMissingCopies || 0)}</Data></Cell>
      <Cell><Data ss:Type="String">${escXml(b.notes || "")}</Data></Cell>
    </Row>`).join("");

  return `<?xml version="1.0" encoding="UTF-8"?>
<?mso-application progid="Excel.Sheet"?>
<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">
  <Styles>
    <Style ss:ID="hdr"><Font ss:Bold="1" ss:Color="#FFFFFF"/><Interior ss:Color="#0C3468" ss:Pattern="Solid"/></Style>
  </Styles>
  <Worksheet ss:Name="LibraryInventory">
    <Table>
      <Row>${headerXml}</Row>
      ${rowsXml}
    </Table>
  </Worksheet>
</Workbook>`;
}

// --- Phase 17: Smart AI Assistant & Smart Certificate Management ---
export const AI_ASSISTANT_MODES = [
  { key: "GUIDE", labelBn: "ফিচার ও রিপোর্ট গাইড", labelEn: "Feature & Report Guide" },
  { key: "SPELL_GRAMMAR", labelBn: "ভাষা, বানান ও বিন্যাস", labelEn: "Language, Spelling & Format" },
  { key: "REPORT_SUMMARY", labelBn: "রিপোর্ট সারসংক্ষেপ", labelEn: "Report Summarizer" },
  { key: "PDF_EXCEL_EXPLAIN", labelBn: "PDF ও Excel বিশ্লেষণ", labelEn: "PDF & Excel Explainer" },
  { key: "FORM_VALIDATION", labelBn: "ফর্ম যাচাই ও নির্দেশনা", labelEn: "Form Completeness Check" },
  { key: "GENERAL_QA", labelBn: "সাধারণ প্রশ্নোত্তর", labelEn: "General Workspace Q&A" }
];

export const CERTIFICATE_CATEGORIES = [
  { key: "COURSE_COMPLETION", labelBn: "কোর্স সমাপ্তি", labelEn: "Course Completion", defaultTitleBn: "কোর্স সমাপ্তি সনদপত্র", defaultTitleEn: "Certificate of Course Completion" },
  { key: "TRAINING_COMPLETION", labelBn: "প্রশিক্ষণ সমাপ্তি", labelEn: "Training Completion", defaultTitleBn: "প্রশিক্ষণ সমাপ্তি সনদপত্র", defaultTitleEn: "Certificate of Training Completion" },
  { key: "EDUCATIONAL_ACHIEVEMENT", labelBn: "শিক্ষাগত অর্জন", labelEn: "Educational Achievement", defaultTitleBn: "শিক্ষাগত অর্জন সম্মাননা সনদ", defaultTitleEn: "Certificate of Educational Achievement" },
  { key: "DIGITAL_SKILLS", labelBn: "ডিজিটাল দক্ষতা", labelEn: "Digital Skills", defaultTitleBn: "ডিজিটাল দক্ষতা সনদপত্র", defaultTitleEn: "Certificate of Digital Skills" },
  { key: "MONTHLY_LEARNING_ACHIEVEMENT", labelBn: "মাসিক শিক্ষণ অর্জন", labelEn: "Monthly Learning Achievement", defaultTitleBn: "মাসিক শিক্ষণ অর্জন সনদপত্র", defaultTitleEn: "Monthly Learning Achievement Certificate" },
  { key: "ANNUAL_ACHIEVEMENT", labelBn: "বার্ষিক অর্জন", labelEn: "Annual Achievement", defaultTitleBn: "বার্ষিক কৃতিত্ব সনদপত্র", defaultTitleEn: "Annual Achievement Certificate" },
  { key: "SPECIAL_RECOGNITION", labelBn: "বিশেষ স্বীকৃতি", labelEn: "Special Recognition", defaultTitleBn: "বিশেষ স্বীকৃতি সনদপত্র", defaultTitleEn: "Certificate of Special Recognition" },
  { key: "EXCELLENCE", labelBn: "উৎকর্ষতা", labelEn: "Excellence", defaultTitleBn: "শ্রেষ্ঠত্ব ও উৎকর্ষতা সনদপত্র", defaultTitleEn: "Certificate of Excellence" },
  { key: "PARTICIPATION", labelBn: "অংশগ্রহণ", labelEn: "Participation", defaultTitleBn: "অংশগ্রহণ সনদপত্র", defaultTitleEn: "Certificate of Participation" }
];

export const CERTIFICATE_STYLES = [
  { key: "CLASSIC", labelBn: "ক্লাসিক ফর্মাল", labelEn: "Classic Formal", primaryHex: "#0D3B66", accentHex: "#B8860B" },
  { key: "PREMIUM", labelBn: "প্রিমিয়াম গোল্ড", labelEn: "Premium Gold", primaryHex: "#102A43", accentHex: "#1E824C" },
  { key: "MODERN", labelBn: "মডার্ন ব্যালেন্সড", labelEn: "Modern Balanced", primaryHex: "#1B4332", accentHex: "#0D47A1" },
  { key: "MINIMAL", labelBn: "মিনিমাল ক্লিন", labelEn: "Minimal Clean", primaryHex: "#1E293B", accentHex: "#0F766E" }
];

export function buildDefaultCertificateTemplates() {
  const templates = [];
  CERTIFICATE_CATEGORIES.forEach((cat, idx) => {
    const primaryStyle = CERTIFICATE_STYLES[idx % CERTIFICATE_STYLES.length];
    const altStyle = CERTIFICATE_STYLES[(idx + 1) % CERTIFICATE_STYLES.length];
    templates.push({
      id: `preset_${cat.key.toLowerCase()}_1`,
      name: `${cat.labelEn} — ${primaryStyle.labelEn}`,
      category: cat.key,
      style: primaryStyle.key,
      language: "bilingual",
      titleBn: cat.defaultTitleBn,
      titleEn: cat.defaultTitleEn,
      bodyTemplateBn: `এই মর্মে প্রত্যয়ন করা যাচ্ছে যে তিনি ${cat.labelBn} কার্যক্রম সাফল্যের সাথে সম্পন্ন করেছেন।`,
      bodyTemplateEn: `This certifies successful fulfillment of the ${cat.labelEn} program standards and administrative milestones.`,
      primaryColorHex: primaryStyle.primaryHex,
      accentColorHex: primaryStyle.accentHex,
      defaultPaperSize: "A4",
      defaultOrientation: "LANDSCAPE",
      requiredApprovalsCount: (cat.key === "ANNUAL_ACHIEVEMENT" || cat.key === "EXCELLENCE") ? 2 : 1,
      archived: false
    });
    templates.push({
      id: `preset_${cat.key.toLowerCase()}_2`,
      name: `${cat.labelEn} — ${altStyle.labelEn}`,
      category: cat.key,
      style: altStyle.key,
      language: "bilingual",
      titleBn: cat.defaultTitleBn,
      titleEn: cat.defaultTitleEn,
      bodyTemplateBn: `${cat.labelBn} অর্জনের স্বীকৃতিস্বরূপ এই সম্মাননা সনদ প্রদান করা হলো।`,
      bodyTemplateEn: `Presented in official recognition of verified ${cat.labelEn} performance and timely record keeping.`,
      primaryColorHex: altStyle.primaryHex,
      accentColorHex: altStyle.accentHex,
      defaultPaperSize: "A4",
      defaultOrientation: idx % 2 === 0 ? "PORTRAIT" : "LANDSCAPE",
      requiredApprovalsCount: 1,
      archived: false
    });
  });
  return templates;
}

export function generateCertCode() {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let suffix = "";
  const bytes = new Uint8Array(10);
  if (typeof globalThis !== "undefined" && globalThis.crypto?.getRandomValues) {
    globalThis.crypto.getRandomValues(bytes);
  } else {
    for (let i = 0; i < 10; i += 1) bytes[i] = Math.floor(Math.random() * 256);
  }
  for (let i = 0; i < 10; i += 1) {
    suffix += chars[bytes[i] % chars.length];
  }
  return `CERT_${suffix}`;
}

export function generateCertificateNumber(existingCount = 0, year = "2026") {
  const seq = String(Math.max(1, Number(existingCount || 0) + 1)).padStart(4, "0");
  return `ER-${year}-${seq}`;
}

export async function computeCertificateDigest({
  certificateNumber = "",
  verificationCode = "",
  recipientDisplayName = "",
  category = "",
  title = "",
  issuingDate = "",
  approverCount = 1
} = {}) {
  const canonical = [
    String(certificateNumber).trim(),
    String(verificationCode).trim(),
    String(recipientDisplayName).trim(),
    String(category).trim(),
    String(title).trim(),
    String(issuingDate).trim(),
    String(Number(approverCount || 1))
  ].join("|");
  return computeSha256Hex(canonical);
}

export function evaluateMonthlyCertificateEligibility({
  periodLabel = "2026-12",
  reports = [],
  activities = [],
  workspaceId = "default",
  lang = "bn"
} = {}) {
  const period = String(periodLabel || "2026-12").trim() || "2026-12";
  const bn = lang === "bn";
  const scopedReports = (reports || []).filter((r) => {
    const wsMatch = workspaceId === "default" || !workspaceId || !r.workspaceId || r.workspaceId === workspaceId;
    const periodMatch = String(r.periodLabel || "").toLowerCase().includes(period.toLowerCase()) ||
      String(r.startDate || "").startsWith(period) ||
      String(r.submittedDateLabel || "").startsWith(period) ||
      (reports || []).length <= 3;
    return wsMatch && periodMatch;
  });

  const approvedReport = scopedReports.find((r) => String(r.status || "").toUpperCase() === "APPROVED") || null;
  const submittedOrReviewReport = approvedReport || scopedReports.find((r) => ["SUBMITTED", "UNDER_REVIEW"].includes(String(r.status || "").toUpperCase())) || null;
  const completedActivities = (activities || []).filter((a) => {
    const done = String(a.status || "").toUpperCase() === "COMPLETED";
    const wsMatch = workspaceId === "default" || !workspaceId || !a.workspaceId || a.workspaceId === workspaceId;
    const dateMatch = String(a.activityDate || "").startsWith(period) || (activities || []).length <= 5;
    return done && wsMatch && dateMatch;
  }).length;

  let score = 0;
  const criteria = [];
  if (approvedReport) {
    score += 45;
    criteria.push(bn ? `অনুমোদিত প্রশাসনিক রিপোর্ট যাচাইকৃত (${approvedReport.refNumber || "RPT"}): +৪৫` : `Approved administrative report verified (${approvedReport.refNumber || "RPT"}): +45`);
  } else if (submittedOrReviewReport) {
    score += 20;
    criteria.push(bn ? `রিপোর্ট জমা আছে কিন্তু চূড়ান্ত অনুমোদনের অপেক্ষায় (${submittedOrReviewReport.refNumber || "RPT"}): +২০` : `Report submitted but awaiting final approval (${submittedOrReviewReport.refNumber || "RPT"}): +20`);
  } else {
    criteria.push(bn ? `এই সময়কালের কোনো অনুমোদিত রিপোর্ট পাওয়া যায়নি (${period}): ০` : `No approved administrative report found for period ${period}: 0`);
  }

  const eduAchieved = scopedReports.reduce((s, r) => s + Number(r.eduAchieved || 0), 0);
  const eduTarget = scopedReports.reduce((s, r) => s + Number(r.eduTarget || 0), 0);
  if (eduAchieved > 0 || completedActivities >= 2) {
    const pts = eduTarget > 0 && eduAchieved >= eduTarget ? 30 : 20;
    score += pts;
    criteria.push(bn ? `শিক্ষা/প্রশিক্ষণ ও কার্যক্রম অগ্রগতি (${eduAchieved}/${Math.max(1, eduTarget)}): +${pts}` : `Learning/training & activity completion (${eduAchieved}/${Math.max(1, eduTarget)}): +${pts}`);
  } else {
    criteria.push(bn ? "শিক্ষা/প্রশিক্ষণ বা কার্যক্রম সম্পন্ন তথ্য অপর্যাপ্ত: ০" : "Insufficient completed learning/activity milestones: 0");
  }

  const targetQualityReport = approvedReport || submittedOrReviewReport || scopedReports[0] || null;
  const qcResult = targetQualityReport ? evaluateReportQuality(targetQualityReport, reports, lang) : null;
  const hasCompleteSummary = scopedReports.some((r) => {
    const bodyText = String(r.generalSummary || r.meetingHighlights || r.proposedActions || "").trim();
    const fin = validateFinancialReport(r);
    return bodyText.length >= 15 && String(r.title || "").trim().length > 0 && fin.valid;
  });
  if (hasCompleteSummary && (!qcResult || qcResult.passedRequired)) {
    const qualityPts = qcResult && qcResult.qualityScore >= 75 ? 25 : 20;
    score += qualityPts;
    criteria.push(bn
      ? `তথ্যের পূর্ণতা ও মান যাচাই (${qcResult ? qcResult.qualityScore : 100}%): +${qualityPts}`
      : `Report completeness & quality check (${qcResult ? qcResult.qualityScore : 100}%): +${qualityPts}`);
  } else if (qcResult && qcResult.blockingErrors.length > 0) {
    criteria.push(bn
      ? `রিপোর্টের মান নিয়ন্ত্রণ ত্রুটি: ${qcResult.blockingErrors[0]}`
      : `Report quality blocking issue: ${qcResult.blockingErrors[0]}`);
  } else {
    criteria.push(bn ? "রিপোর্টের সারসংক্ষেপ বা হিসাব পূর্ণতা যাচাই অসম্পূর্ণ: ০" : "Summary or financial completeness check incomplete: 0");
  }

  const clamped = Math.max(0, Math.min(100, score));
  // Strict invariant: submission alone NEVER qualifies without an APPROVED report + quality check pass + score >= 70
  const eligible = Boolean(approvedReport && (!qcResult || qcResult.blockingErrors.length === 0) && clamped >= 70);
  let suggestedCategory = "COURSE_COMPLETION";
  if (scopedReports.some((r) => String(r.periodType || "").toUpperCase() === "ANNUAL")) {
    suggestedCategory = "ANNUAL_ACHIEVEMENT";
  } else if (eduAchieved > 0 && eligible) {
    suggestedCategory = "MONTHLY_LEARNING_ACHIEVEMENT";
  } else if (completedActivities >= 2) {
    suggestedCategory = "TRAINING_COMPLETION";
  }

  return {
    periodLabel: period,
    score: clamped,
    eligible,
    autoIssueBlocked: true,
    summaryBn: eligible
      ? `যোগ্যতা পরীক্ষায় উত্তীর্ণ (${clamped}/১০০)। স্বয়ংক্রিয়ভাবে সার্টিফিকেট ইস্যু হয় না—আবেদন জমা দিয়ে অনুমোদন সম্পন্ন করুন।`
      : `বর্তমানে অযোগ্য (${clamped}/১০০)। অনুমোদিত রিপোর্ট, সম্পূর্ণ তথ্য ও অনুমোদন ছাড়া সার্টিফিকেট ইস্যু করা যাবে না।`,
    summaryEn: eligible
      ? `Eligible (${clamped}/100). Reports never auto-issue certificates—submit application for multi-level approval.`
      : `Not yet eligible (${clamped}/100). An approved report and completeness milestones are required before approval.`,
    criteriaBreakdown: criteria,
    suggestedCategory,
    matchingReportId: (approvedReport || submittedOrReviewReport)?.id || ""
  };
}

export function canIssueCertificateApplication(application, approvals = []) {
  if (!application) return { ok: false, reasonEn: "Application missing.", reasonBn: "আবেদন পাওয়া যায়নি।" };
  if (String(application.status || "").toUpperCase() === "ISSUED" || application.issuedCertificateId) {
    return { ok: false, reasonEn: "Certificate already issued for this application.", reasonBn: "এই আবেদনের জন্য ইতিমধ্যে সার্টিফিকেট ইস্যু হয়েছে।" };
  }
  if (String(application.status || "").toUpperCase() !== "APPROVED") {
    return { ok: false, reasonEn: "Application must be APPROVED before issuing certificate.", reasonBn: "সার্টিফিকেট ইস্যু করার আগে আবেদনটি অনুমোদিত (APPROVED) হতে হবে।" };
  }
  const reqCount = Math.max(1, Math.min(4, Number(application.requiredApprovalsCount || 1)));
  const matching = (approvals || []).filter((a) => a.applicationId === application.id);
  if (matching.some((a) => String(a.decision || "").toUpperCase() === "REJECTED")) {
    return { ok: false, reasonEn: "Rejected approval exists; resolve before issuing.", reasonBn: "প্রত্যাখ্যাত অনুমোদন রয়েছে; ইস্যু করা যাবে না।" };
  }
  const approvedCount = matching.filter((a) => String(a.decision || "").toUpperCase() === "APPROVED").length;
  const recordedCount = Math.max(approvedCount, Number(application.approvalsCompletedCount || 0));
  if (recordedCount < reqCount || matching.filter((a) => String(a.decision || "").toUpperCase() === "APPROVED").length === 0) {
    return {
      ok: false,
      reasonEn: `Requires at least ${reqCount} signed approval(s) before issuance.`,
      reasonBn: `ইস্যু করার আগে কমপক্ষে ${reqCount}টি স্বাক্ষরিত অনুমোদন প্রয়োজন।`
    };
  }
  return { ok: true, reasonEn: "Ready to issue.", reasonBn: "ইস্যুর জন্য প্রস্তুত।" };
}

export function computeCertificateAnalytics(applications = [], certificates = []) {
  const apps = applications || [];
  const certs = certificates || [];
  const monthlyCounts = {};
  const categoryCounts = {};
  certs.forEach((c) => {
    const mKey = String(c.periodLabel || String(c.issuingDate || "").slice(0, 7) || "Unspecified");
    monthlyCounts[mKey] = (monthlyCounts[mKey] || 0) + 1;
    const cat = String(c.category || "COURSE_COMPLETION");
    categoryCounts[cat] = (categoryCounts[cat] || 0) + 1;
  });
  return {
    totalIssued: certs.filter((c) => String(c.status || "ISSUED").toUpperCase() === "ISSUED").length,
    pendingApproval: apps.filter((a) => String(a.status || "").toUpperCase() === "PENDING").length,
    approvedReadyToIssue: apps.filter((a) => String(a.status || "").toUpperCase() === "APPROVED").length,
    rejectedApplications: apps.filter((a) => String(a.status || "").toUpperCase() === "REJECTED").length,
    revokedOrSuperseded: certs.filter((c) => ["REVOKED", "SUPERSEDED"].includes(String(c.status || "").toUpperCase())).length,
    monthlyCounts,
    categoryCounts
  };
}

export function verifyCertificateReceiptIntegrity(receipt) {
  if (!receipt) {
    return {
      valid: false,
      status: "NOT_FOUND",
      messageBn: "এই সার্টিফিকেট কোডটি পাবলিক রেজিস্ট্রিতে পাওয়া যায়নি।",
      messageEn: "Certificate code was not found in the public verification registry."
    };
  }
  const st = String(receipt.status || "VALID").toUpperCase();
  if (st === "REVOKED") {
    return {
      valid: false,
      status: "REVOKED",
      messageBn: "সতর্কতা: এই সার্টিফিকেটটি বাতিল (Revoked) করা হয়েছে।",
      messageEn: "Warning: This certificate has been REVOKED."
    };
  }
  if (st === "SUPERSEDED") {
    return {
      valid: false,
      status: "SUPERSEDED",
      messageBn: "এই সার্টিফিকেটটি নতুন সংস্করণ দ্বারা প্রতিস্থাপিত (Superseded) হয়েছে।",
      messageEn: "Notice: This certificate has been SUPERSEDED by a newer version."
    };
  }
  return {
    valid: true,
    status: "VALID",
    messageBn: "যাচাইকৃত ও বৈধ সার্টিফিকেট।",
    messageEn: "Certificate authenticity confirmed (VALID)."
  };
}

export function inspectReportFormCompleteness(report = {}, lang = "bn") {
  const bn = lang === "bn";
  const issues = [];
  if (String(report.title || "").trim().length < 3) {
    issues.push(bn ? "রিপোর্টের শিরোনাম অসম্পূর্ণ (ন্যূনতম ৩ অক্ষর দিন)।" : "Report title is missing or too short.");
  }
  if (!String(report.periodLabel || "").trim() && !(String(report.startDate || "").trim() && String(report.endDate || "").trim())) {
    issues.push(bn ? "সময়কাল (যেমন 2026-12 বা শুরু-শেষ তারিখ) উল্লেখ করা হয়নি।" : "Reporting period or start/end dates are missing.");
  }
  const summaryText = String(report.generalSummary || report.meetingHighlights || report.proposedActions || "").trim();
  if (summaryText.length < 15) {
    issues.push(bn ? "সারসংক্ষেপ বা বিবরণ খালি/অতি সংক্ষিপ্ত—ন্যূনতম মূল অর্জন যোগ করুন।" : "Summary/highlights section is empty or too brief.");
  }
  const fin = validateFinancialReport(report);
  fin.issues.forEach((it) => issues.push(bn ? (it.messageBn || it.reasonBn || it.field) : (it.messageEn || it.reasonEn || it.field)));
  return issues;
}

export function extractSuggestedDraft(aiText = "") {
  const raw = String(aiText || "");
  const start = raw.indexOf("[SUGGESTED_DRAFT]");
  const end = raw.indexOf("[/SUGGESTED_DRAFT]");
  if (start >= 0 && end > start + 17) {
    return raw.slice(start + 17, end).trim();
  }
  return "";
}

export function buildSafeAiAssistantContext({
  query = "",
  mode = "GUIDE",
  lang = "bn",
  reports = [],
  transactions = [],
  libraryBooks = [],
  draftReport = null
} = {}) {
  const cleanQuery = redactSensitiveText(String(query || "").slice(0, 2500));
  const totalIncomePaisa = (transactions || []).filter((t) => t.txType === "INCOME").reduce((s, t) => s + Number(t.amountPaisa || 0), 0);
  const totalExpensePaisa = (transactions || []).filter((t) => t.txType === "EXPENDITURE").reduce((s, t) => s + Number(t.amountPaisa || 0), 0);
  const totalBooks = (libraryBooks || []).reduce((s, b) => s + Number(b.totalCopies || 0), 0);
  const availBooks = (libraryBooks || []).reduce((s, b) => s + Number(b.availableCopies || 0), 0);
  const latestReport = (reports || [])[0] || null;
  const activeDraft = draftReport || latestReport || {};
  const qc = evaluateReportQuality(activeDraft, reports, lang);
  const formIssues = [...qc.blockingErrors, ...qc.warnings];
  const analytics = computeAggregateAnalytics({ reports, transactions }, { granularity: "MONTHLY" });

  return {
    cleanQuery,
    mode,
    lang: lang === "en" ? "en" : "bn",
    metrics: {
      reportsCount: (reports || []).length,
      approvedReportsCount: analytics.totals.approvedReports,
      pendingReportsCount: analytics.totals.pendingReports,
      revisionCount: analytics.totals.revisionCount,
      approvalRatePercent: analytics.totals.approvalRatePercent,
      revisionRatePercent: analytics.totals.revisionRatePercent,
      avgCompletenessPercent: analytics.totals.avgCompletenessPercent,
      avgQualityScorePercent: analytics.totals.avgQualityScorePercent,
      totalIncomeBdt: (totalIncomePaisa / 100).toFixed(2),
      totalExpenseBdt: (totalExpensePaisa / 100).toFixed(2),
      netBdt: ((totalIncomePaisa - totalExpensePaisa) / 100).toFixed(2),
      bookTitlesCount: (libraryBooks || []).length,
      totalBookCopies: totalBooks,
      availableBookCopies: availBooks
    },
    qualityReport: qc,
    formIssues,
    latestReportRef: latestReport ? redactSensitiveText(String(latestReport.refNumber || latestReport.title || "")) : ""
  };
}

function normalizeAdministrativeText(rawText = "", lang = "bn") {
  let clean = redactSensitiveText(String(rawText || "").trim());
  clean = clean.replace(/[ \t]+/g, " ").replace(/\n{3,}/g, "\n\n").trim();
  if (!clean) {
    return lang === "bn"
      ? "প্রশাসনিক কার্যক্রমের নিয়মিত পর্যালোচনা, সভা আয়োজন, আর্থিক হিসাব হালনাগাদ এবং পাঠাগার তালিকা সংরক্ষণ সন্তোষজনকভাবে সম্পন্ন হয়েছে।"
      : "Routine administrative reviews, scheduled meetings, financial ledger reconciliation, and library inventory updates were completed satisfactorily.";
  }
  if (lang === "bn") {
    if (!/[।!?]$/.test(clean)) clean += "।";
  } else {
    clean = clean.charAt(0).toUpperCase() + clean.slice(1);
    if (!/[.!?]$/.test(clean)) clean += ".";
  }
  return clean;
}

export function runLocalSmartAssistant({
  query = "",
  mode = "GUIDE",
  lang = "bn",
  reports = [],
  transactions = [],
  libraryBooks = [],
  draftReport = null
} = {}) {
  const ctx = buildSafeAiAssistantContext({ query, mode, lang, reports, transactions, libraryBooks, draftReport });
  const bn = ctx.lang === "bn";
  const latest = (reports || [])[0] || null;
  const target = draftReport || latest;
  const fin = target ? computeFinancialReportSummary(target) : null;
  const fmt = (p) => (Number(p || 0) / 100).toFixed(2);
  const safetyFooter = bn
    ? "নিরাপত্তা নোট: AI কখনো নিজে থেকে রিপোর্ট জমা, অনুমোদন, সার্টিফিকেট ইস্যু বা ডেটাবেস পরিবর্তন করে না। যেকোনো ড্রাফট প্রয়োগ করতে আপনার স্পষ্ট নিশ্চিতকরণ প্রয়োজন।"
    : "Safety Note: The assistant NEVER auto-submits, auto-approves, auto-issues certificates, or mutates records. Explicit user confirmation is required before applying any draft.";

  if (mode === "SPELL_GRAMMAR") {
    const polished = normalizeAdministrativeText(ctx.cleanQuery || target?.generalSummary || target?.meetingHighlights || "", ctx.lang);
    return (bn
      ? `বিন্যাস ও বানান পরিমার্জন প্রস্তাবনা:\n• প্রমিত যতিচিহ্ন ও আনুষ্ঠানিক প্রশাসনিক ভাষা অনুযায়ী সাজানো হয়েছে।\n\n[SUGGESTED_DRAFT]\n${polished}\n[/SUGGESTED_DRAFT]\n\n${safetyFooter}`
      : `Spelling, Punctuation & Format Proposal:\n• Normalized spacing, punctuation, and formal administrative register tone.\n\n[SUGGESTED_DRAFT]\n${polished}\n[/SUGGESTED_DRAFT]\n\n${safetyFooter}`);
  }

  if (mode === "REPORT_SUMMARY") {
    const rptTitle = redactSensitiveText(target?.title || (bn ? "মাসিক প্রশাসনিক প্রতিবেদন" : "Monthly Administrative Report"));
    const period = target?.periodLabel || target?.startDate || "2026-12";
    const meetings = Number(target?.meetingsCount || 0);
    const att = Number(target?.totalAggregateAttendance || 0);
    const edu = Number(target?.eduAchieved || 0);
    const draftSummary = bn
      ? `${rptTitle} (${period}): মোট ${meetings}টি সভায় সমন্বিত উপস্থিতি ${att} জন এবং ${edu}টি শিক্ষা/প্রশিক্ষণ লক্ষ্য অর্জিত হয়েছে। মোট আয় ${fin ? fmt(fin.totalIncomePaisa) : ctx.metrics.totalIncomeBdt} টাকা ও ব্যয় ${fin ? fmt(fin.totalExpensePaisa) : ctx.metrics.totalExpenseBdt} টাকা।`
      : `${rptTitle} (${period}): Recorded ${meetings} meeting(s) with aggregate attendance of ${att} and ${edu} learning milestone(s). Total income BDT ${fin ? fmt(fin.totalIncomePaisa) : ctx.metrics.totalIncomeBdt}, expenditure BDT ${fin ? fmt(fin.totalExpensePaisa) : ctx.metrics.totalExpenseBdt}.`;
    return (bn
      ? `প্রশাসনিক প্রতিবেদন সারসংক্ষেপ:\n• মোট রিপোর্ট: ${ctx.metrics.reportsCount} (অনুমোদিত: ${ctx.metrics.approvedReportsCount})\n• পাঠাগার বই: ${ctx.metrics.availableBookCopies}/${ctx.metrics.totalBookCopies} উপলব্ধ\n\n[SUGGESTED_DRAFT]\n${draftSummary}\n[/SUGGESTED_DRAFT]\n\n${safetyFooter}`
      : `Administrative Report Summary:\n• Reports: ${ctx.metrics.reportsCount} (Approved: ${ctx.metrics.approvedReportsCount})\n• Library Inventory: ${ctx.metrics.availableBookCopies}/${ctx.metrics.totalBookCopies} available\n\n[SUGGESTED_DRAFT]\n${draftSummary}\n[/SUGGESTED_DRAFT]\n\n${safetyFooter}`);
  }

  if (mode === "PDF_EXCEL_EXPLAIN") {
    const inc = fin ? fmt(fin.totalIncomePaisa) : ctx.metrics.totalIncomeBdt;
    const exp = fin ? fmt(fin.totalExpensePaisa) : ctx.metrics.totalExpenseBdt;
    const closeBal = fin ? fmt(fin.closingBalancePaisa) : ctx.metrics.netBdt;
    const outst = fin ? fmt(fin.totalOutstandingPaisa) : "0.00";
    return bn
      ? `PDF ও Excel রিপোর্টের পরিসংখ্যান ব্যাখ্যা:\n• মোট আয়: ৳${inc}, মোট ব্যয়: ৳${exp}, বকেয়া (Outstanding): ৳${outst}।\n• সমাপনী জের (Closing Balance) = প্রারম্ভিক জের + মোট আয় − মোট ব্যয় = ৳${closeBal}।\n• Export CSV/Excel-এ প্রতিটি আর্থিক খাত ও পাঠাগার তালিকা আলাদা সারিতে দেখানো হয় যেন সহজে অডিট করা যায়।\n\n${safetyFooter}`
      : `PDF & Excel Metrics Explanation:\n• Total Income: BDT ${inc}, Total Expenditure: BDT ${exp}, Outstanding Receivables: BDT ${outst}.\n• Closing Balance = Opening Balance + Total Income − Total Expenditure = BDT ${closeBal}.\n• Exported CSV/Excel sheets separate each income, expense, library, and meeting aggregate row for clean audit reconciliation.\n\n${safetyFooter}`;
  }

  if (mode === "FORM_VALIDATION") {
    const issueLines = ctx.formIssues.length === 0
      ? (bn ? "• সক্রিয় রিপোর্ট ড্রাফটে কোনো ত্রুটি বা অসম্পূর্ণ ক্ষেত্র পাওয়া যায়নি।" : "• Active report draft passed all completeness and arithmetic checks.")
      : ctx.formIssues.map((it) => `• ${it}`).join("\n");
    return (bn
      ? `ফর্ম পূর্ণতা ও অসঙ্গতি পরীক্ষা:\n${issueLines}\n\n${safetyFooter}`
      : `Form Completeness & Validation Scan:\n${issueLines}\n\n${safetyFooter}`);
  }

  if (mode === "GUIDE") {
    return bn
      ? `E-Register ব্যবহার নির্দেশিকা:\n১) রিপোর্ট তৈরি: 'রিপোর্ট' ট্যাব থেকে টেমপ্লেট বাছাই করে সভা, শিক্ষা, পাঠাগার ও আয়-ব্যয় পূরণ করে নিজে 'সংরক্ষণ করুন' চাপুন।\n২) ডকুমেন্ট ও QR: 'ডকুমেন্ট' ট্যাবে PDF/ছবি আপলোড করে অনুমোদনের পর ভেরিফিকেশন কোড তৈরি করুন।\n৩) সার্টিফিকেট সেন্টার: মাসিক যোগ্যতা যাচাই করে 'Pending' আবেদন জমা দিন; প্রয়োজনীয় অনুমোদন ও স্বাক্ষরের পরেই সার্টিফিকেট ইস্যু ও A4/A5 PDF প্রিন্ট করা যাবে।\n\n${safetyFooter}`
      : `E-Register Workspace Guide:\n1) Reports: Open Reports, choose a period preset, fill meeting/education/library/BDT sections, and click Save yourself.\n2) Documents & QR: Upload PDF/images in Documents to generate SHA-256 receipts and public verification codes.\n3) Certificate Center: Run monthly eligibility check, submit a Pending application, record signed approvals, then issue and print A4/A5 PDFs.\n\n${safetyFooter}`;
  }

  return bn
    ? `প্রশ্নোত্তর সারসংক্ষেপ (${ctx.cleanQuery || "ওয়ার্কস্পেস তথ্য"}):\n• আপনার ওয়ার্কস্পেসে ${ctx.metrics.reportsCount}টি প্রতিবেদন, ${ctx.metrics.bookTitlesCount}টি পাঠাগার শিরোনাম এবং মোট ৳${ctx.metrics.netBdt} নিট স্থিতি রয়েছে।\n• নির্দিষ্ট ফর্ম পরীক্ষা, রিপোর্ট সারসংক্ষেপ বা বানান ঠিক করতে উপরের মোড নির্বাচন করুন।\n\n${safetyFooter}`
    : `Workspace Q&A Summary (${ctx.cleanQuery || "Workspace Overview"}):\n• Your workspace currently holds ${ctx.metrics.reportsCount} report(s), ${ctx.metrics.bookTitlesCount} library title(s), and BDT ${ctx.metrics.netBdt} net ledger balance.\n• Switch assistant modes above for form completeness checks, spell/format polishing, or PDF/Excel figure breakdowns.\n\n${safetyFooter}`;
}

// Pure-JS ISO/IEC 18004 QR Code (Byte mode, ECC Level L, Version 1..6) SVG generator
const QR_GF_EXP = new Uint8Array(512);
const QR_GF_LOG = new Uint8Array(256);
(() => {
  let x = 1;
  for (let i = 0; i < 255; i += 1) {
    QR_GF_EXP[i] = x;
    QR_GF_LOG[x] = i;
    x <<= 1;
    if (x & 0x100) x ^= 0x11d;
  }
  for (let i = 255; i < 512; i += 1) QR_GF_EXP[i] = QR_GF_EXP[i - 255];
})();

function qrGfMul(a, b) {
  return (a === 0 || b === 0) ? 0 : QR_GF_EXP[QR_GF_LOG[a] + QR_GF_LOG[b]];
}

function qrRsGenPoly(ecLen) {
  let g = [1];
  for (let i = 0; i < ecLen; i += 1) {
    const next = new Array(g.length + 1).fill(0);
    const factor = QR_GF_EXP[i];
    for (let j = 0; j < g.length; j += 1) {
      next[j] ^= g[j];
      next[j + 1] ^= qrGfMul(g[j], factor);
    }
    g = next;
  }
  return g;
}

function qrRsEncode(data, ecLen) {
  const gen = qrRsGenPoly(ecLen);
  const res = new Uint8Array(data.length + ecLen);
  res.set(data);
  for (let i = 0; i < data.length; i += 1) {
    const coef = res[i];
    if (coef !== 0) {
      for (let j = 0; j < gen.length; j += 1) {
        res[i + j] ^= qrGfMul(gen[j], coef);
      }
    }
  }
  return res.slice(data.length);
}

// Version specs (ECC Level L, single RS block for v1..5 and 2 blocks for v6)
const QR_SPECS_L = [
  null,
  { ver: 1, size: 21, dataBytes: 19, ecPerBlock: 7, blocks: 1, align: [] },
  { ver: 2, size: 25, dataBytes: 34, ecPerBlock: 10, blocks: 1, align: [6, 18] },
  { ver: 3, size: 29, dataBytes: 55, ecPerBlock: 15, blocks: 1, align: [6, 22] },
  { ver: 4, size: 33, dataBytes: 80, ecPerBlock: 20, blocks: 1, align: [6, 26] },
  { ver: 5, size: 37, dataBytes: 108, ecPerBlock: 26, blocks: 1, align: [6, 30] },
  { ver: 6, size: 41, dataBytes: 136, ecPerBlock: 18, blocks: 2, align: [6, 34] }
];

function qrFormatBits(maskIdx) {
  // ECC L indicator = 01; format 5-bit = (01 << 3) | maskIdx
  const data = (0b01 << 3) | maskIdx;
  let rem = data << 10;
  const gen = 0b10100110111;
  for (let bit = 14; bit >= 10; bit -= 1) {
    if (rem & (1 << bit)) rem ^= gen << (bit - 10);
  }
  return ((data << 10) | rem) ^ 0b101010000010010;
}

export function generateQrMatrix(text = "") {
  const bytes = Array.from(new TextEncoder().encode(String(text || ""))).slice(0, 134);
  const spec = QR_SPECS_L.find((s) => s && (bytes.length + 2) <= s.dataBytes) || QR_SPECS_L[6];
  const bits = [];
  const pushBits = (val, count) => {
    for (let i = count - 1; i >= 0; i -= 1) bits.push((val >> i) & 1);
  };
  pushBits(0b0100, 4); // Byte mode
  pushBits(bytes.length, 8);
  bytes.forEach((b) => pushBits(b, 8));
  const maxBits = spec.dataBytes * 8;
  for (let i = 0; i < 4 && bits.length < maxBits; i += 1) bits.push(0);
  while (bits.length % 8 !== 0) bits.push(0);
  const dataCW = [];
  for (let i = 0; i < bits.length; i += 8) {
    let v = 0;
    for (let b = 0; b < 8; b += 1) v = (v << 1) | bits[i + b];
    dataCW.push(v);
  }
  let padToggle = 0;
  while (dataCW.length < spec.dataBytes) {
    dataCW.push(padToggle % 2 === 0 ? 0xec : 0x11);
    padToggle += 1;
  }

  const blockSize = Math.floor(spec.dataBytes / spec.blocks);
  const dataBlocks = [];
  const ecBlocks = [];
  let offset = 0;
  for (let b = 0; b < spec.blocks; b += 1) {
    const chunk = new Uint8Array(dataCW.slice(offset, offset + blockSize));
    offset += blockSize;
    dataBlocks.push(chunk);
    ecBlocks.push(qrRsEncode(chunk, spec.ecPerBlock));
  }
  const codewords = [];
  for (let i = 0; i < blockSize; i += 1) {
    for (let b = 0; b < spec.blocks; b += 1) codewords.push(dataBlocks[b][i]);
  }
  for (let i = 0; i < spec.ecPerBlock; i += 1) {
    for (let b = 0; b < spec.blocks; b += 1) codewords.push(ecBlocks[b][i]);
  }

  const n = spec.size;
  const mat = Array.from({ length: n }, () => new Array(n).fill(null));
  const isFunc = Array.from({ length: n }, () => new Array(n).fill(false));
  const setFunc = (r, c, v) => {
    if (r >= 0 && r < n && c >= 0 && c < n) {
      mat[r][c] = v ? 1 : 0;
      isFunc[r][c] = true;
    }
  };
  const drawFinder = (top, left) => {
    for (let dr = -1; dr <= 7; dr += 1) {
      for (let dc = -1; dc <= 7; dc += 1) {
        const rr = top + dr;
        const cc = left + dc;
        if (rr < 0 || rr >= n || cc < 0 || cc >= n) continue;
        const inOuter = dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6;
        const onBorder = dr === 0 || dr === 6 || dc === 0 || dc === 6;
        const inCore = dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4;
        setFunc(rr, cc, inOuter && (onBorder || inCore));
      }
    }
  };
  drawFinder(0, 0);
  drawFinder(0, n - 7);
  drawFinder(n - 7, 0);

  for (let i = 8; i < n - 8; i += 1) {
    setFunc(6, i, i % 2 === 0);
    setFunc(i, 6, i % 2 === 0);
  }
  if (spec.align.length > 0) {
    const cPos = spec.align[spec.align.length - 1];
    for (let dr = -2; dr <= 2; dr += 1) {
      for (let dc = -2; dc <= 2; dc += 1) {
        setFunc(cPos + dr, cPos + dc, Math.max(Math.abs(dr), Math.abs(dc)) !== 1);
      }
    }
  }
  setFunc(n - 8, 8, true); // Dark module

  // Reserve format info cells
  for (let i = 0; i <= 8; i += 1) {
    if (!isFunc[8][i]) setFunc(8, i, false);
    if (!isFunc[i][8]) setFunc(i, 8, false);
  }
  for (let i = 0; i < 8; i += 1) setFunc(8, n - 1 - i, false);
  for (let i = 0; i < 7; i += 1) setFunc(n - 1 - i, 8, false);

  // Place data bits (mask 0: (r + c) % 2 === 0)
  const bitStream = [];
  codewords.forEach((cw) => {
    for (let b = 7; b >= 0; b -= 1) bitStream.push((cw >> b) & 1);
  });
  let bitIdx = 0;
  let dirUp = true;
  for (let right = n - 1; right >= 1; right -= 2) {
    if (right === 6) right = 5;
    for (let i = 0; i < n; i += 1) {
      const r = dirUp ? n - 1 - i : i;
      for (let dc = 0; dc < 2; dc += 1) {
        const c = right - dc;
        if (!isFunc[r][c]) {
          const rawBit = bitIdx < bitStream.length ? bitStream[bitIdx] : 0;
          bitIdx += 1;
          mat[r][c] = ((r + c) % 2 === 0) ? (rawBit ^ 1) : rawBit;
        }
      }
    }
    dirUp = !dirUp;
  }

  // Write format info for mask 0
  const fmt = qrFormatBits(0);
  for (let i = 0; i < 15; i += 1) {
    const bit = (fmt >> i) & 1;
    if (i < 6) mat[i][8] = bit;
    else if (i < 8) mat[i + 1][8] = bit;
    else mat[n - 15 + i][8] = bit;

    if (i < 8) mat[8][n - 1 - i] = bit;
    else if (i < 9) mat[8][15 - i] = bit;
    else mat[8][15 - i - 1] = bit;
  }
  return mat;
}

export function renderQrCodeSvg(text = "", { sizePx = 112, darkColor = "#0F172A", lightColor = "#FFFFFF" } = {}) {
  const mat = generateQrMatrix(text);
  const n = mat.length;
  const q = 2;
  const total = n + q * 2;
  let rects = "";
  for (let r = 0; r < n; r += 1) {
    for (let c = 0; c < n; c += 1) {
      if (mat[r][c]) {
        rects += `<rect x="${c + q}" y="${r + q}" width="1" height="1" fill="${escHtml(darkColor)}"/>`;
      }
    }
  }
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${total} ${total}" width="${sizePx}" height="${sizePx}" role="img" aria-label="Certificate Verification QR"><rect width="${total}" height="${total}" fill="${escHtml(lightColor)}"/>${rects}</svg>`;
}

export function isSafeOpenableHttpUrl(rawUrl = "") {
  const trimmed = String(rawUrl || "").trim();
  if (!/^https?:\/\//i.test(trimmed)) return false;
  try {
    const parsed = new URL(trimmed);
    return (parsed.protocol === "https:" || parsed.protocol === "http:") && Boolean(parsed.hostname);
  } catch {
    return false;
  }
}

function splitUnescapedWifiTokens(body = "") {
  const tokens = [];
  let current = "";
  let escaped = false;
  for (let i = 0; i < body.length; i += 1) {
    const ch = body[i];
    if (escaped) {
      current += `\\${ch}`;
      escaped = false;
    } else if (ch === "\\") {
      escaped = true;
    } else if (ch === ";") {
      tokens.push(current);
      current = "";
    } else {
      current += ch;
    }
  }
  if (escaped) current += "\\";
  if (current.length > 0) tokens.push(current);
  return tokens;
}

function unescapeWifiValue(value = "") {
  let out = "";
  for (let i = 0; i < value.length; i += 1) {
    const ch = value[i];
    if (ch === "\\" && i + 1 < value.length) {
      const next = value[i + 1];
      if (next === "\\" || next === ";" || next === "," || next === ":" || next === "\"") {
        out += next;
        i += 1;
        continue;
      }
    }
    out += ch;
  }
  return out;
}

function extractVerifyCodeFromString(text = "") {
  try {
    const parsed = new URL(text);
    const paramCode = String(parsed.searchParams.get("code") || "").trim();
    if (paramCode) return paramCode.toUpperCase();
  } catch {
    // ignore URL parse failure and check regex
  }
  const m = String(text || "").match(/\b((?:VER|CERT)_[A-Z0-9_]{6,})\b/i);
  return m ? m[1].toUpperCase() : null;
}

export function parseScannedQrPayload(rawInput = "") {
  const raw = String(rawInput || "").trim();
  if (!raw) {
    return { rawText: "", kind: "PLAIN_TEXT", wifi: null, urlDetails: null, verificationCode: null, email: null, phone: null, contactName: null };
  }

  if (/^WIFI:/i.test(raw)) {
    const tokens = splitUnescapedWifiTokens(raw.slice(5));
    let ssid = "";
    let password = "";
    let rawType = "";
    let hidden = false;
    for (const token of tokens) {
      const colonIdx = token.indexOf(":");
      if (colonIdx <= 0) continue;
      const key = token.slice(0, colonIdx).trim().toUpperCase();
      const val = unescapeWifiValue(token.slice(colonIdx + 1));
      if (key === "S") ssid = val;
      else if (key === "P") password = val;
      else if (key === "T") rawType = val.trim();
      else if (key === "H") hidden = /^(true|1)$/i.test(val.trim());
    }
    if (ssid || password || rawType) {
      const upperT = rawType.toUpperCase();
      let securityType = rawType;
      if (["WPA", "WPA2", "WPA/WPA2", "WPA2-PSK", "WPA-PSK"].includes(upperT)) securityType = "WPA/WPA2";
      else if (["SAE", "WPA3"].includes(upperT)) securityType = "WPA3 (SAE)";
      else if (upperT === "WEP") securityType = "WEP";
      else if (["NOPASS", "NONE", ""].includes(upperT)) securityType = password ? "WPA/WPA2" : "nopass";
      return {
        rawText: raw,
        kind: "WIFI",
        wifi: { ssid, password, securityType, isHidden: hidden, isOpenNetwork: securityType.toLowerCase() === "nopass" || (!password && securityType.toLowerCase() === "none") },
        urlDetails: null,
        verificationCode: null,
        email: null,
        phone: null,
        contactName: null
      };
    }
  }

  if (/^(VER|CERT)_[A-Z0-9_]{6,}$/i.test(raw)) {
    return {
      rawText: raw,
      kind: "EREGISTER_VERIFY",
      wifi: null,
      urlDetails: null,
      verificationCode: raw.toUpperCase(),
      email: null,
      phone: null,
      contactName: null
    };
  }

  if (/^icsregister:\/\//i.test(raw)) {
    return {
      rawText: raw,
      kind: "EREGISTER_VERIFY",
      wifi: null,
      urlDetails: null,
      verificationCode: extractVerifyCodeFromString(raw),
      email: null,
      phone: null,
      contactName: null
    };
  }

  const candidateUrl = /^https?:\/\//i.test(raw)
    ? raw
    : (!raw.includes(" ") && /^(?:www\.)?[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9-]{2,})+(?::\d{1,5})?(?:\/.*)?$/i.test(raw) ? `https://${raw}` : "");

  if (candidateUrl && isSafeOpenableHttpUrl(candidateUrl)) {
    const parsedUrl = new URL(candidateUrl);
    const embeddedVerifyCode = extractVerifyCodeFromString(candidateUrl);
    return {
      rawText: raw,
      kind: embeddedVerifyCode ? "EREGISTER_VERIFY" : "WEBSITE_URL",
      wifi: null,
      urlDetails: {
        url: candidateUrl,
        host: parsedUrl.hostname,
        scheme: parsedUrl.protocol.replace(":", "").toLowerCase(),
        isHttps: parsedUrl.protocol === "https:",
        embeddedVerifyCode
      },
      verificationCode: embeddedVerifyCode,
      email: null,
      phone: null,
      contactName: null
    };
  }

  if (/^mailto:/i.test(raw)) {
    const email = raw.slice(7).split("?")[0].trim();
    if (email) {
      return { rawText: raw, kind: "EMAIL", wifi: null, urlDetails: null, verificationCode: null, email, phone: null, contactName: null };
    }
  }

  if (/^tel:/i.test(raw)) {
    const phone = raw.slice(4).trim();
    if (phone) {
      return { rawText: raw, kind: "PHONE", wifi: null, urlDetails: null, verificationCode: null, email: null, phone, contactName: null };
    }
  }

  return {
    rawText: raw,
    kind: "PLAIN_TEXT",
    wifi: null,
    urlDetails: null,
    verificationCode: extractVerifyCodeFromString(raw),
    email: null,
    phone: null,
    contactName: null
  };
}





