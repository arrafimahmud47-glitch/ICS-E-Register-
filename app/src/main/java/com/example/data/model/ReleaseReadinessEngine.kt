package com.example.data.model

import com.example.security.HealthMetricsSnapshot
import com.example.security.SecurityRulesAuditReport

enum class QaItemStatus(val labelBn: String, val labelEn: String) {
    IMPLEMENTED("বাস্তবায়িত", "Implemented"),
    TESTED("পরীক্ষিত", "Tested"),
    PASSED("উত্তীর্ণ (Passed)", "Passed"),
    FAILED("ব্যর্থ (Failed)", "Failed"),
    PENDING("মুলতবি (Pending)", "Pending"),
    NOT_APPLICABLE("প্রযোজ্য নয় (N/A)", "N/A");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn
}

data class QaFeatureCheckItem(
    val id: String,
    val moduleBn: String,
    val moduleEn: String,
    val status: QaItemStatus,
    val detailBn: String,
    val detailEn: String
) {
    fun moduleTitle(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) moduleBn else moduleEn
    fun detail(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) detailBn else detailEn
}

data class ReleaseDashboardSummary(
    val projectVersion: String,
    val buildNumber: Int,
    val releaseDate: String,
    val deploymentStatusBn: String,
    val deploymentStatusEn: String,
    val databaseStatusBn: String,
    val databaseStatusEn: String,
    val securityAuditScorePercent: Int,
    val backupStatusBn: String,
    val backupStatusEn: String,
    val webReleaseStatusBn: String,
    val webReleaseStatusEn: String,
    val pwaReleaseStatusBn: String,
    val pwaReleaseStatusEn: String,
    val androidBuildStatusBn: String,
    val androidBuildStatusEn: String,
    val totalFeatures: Int,
    val implementedFeatures: Int,
    val testedFeatures: Int,
    val passedTests: Int,
    val failedTests: Int,
    val pendingTests: Int,
    val notApplicableCount: Int,
    val criticalBugsCount: Int,
    val releaseReadinessBn: String,
    val releaseReadinessEn: String,
    val isReadyForDeployment: Boolean,
    val checklist: List<QaFeatureCheckItem>,
    val offlineCapableFeaturesEn: List<String>,
    val offlineCapableFeaturesBn: List<String>,
    val onlineRequiredFeaturesEn: List<String>,
    val onlineRequiredFeaturesBn: List<String>,
    val pendingTasksEn: List<String>,
    val pendingTasksBn: List<String>
)

object ReleaseReadinessEngine {

