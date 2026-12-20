package com.example.data.model

import com.example.BuildConfig

data class ChangelogEntry(
    val versionName: String,
    val buildNumber: Int,
    val releaseDate: String,
    val titleBn: String,
    val titleEn: String,
    val highlightsBn: List<String>,
    val highlightsEn: List<String>
)

data class AppVersionStatus(
    val currentVersion: String,
    val currentBuild: Int,
    val releaseDate: String,
    val minSupportedVersion: String,
    val minSupportedBuild: Int,
    val latestPublishedVersion: String,
    val latestPublishedBuild: Int,
    val updateAvailable: Boolean,
    val belowMinimumSupported: Boolean,
    val distributionChannel: String,
    val autoUpdateClaimed: Boolean = false
)

object AppVersionManager {
    val currentVersionName: String get() = BuildConfig.VERSION_NAME
    val currentBuildNumber: Int get() = BuildConfig.VERSION_CODE
    val releaseDate: String get() = BuildConfig.APP_RELEASE_DATE
    val minSupportedVersion: String get() = BuildConfig.MIN_SUPPORTED_VERSION
    val minSupportedBuild: Int get() = BuildConfig.MIN_SUPPORTED_BUILD

    val changelog: List<ChangelogEntry> = listOf(
        ChangelogEntry(
            versionName = "1.5.0",
            buildNumber = 5,
            releaseDate = "2026-12-17",
            titleBn = "স্মার্ট অ্যানালিটিক্স, মান নিয়ন্ত্রণ ও প্রোডাকশন রিলিজ প্রস্তুতি",
            titleEn = "Smart Analytics, Quality Control, QA & Production Release Preparation",
            highlightsBn = listOf(
                "সাপ্তাহিক/মাসিক/ত্রৈমাসিক/বার্ষিক স্মার্ট অ্যানালিটিক্স চার্ট, পূর্ণতা ও মান স্কোর, এবং PDF/Excel/CSV এক্সপোর্ট",
                "রিপোর্ট মান নিয়ন্ত্রণ ইঞ্জিন (বাধ্যতামূলক ক্ষেত্র, ডুপ্লিকেট রোধ, আর্থিক/ক্রস-সেকশন যাচাই ও AI ভাষা পরিমার্জন)",
                "নোটিফিকেশন সেন্টার, ব্যাকআপ রিকভারি অডিট লগ, সিকিউরিটি রুলস অডিট, ত্রুটি পর্যবেক্ষণ ও চূড়ান্ত QA/রিলিজ ড্যাশবোর্ড"
            ),
            highlightsEn = listOf(
                "Weekly/Monthly/Quarterly/Yearly Smart Analytics charts, completeness & quality scores, and PDF/Excel/CSV export",
                "Report Quality Control engine (required fields, duplicate prevention, cross-section checks & inline AI polish)",
                "Notification Center, Backup Recovery Audit Log, Security Rules Audit, Runtime Error Monitor & Final QA/Release Dashboard"
            )
        ),
        ChangelogEntry(
            versionName = "1.4.0",
            buildNumber = 4,
            releaseDate = "2026-12-12",
            titleBn = "স্মার্ট AI অ্যাসিস্ট্যান্ট ও স্মার্ট সার্টিফিকেট ম্যানেজমেন্ট সিস্টেম",
            titleEn = "Smart AI Assistant & Smart Certificate Management Center",
            highlightsBn = listOf(
                "গোপনীয়তা সম্মতি ও PII সুরক্ষাসহ বাংলা/ইংরেজি স্মার্ট AI সহায়ক (স্বয়ংক্রিয় পরিবর্তন বা অনুমোদনমুক্ত)",
                "৯টি ক্যাটাগরির সার্টিফিকেট টেমপ্লেট, মাসিক যোগ্যতা যাচাই ও বহুমুখী অনুমোদন ও স্বাক্ষর",
                "ইস্যু-পরবর্তী অপরিবর্তনীয় মূল তথ্যসহ আলাদা ডিজাইন স্টুডিও, A4/A5 পোর্ট্রেট ও ল্যান্ডস্কেপ PDF ও প্রিন্ট",
                "পাবলিক QR যাচাইকরণ (CERT_...), বাতিল/প্রতিস্থাপন, অ্যানালিটিক্স ও অপরিবর্তনীয় অডিট লগ"
            ),
            highlightsEn = listOf(
                "Privacy-consented Bengali/English Smart AI Assistant with PII redaction and zero auto-mutation",
                "9 Certificate categories, 18 default templates, monthly eligibility check & multi-level signature approvals",
                "Post-issue immutable credential records with independent Customization Studio, A4/A5 Portrait & Landscape PDF/Print",
                "Public-safe QR certificate verification (CERT_...), revoke/supersede lifecycle, analytics & append-only audit trail"
            )
        ),
        ChangelogEntry(
            versionName = "1.3.0",
            buildNumber = 3,
            releaseDate = "2026-12-11",
            titleBn = "ই-রেজিস্টার (E-Register) আর্কিটেকচার, রিপোর্টিং ইঞ্জিন ও পাঠাগার মডিউল",
            titleEn = "E-Register Architecture, Configurable Reporting Engine & Library Upgrade",
            highlightsBn = listOf(
                "অ্যাপ ও ওয়েবের পরিচয় E-Register-এ হালনাগাদ ও সমন্বিত লোগো/স্প্ল্যাশ ইন্টিগ্রেশন",
                "পাঠাগার ও বইয়ের তালিকা মডিউল: মোট/উপলব্ধ/ইস্যু/ফেরত/ক্ষতিগ্রস্ত-নিখোঁজ হিসাব ও সার্চ",
                "আর্থিক প্রতিবেদনে বাজেট বরাদ্দ, প্রাপ্তি, বকেয়া, উদ্বৃত্ত/ঘাটতি ও স্বয়ংক্রিয় হিসাব যাচাই",
                "প্রশাসনিক ভ্রমণ রেকর্ড, কনফিগারেবল স্বাক্ষর সেকশন ও Web PWA-তে পূর্ণাঙ্গ রিপোর্টিং/এক্সপোর্ট"
            ),
            highlightsEn = listOf(
                "Unified E-Register identity across Android, Web PWA, splash screen, print & exports",
                "Dedicated Library & Book Inventory module with copy-math validation & filters",
                "Financial budget allocation, surplus/deficit & automatic arithmetic verification",
                "General administrative travel records, configurable signature sections & full Web PWA reporting"
            )
        ),
        ChangelogEntry(
            versionName = "1.2.0",
            buildNumber = 2,
            releaseDate = "2026-12-10",
            titleBn = "ব্র্যান্ড আইডেন্টিটি, ডিপ ব্লু UI ও অ্যাডভান্সড ব্যাকআপ রিকভারি",
            titleEn = "Brand Identity, Deep Blue UI & Advanced Disaster Recovery",
            highlightsBn = listOf(
                "ডিপ ব্লু, সাদা ও সবুজ অ্যাকসেন্ট ডিজাইন সিস্টেম এবং নতুন আইকন/স্প্ল্যাশ স্ক্রিন",
                "অ্যাপ ভার্সন ম্যানেজমেন্ট, রিলিজ নোট ও মিনিমাম ভার্সন নীতি যুক্ত হয়েছে",
                "দৈনিক/সাপ্তাহিক/মাসিক সিডিউলড ব্যাকআপ, ফাইল ইনভেন্টরি ও সেফটি রিকভারি পয়েন্ট আপগ্রেড",
                "ডিভাইস মাইগ্রেশন সিঙ্ক চেকলিস্ট, রিটেনশন পলিসি ও শেষ যাচাইকৃত রিকভারি পয়েন্ট সুরক্ষা"
            ),
            highlightsEn = listOf(
                "Unified Deep Blue, White & Green Accent design system with new launcher icon & splash screen",
                "Version management, changelog viewer, and minimum supported version checks",
                "Upgraded daily/weekly/monthly scheduled backups, file inventory verification, and recovery points",
                "New-device migration checklist, retention policy engine, and last-recovery-point protection"
            )
        ),
        ChangelogEntry(
            versionName = "1.1.0",
            buildNumber = 1,
            releaseDate = "2026-12-08",
            titleBn = "মোবাইল+পাসওয়ার্ড লগইন ও Google Search ফিক্স",
            titleEn = "Mobile + Password Auth & Google Search Grounding Upgrade",
            highlightsBn = listOf(
                "OTP/SMS ছাড়াই মোবাইল নম্বর ও দুইবার পাসওয়ার্ড নিশ্চিতকরণে অ্যাকাউন্ট তৈরি ও লগইন",
                "PBKDF2-HMAC-SHA256 হ্যাশিং ও Google সার্চ গ্রাউন্ডিং ফলাফল উন্নয়ন"
            ),
            highlightsEn = listOf(
                "Passwordless-OTP replacement: Mobile Number + Password login with double confirmation signup",
                "PBKDF2-HMAC-SHA256 credential vault and improved Google Search grounding reliability"
            )
        ),
        ChangelogEntry(
            versionName = "1.0.0",
            buildNumber = 1,
            releaseDate = "2026-12-04",
            titleBn = "মূল ডিজিটাল রেজিস্টার ও ডকুমেন্ট সেন্টার রিলিজ",
            titleEn = "Initial ICS Digital Register & Document Center Release",
            highlightsBn = listOf(
                "নোটবুক, আর্থিক খতিয়ান, ১২-সেকশন রিপোর্ট, কাস্টম রেজিস্টার বিল্ডার ও QR ভেরিফিকেশন"
            ),
            highlightsEn = listOf(
                "Smart Notebook, BDT Ledger, 12-section Reports, Register Builder & Public QR Verification"
            )
        )
    )

    fun evaluateUpdateStatus(
        latestPublishedVersion: String = currentVersionName,
        latestPublishedBuild: Int = currentBuildNumber,
        minBuildOverride: Int = minSupportedBuild,
        minVersionOverride: String = minSupportedVersion
    ): AppVersionStatus {
        val updateAvailable = latestPublishedBuild > currentBuildNumber ||
            compareSemVer(latestPublishedVersion, currentVersionName) > 0
        val belowMin = currentBuildNumber < minBuildOverride ||
            compareSemVer(currentVersionName, minVersionOverride) < 0

        return AppVersionStatus(
            currentVersion = currentVersionName,
            currentBuild = currentBuildNumber,
            releaseDate = releaseDate,
            minSupportedVersion = minVersionOverride,
            minSupportedBuild = minBuildOverride,
            latestPublishedVersion = latestPublishedVersion,
            latestPublishedBuild = latestPublishedBuild,
            updateAvailable = updateAvailable,
            belowMinimumSupported = belowMin,
            distributionChannel = "Google Play Console / Verified Release APK",
            autoUpdateClaimed = false
        )
    }

    fun compareSemVer(a: String, b: String): Int {
        val pa = a.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val pb = b.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
