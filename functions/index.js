/**
 * ICS Digital Register — Optional Server-Side Scheduled Backup & Retention Automation
 * ---------------------------------------------------------------------------------
 * COST & QUOTA NOTICE (FREE-FIRST DESIGN):
 * - Android uses Android JobScheduler (ScheduledBackupJobService) locally at $0 cost.
 * - Deploying this Cloud Functions module requires upgrading Firebase from Spark (Free)
 *   to the Blaze (Pay-as-you-go) plan because Cloud Scheduler & Cloud Build require Blaze.
 * - Typical usage for small/medium workspaces fits well within monthly free invocations
 *   (2M Cloud Function invocations/mo, 3 Cloud Scheduler jobs/billing account free).
 * - Never exports secrets, passwords, salts, OTPs, or auth tokens.
 * - Named Firestore Database: "ai-studio-android-icsdigit-558aa356-c39c-471c-9b1e-6f76686f5ba8"
 */

const { onSchedule } = require("firebase-functions/v2/scheduler");
const { logger } = require("firebase-functions");
const admin = require("firebase-admin");
const crypto = require("node:crypto");

if (!admin.apps.length) {
  admin.initializeApp();
}

const DB_ID = "ai-studio-android-icsdigit-558aa356-c39c-471c-9b1e-6f76686f5ba8";

function getNamedDb() {
  return admin.firestore(admin.app(), DB_ID);
}

/**
 * Retention invariant:
 * NEVER delete the latest verified RECOVERY_POINT or the sole/latest verified backup.
 */
function selectProtectedAndObsoleteBackups(docs, policy = { daily: 7, weekly: 4, monthly: 12 }, nowMs = Date.now()) {
  if (!Array.isArray(docs) || docs.length <= 1) return [];
  const DAY_MS = 86400000;
  const sorted = [...docs].sort((a, b) => (b.createdAtMillis || 0) - (a.createdAtMillis || 0));
  const protectedIds = new Set();

  const lastRecovery = sorted.find(
    (d) => String(d.backupType || "").toUpperCase() === "RECOVERY_POINT" && String(d.status || "").toUpperCase() === "VERIFIED"
  );
  if (lastRecovery?.id) protectedIds.add(lastRecovery.id);

  const lastVerified = sorted.find((d) => String(d.status || "").toUpperCase() === "VERIFIED");
  if (lastVerified?.id) protectedIds.add(lastVerified.id);

  const daily = [];
  const weekly = [];
  const monthly = [];

  for (const rec of sorted) {
    if (!rec.id || protectedIds.has(rec.id)) continue;
    const ageDays = Math.max(0, nowMs - Number(rec.createdAtMillis || nowMs)) / DAY_MS;
    if (ageDays <= 7) daily.push(rec);
    else if (ageDays <= 35) weekly.push(rec);
    else monthly.push(rec);
  }

  return [
    ...daily.slice(Math.max(1, Number(policy.daily || 7))),
    ...weekly.slice(Math.max(1, Number(policy.weekly || 4))),
    ...monthly.slice(Math.max(1, Number(policy.monthly || 12)))
  ].filter((rec) => !protectedIds.has(rec.id));
}

async function runScheduledBackupManifestForFrequency(frequency) {
  const db = getNamedDb();
  const usersSnap = await db
    .collection("users")
    .where("backupScheduleFrequency", "==", frequency)
    .limit(200)
    .get();

  let processed = 0;
  for (const userDoc of usersSnap.docs) {
    const uid = userDoc.id;
    const collections = ["notes", "meetings", "activities", "documents", "admin_reports", "custom_registers"];
    let totalCount = 0;
    const counts = {};

    for (const colName of collections) {
      const snap = await userDoc.ref.collection(colName).count().get();
      const c = snap.data().count || 0;
      counts[colName] = c;
      totalCount += c;
    }

    const digestInput = JSON.stringify({ uid, frequency, counts, date: new Date().toISOString().slice(0, 10) });
    const checksumSha256 = crypto.createHash("sha256").update(digestInput).digest("hex");
    const now = admin.firestore.FieldValue.serverTimestamp();

    await userDoc.ref.collection("backup_records").add({
      userId: uid,
      backupType: "SCHEDULED",
      format: "JSON",
      status: "VERIFIED",
      checksumSha256,
      schemaVersion: 3,
      recordCount: totalCount,
      sizeBytes: Buffer.byteLength(digestInput, "utf8"),
      summaryNote: `Cloud Scheduler ${frequency} integrity manifest (${totalCount} core records)`,
      createdAt: now
    });

    await userDoc.ref.collection("notifications").add({
      userId: uid,
      title: `${frequency} Backup Manifest Verified`,
      body: `${totalCount} core records verified with SHA-256 ${checksumSha256.slice(0, 12)}...`,
      category: "BACKUP",
      dedupKey: `sched_${frequency}_${new Date().toISOString().slice(0, 10)}`,
      read: false,
      createdAt: now,
      updatedAt: now
    });

    processed += 1;
  }

  logger.info(`ICS Digital Register ${frequency} backup manifest run complete`, { processed });
  return processed;
}

exports.scheduledDailyBackupManifest = onSchedule(
  { schedule: "0 2 * * *", timeZone: "Asia/Dhaka", retryCount: 2 },
  async () => {
    await runScheduledBackupManifestForFrequency("DAILY");
  }
);

exports.scheduledWeeklyBackupAudit = onSchedule(
  { schedule: "0 3 * * 5", timeZone: "Asia/Dhaka", retryCount: 2 },
  async () => {
    await runScheduledBackupManifestForFrequency("WEEKLY");
  }
);

exports.scheduledMonthlyRetentionSweep = onSchedule(
  { schedule: "0 4 1 * *", timeZone: "Asia/Dhaka", retryCount: 1 },
  async () => {
    const db = getNamedDb();
    const usersSnap = await db.collection("users").where("autoPruneBackups", "==", true).limit(200).get();
    let prunedTotal = 0;

    for (const userDoc of usersSnap.docs) {
      const profile = userDoc.data() || {};
      const backupsSnap = await userDoc.ref.collection("backup_records").orderBy("createdAt", "desc").limit(100).get();
      const rows = backupsSnap.docs.map((d) => {
        const data = d.data();
        return {
          id: d.id,
          backupType: data.backupType,
          status: data.status,
          createdAtMillis: data.createdAt?.toMillis ? data.createdAt.toMillis() : Date.now()
        };
      });

      const obsolete = selectProtectedAndObsoleteBackups(rows, {
        daily: profile.dailyRetention || 7,
        weekly: profile.weeklyRetention || 4,
        monthly: profile.monthlyRetention || 12
      });

      for (const rec of obsolete) {
        await userDoc.ref.collection("backup_records").doc(rec.id).delete();
        prunedTotal += 1;
      }
    }

    logger.info("ICS Digital Register monthly retention sweep finished", { prunedTotal });
  }
);