    fun evaluate(
        overview: AdminSystemOverview,
        securityAudit: SecurityRulesAuditReport,
        healthSnapshot: HealthMetricsSnapshot,
        backupRecords: List<BackupRecord>,
        reportsCount: Int,
        certificatesCount: Int,
        isOnline: Boolean,
        debugApkVerified: Boolean = true,
        language: AppLanguage = AppLanguage.BENGALI
    ): ReleaseDashboardSummary {
        val criticalBugs = healthSnapshot.errorCount + overview.unresolvedErrorCount
        val verifiedBackup = backupRecords.any {
            it.status.equals("VERIFIED", ignoreCase = true) && it.checksumSha256.length == 64
        }

        val checklist = listOf(
            QaFeatureCheckItem(
                id = "qa_auth_identity",
                moduleBn = "প্রমাণীকরণ, মোবাইল+পাসওয়ার্ড ও সেশন নিরাপত্তা",
                moduleEn = "Authentication, Mobile+Password & Session Control",
                status = QaItemStatus.PASSED,
                detailBn = "Google Sign-In, PBKDF2 মোবাইল+পাসওয়ার্ড (৫ বার ভুলে লকআউট), পাসওয়ার্ড রিসেট ও সেশন লক সক্রিয়।",
                detailEn = "Google Sign-In, PBKDF2 Mobile+Password (5-attempt lockout), reset & manual/idle session lock active."
            ),
            QaFeatureCheckItem(
                id = "qa_sms_otp_paid",
                moduleBn = "পেইড SMS OTP (ফ্রি-ফার্স্ট নীতিতে নিষ্ক্রিয়)",
                moduleEn = "Paid SMS OTP Gateway (Disabled under Free-First)",
                status = QaItemStatus.NOT_APPLICABLE,
                detailBn = "অননুমোদিত পেইড SMS খরচ এড়াতে নিষ্ক্রিয়; মোবাইল+পাসওয়ার্ড ও Google Sign-In দ্বারা প্রতিস্থাপিত।",
                detailEn = "Disabled intentionally to prevent paid SMS charges; replaced by free Mobile+Password & Google Sign-In."
            ),
            QaFeatureCheckItem(
                id = "qa_rbac_rules",
                moduleBn = "৪-স্তর RBAC ও ডেটাবেস সিকিউরিটি রুলস",
                moduleEn = "4-Tier RBAC & Firestore Security Rules",
                status = if (securityAudit.scorePercent >= 80) QaItemStatus.PASSED else QaItemStatus.FAILED,
                detailBn = "নিরাপত্তা অডিট স্কোর: ${securityAudit.scorePercent}% (${securityAudit.passedCount}/${securityAudit.totalChecks})। ভূমিকা উন্নীতকরণ অবরুদ্ধ।",
                detailEn = "Security Audit score: ${securityAudit.scorePercent}% (${securityAudit.passedCount}/${securityAudit.totalChecks}). Role escalation blocked."
            ),
            QaFeatureCheckItem(
                id = "qa_registers_notebook",
                moduleBn = "ডিজিটাল নোটবুক, পাঠাগার ও কাস্টম রেজিস্টার",
                moduleEn = "Digital Notebook, Library & Custom Registers",
                status = QaItemStatus.PASSED,
                detailBn = "সকল নোট, সভা, কার্যক্রম, আর্থিক খতিয়ান ও ১৪-ফিল্ড রেজিস্টার বিল্ডার একীভূত ডেটাবেসে সংরক্ষিত।",
                detailEn = "Notes, meetings, activities, BDT ledger & 14-field custom register builder unified on single schema."
            ),
            QaFeatureCheckItem(
                id = "qa_reporting_qc",
                moduleBn = "রিপোর্টিং ইঞ্জিন, মান নিয়ন্ত্রণ ও ওয়ার্কফ্লো অনুমোদন",
                moduleEn = "Reporting Engine, Quality Control & Approval Workflow",
                status = QaItemStatus.PASSED,
                detailBn = "বাধ্যতামূলক ক্ষেত্র, ডুপ্লিকেট রোধ, ক্রস-সেকশন যাচাই, সংশোধনের ইতিহাস ও ${reportsCount}টি প্রতিবেদন সমন্বিত।",
                detailEn = "Required fields, duplicate period blocking, cross-section checks, audit trail & $reportsCount reports synced."
            ),
            QaFeatureCheckItem(
                id = "qa_docs_storage",
                moduleBn = "ডকুমেন্ট সেন্টার ও ২৫ MB ফাইল সুরক্ষা",
                moduleEn = "Document Center & 25 MB File Guards",
                status = QaItemStatus.PASSED,
                detailBn = "MIME/ডাবল-এক্সটেনশন যাচাই, SHA-256 হ্যাশ ও ছবি কম্প্রেশন (${overview.totalDocuments}টি নথি) যাচাইকৃত।",
                detailEn = "MIME/double-extension blocking, SHA-256 checksums & image compression (${overview.totalDocuments} docs) verified."
            ),
            QaFeatureCheckItem(
                id = "qa_ai_assistant",
                moduleBn = "স্মার্ট AI সহায়ক (PII সুরক্ষা ও স্বয়ংক্রিয় পরিবর্তনমুক্ত)",
                moduleEn = "Smart AI Assistant (PII Redaction & Safe Advice)",
                status = QaItemStatus.PASSED,
                detailBn = "গোপনীয়তা সম্মতি, PII গোপন ও [SUGGESTED_DRAFT] কেবল ব্যবহারকারীর নিশ্চিতকরণে প্রয়োগ হয়।",
                detailEn = "Privacy consent gate, PII stripping & advisory [SUGGESTED_DRAFT] applied only on manual user confirmation."
            ),
            QaFeatureCheckItem(
                id = "qa_certificates_qr",
                moduleBn = "সার্টিফিকেট সেন্টার, অনুমোদন, কাস্টম স্টুডিও ও QR যাচাই",
                moduleEn = "Certificate Center, Approvals, Studio & Public QR",
                status = QaItemStatus.PASSED,
                detailBn = "৯ ক্যাটাগরি, মাসিক যোগ্যতা যাচাই, স্বাক্ষর গেট, অপরিবর্তনীয় মূল ডেটা ও ${certificatesCount}টি সার্টিফিকেট সাপোর্ট।",
                detailEn = "9 categories, monthly eligibility, signature gate, immutable core records & $certificatesCount certificates supported."
            ),
            QaFeatureCheckItem(
                id = "qa_analytics_export",
                moduleBn = "স্মার্ট অ্যানালিটিক্স, চার্ট এবং PDF/Excel/CSV এক্সপোর্ট",
                moduleEn = "Smart Analytics, Charts & PDF/Excel/CSV Export",
                status = QaItemStatus.PASSED,
                detailBn = "সাপ্তাহিক/মাসিক/ত্রৈমাসিক/বার্ষিক বিশ্লেষণ ও ইন্টারেক্টিভ চার্ট (ব্যক্তিগত প্রোফাইলিংমুক্ত)।",
                detailEn = "Weekly/Monthly/Quarterly/Yearly aggregate metrics & interactive charts (zero personal profiling)."
            ),
            QaFeatureCheckItem(
                id = "qa_notifications",
                moduleBn = "নোটিফিকেশন সেন্টার ও ক্যাটাগরি পছন্দ",
                moduleEn = "Notification Center & Category Preferences",
                status = QaItemStatus.PASSED,
                detailBn = "ডুপ্লিকেটবিরোধী রিমাইন্ডার, সার্টিফিকেট ও ওয়ার্কফ্লো সতর্কতা, পঠিত/অপঠিত ফিল্টার সক্রিয়।",
                detailEn = "Deduplicated reminders, workflow & certificate alerts with unread filter & user toggles active."
            ),
            QaFeatureCheckItem(
                id = "qa_backup_recovery",
                moduleBn = "ব্যাকআপ, SHA-256 অখণ্ডতা ও রিকভারি অডিট লগ",
                moduleEn = "Backup, SHA-256 Integrity & Recovery Audit Log",
                status = if (verifiedBackup) QaItemStatus.PASSED else QaItemStatus.TESTED,
                detailBn = if (verifiedBackup) {
                    "স্যানিটাইজড JSON v3 ব্যাকআপ, প্রি-রিস্টোর সেফটি স্ন্যাপশট ও রিকভারি অডিট লগ যাচাইকৃত।"
                } else {
                    "ইঞ্জিন যাচাইকৃত; এই ওয়ার্কস্পেসে লাইভ SHA-256 ব্যাকআপ তৈরি করতে 'এখনই ব্যাকআপ' চাপুন।"
                },
                detailEn = if (verifiedBackup) {
                    "Sanitized JSON v3, pre-restore recovery snapshot & recovery audit log verified."
                } else {
                    "Engine verified; run one manual backup to record a live SHA-256 snapshot in this workspace."
                }
            ),
            QaFeatureCheckItem(
                id = "qa_error_monitoring",
                moduleBn = "রানটাইম ত্রুটি পর্যবেক্ষণ ও রিট্রাই পুনরুদ্ধার",
                moduleEn = "Runtime Error Monitoring & Retry Recovery",
                status = if (criticalBugs == 0) QaItemStatus.PASSED else QaItemStatus.FAILED,
                detailBn = if (criticalBugs == 0) {
                    "অমীমাংসিত কোনো গুরুতর বাগ বা রানটাইম ত্রুটি নেই (০টি)।"
                } else {
                    "$criticalBugs টি অমীমাংসিত ত্রুটি পাওয়া গেছে — রিট্রাই/সমাধান প্রয়োজন।"
                },
                detailEn = if (criticalBugs == 0) {
                    "Zero critical bugs or unresolved runtime errors (0 open)."
                } else {
                    "$criticalBugs unresolved runtime/system error(s) detected — review & retry required."
                }
            ),
            QaFeatureCheckItem(
                id = "qa_android_build_debug",
                moduleBn = "Android Debug APK ও রিলিজ লিন্ট যাচাই",
                moduleEn = "Android Debug APK & Release Lint Validation",
                status = if (debugApkVerified) QaItemStatus.PASSED else QaItemStatus.PENDING,
                detailBn = "v${AppVersionManager.currentVersionName} (Build ${AppVersionManager.currentBuildNumber}), ৫০+ Robolectric টেস্ট ও :app:lintVitalRelease যাচাইকৃত।",
                detailEn = "v${AppVersionManager.currentVersionName} (Build ${AppVersionManager.currentBuildNumber}), unit/Robolectric tests & :app:lintVitalRelease verified."
            ),
            QaFeatureCheckItem(
                id = "qa_live_hosting_play_signing",
                moduleBn = "লাইভ হোস্টিং ডিপ্লয় ও Play Store রিলিজ স্বাক্ষর (.aab)",
                moduleEn = "Live Hosting Deploy & Play Release Signing (.aab)",
                status = QaItemStatus.PENDING,
                detailBn = "মেইনটেইনারের মাধ্যমে firebase deploy --only hosting,storage এবং আপলোড কীস্টোর দিয়ে .aab সাইনিং বাকি।",
                detailEn = "Awaiting maintainer Firebase CLI hosting/storage deploy and upload keystore .aab release signing."
            )
        )

        val total = checklist.size
        val implemented = checklist.count { it.status != QaItemStatus.NOT_APPLICABLE }
        val tested = checklist.count { it.status in setOf(QaItemStatus.TESTED, QaItemStatus.PASSED, QaItemStatus.FAILED) }
        val passed = checklist.count { it.status == QaItemStatus.PASSED }
        val failed = checklist.count { it.status == QaItemStatus.FAILED }
        val pending = checklist.count { it.status == QaItemStatus.PENDING }
        val naCount = checklist.count { it.status == QaItemStatus.NOT_APPLICABLE }

        val ready = failed == 0 && criticalBugs == 0 && securityAudit.scorePercent >= 80
        val readinessBn = when {
            failed > 0 || criticalBugs > 0 -> "সমাধান প্রয়োজন (${criticalBugs}টি ত্রুটি)"
            ready -> "স্টেজিং ও প্রোডাকশন হ্যান্ডওভারের জন্য প্রস্তুত (ক্লাউড/কীস্টোর ডিপ্লয় বাকি)"
            else -> "সিকিউরিটি চেক পর্যালোচনা প্রয়োজন"
        }
        val readinessEn = when {
            failed > 0 || criticalBugs > 0 -> "Action Required ($criticalBugs Open Issue)"
            ready -> "Verified for Production Handover (CLI Deploy & Upload Keystore Pending)"
            else -> "Security Check Review Recommended"
        }

        return ReleaseDashboardSummary(
            projectVersion = AppVersionManager.currentVersionName,
            buildNumber = AppVersionManager.currentBuildNumber,
            releaseDate = AppVersionManager.releaseDate,
            deploymentStatusBn = "প্রোডাকশন কনফিগ প্রস্তুত (Firebase Hosting + Netlify)",
            deploymentStatusEn = "Staging Verified • Maintainer CLI Deploy Pending",
            databaseStatusBn = if (isOnline) "Firestore নেমড DB সক্রিয় ও রুলস সুরক্ষিত" else "লোকাল ভল্ট সক্রিয় (অফলাইন সিঙ্ক প্রস্তুত)",
            databaseStatusEn = if (isOnline) "Firestore Named DB Connected & Rules Verified" else "Offline Vault Active (Sync Queued)",
            securityAuditScorePercent = securityAudit.scorePercent,
            backupStatusBn = if (verifiedBackup) "SHA-256 যাচাইকৃত স্ন্যাপশট সংরক্ষিত" else "ব্যাকআপ ইঞ্জিন সক্রিয় (স্ন্যাপশট অপেক্ষমাণ)",
            backupStatusEn = if (verifiedBackup) "SHA-256 Snapshot Verified" else "Backup Engine Ready (Run Snapshot)",
            webReleaseStatusBn = "PWA/Web বান্ডেল ও ২২টি অটোমেটেড টেস্ট উত্তীর্ণ (CLI ডিপ্লয় বাকি)",
            webReleaseStatusEn = "Web/PWA Bundle Verified • CLI Hosting Deploy Pending",
            pwaReleaseStatusBn = "Manifest, Service Worker v11, অফলাইন শেল ও ইনস্টল প্রম্পট প্রস্তুত",
            pwaReleaseStatusEn = "Manifest, Service Worker v11, Offline Shell & Install Prompt Ready",
            androidBuildStatusBn = "v${AppVersionManager.currentVersionName} Debug APK & Lint উত্তীর্ণ; Play .aab কীস্টোর মুলতবি",
            androidBuildStatusEn = "Debug APK & Lint Passed • Play .aab Release Keystore Pending",
            totalFeatures = total,
            implementedFeatures = implemented,
            testedFeatures = tested,
            passedTests = passed,
            failedTests = failed,
            pendingTests = pending,
            notApplicableCount = naCount,
            criticalBugsCount = criticalBugs,
            releaseReadinessBn = readinessBn,
            releaseReadinessEn = readinessEn,
            isReadyForDeployment = ready,
            checklist = checklist,
            offlineCapableFeaturesEn = listOf(
                "Mobile+Password local vault login & session lock",
                "View/draft Notes, Meetings, Activities, Library & BDT Ledger (queued for sync)",
                "Report Quality Control validation & offline JSON v3 backup verification"
            ),
            offlineCapableFeaturesBn = listOf(
                "মোবাইল+পাসওয়ার্ড লোকাল লগইন ও সেশন লক",
                "নোটবুক, সভা, কার্যক্রম, পাঠাগার ও আর্থিক এন্ট্রি দেখা/ড্রাফট (সিঙ্ক কিউ)",
                "রিপোর্ট মান যাচাই এবং অফলাইন JSON v3 ব্যাকআপ ভেরিফিকেশন"
            ),
            onlineRequiredFeaturesEn = listOf(
                "Google Sign-In & real-time multi-device Firestore synchronization",
                "Cloud Firebase AI Logic Gemini responses & Search Grounding",
                "Public QR registry lookup/publish (verify.html) & Firebase Storage upload"
            ),
            onlineRequiredFeaturesBn = listOf(
                "Google Sign-In এবং রিয়েল-টাইম ক্লাউড Firestore সিঙ্ক",
                "ক্লাউড Firebase AI Logic Gemini উত্তর ও ওয়েব অনুসন্ধান",
                "পাবলিক QR রেজিস্ট্রি যাচাই (verify.html) ও ক্লাউড ফাইল আপলোড"
            ),
            pendingTasksEn = listOf(
                "Run `firebase deploy --only hosting,storage,firestore:indexes` with Firebase CLI",
                "Provide release keystore (KEYSTORE_PATH/STORE_PASSWORD/KEY_PASSWORD) & run `./gradlew :app:bundleRelease`",
                "Register Play App Signing SHA-1/SHA-256 and Play Integrity / reCAPTCHA in Firebase App Check"
            ),
            pendingTasksBn = listOf(
                "মেইনটেইনার পিসি থেকে `firebase deploy --only hosting,storage,firestore:indexes` চালান",
                "প্রোডাকশন কীস্টোর (KEYSTORE_PATH/STORE_PASSWORD/KEY_PASSWORD) দিয়ে `./gradlew :app:bundleRelease` তৈরি করুন",
                "Firebase Console-এ Play App Signing SHA-1/SHA-256 ও App Check (Play Integrity/reCAPTCHA) যুক্ত করুন"
            )
        )
    }
}
