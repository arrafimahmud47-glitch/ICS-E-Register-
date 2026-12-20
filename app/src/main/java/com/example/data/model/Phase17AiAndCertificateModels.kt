package com.example.data.model

import androidx.annotation.Keep
import com.example.security.SecurityRedactor
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom

enum class AiAssistantMode(val labelBn: String, val labelEn: String) {
    GUIDE("ফিচার ও রিপোর্ট গাইড", "Feature & Report Guide"),
    SPELL_GRAMMAR("ভাষা, বানান ও বিন্যাস", "Language, Spelling & Format"),
    REPORT_SUMMARY("রিপোর্ট সারসংক্ষেপ", "Report Summarizer"),
    PDF_EXCEL_EXPLAIN("PDF ও Excel বিশ্লেষণ", "PDF & Excel Explainer"),
    FORM_VALIDATION("ফর্ম যাচাই ও নির্দেশনা", "Form Completeness Check"),
    GENERAL_QA("সাধারণ প্রশ্নোত্তর", "General Workspace Q&A");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): AiAssistantMode =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: GUIDE
    }
}

@Keep
@IgnoreExtraProperties
data class AiChatTurn(
    val role: String = "user", // "user" or "assistant"
    val text: String = "",
    val mode: String = AiAssistantMode.GENERAL_QA.name,
    val timestampLabel: String = "",
    val suggestedDraftText: String = "",
    val appliedToDraft: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "role" to if (role == "assistant") "assistant" else "user",
        "text" to text.trim().take(6000),
        "mode" to AiAssistantMode.fromRaw(mode).name,
        "timestampLabel" to timestampLabel.trim().take(40),
        "suggestedDraftText" to suggestedDraftText.trim().take(3000),
        "appliedToDraft" to appliedToDraft
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): AiChatTurn = AiChatTurn(
            role = (map["role"] as? String).orEmpty().ifBlank { "user" },
            text = (map["text"] as? String).orEmpty(),
            mode = AiAssistantMode.fromRaw(map["mode"] as? String).name,
            timestampLabel = (map["timestampLabel"] as? String).orEmpty(),
            suggestedDraftText = (map["suggestedDraftText"] as? String).orEmpty(),
            appliedToDraft = (map["appliedToDraft"] as? Boolean) ?: false
        )
    }
}

@Keep
@IgnoreExtraProperties
data class AiAssistantSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "E-Register Assistant",
    val mode: String = AiAssistantMode.GUIDE.name,
    val language: String = AppLanguage.BENGALI.code,
    val privacyConsentAccepted: Boolean = false,
    val turns: List<Map<String, Any>> = emptyList(),
    val lastPromptSummary: String = "",
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typedTurns(): List<AiChatTurn> = turns.map { AiChatTurn.fromMap(it) }

    fun toCreateMap(uid: String): Map<String, Any> = mutableMapOf<String, Any>(
        "userId" to uid,
        "createdAt" to FieldValue.serverTimestamp()
    ).apply { putAll(toUpdateMap()) }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().ifBlank { "E-Register Assistant" }.take(160),
        "mode" to AiAssistantMode.fromRaw(mode).name,
        "language" to if (language == "en") "en" else "bn",
        "privacyConsentAccepted" to privacyConsentAccepted,
        "turns" to turns.takeLast(80),
        "lastPromptSummary" to SecurityRedactor.redact(lastPromptSummary, 500),
        "archived" to archived,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

enum class CertificateCategory(
    val labelBn: String,
    val labelEn: String,
    val defaultTitleBn: String,
    val defaultTitleEn: String
) {
    COURSE_COMPLETION(
        "কোর্স সমাপ্তি",
        "Course Completion",
        "কোর্স সমাপ্তি সনদপত্র",
        "Certificate of Course Completion"
    ),
    TRAINING_COMPLETION(
        "প্রশিক্ষণ সমাপ্তি",
        "Training Completion",
        "প্রশিক্ষণ সমাপ্তি সনদপত্র",
        "Certificate of Training Completion"
    ),
    EDUCATIONAL_ACHIEVEMENT(
        "শিক্ষাগত অর্জন",
        "Educational Achievement",
        "শিক্ষাগত অর্জন সম্মাননা সনদ",
        "Certificate of Educational Achievement"
    ),
    DIGITAL_SKILLS(
        "ডিজিটাল দক্ষতা",
        "Digital Skills",
        "ডিজিটাল দক্ষতা সনদপত্র",
        "Certificate of Digital Skills"
    ),
    MONTHLY_LEARNING_ACHIEVEMENT(
        "মাসিক শিক্ষণ অর্জন",
        "Monthly Learning Achievement",
        "মাসিক শিক্ষণ অর্জন সনদপত্র",
        "Monthly Learning Achievement Certificate"
    ),
    ANNUAL_ACHIEVEMENT(
        "বার্ষিক অর্জন",
        "Annual Achievement",
        "বার্ষিক কৃতিত্ব সনদপত্র",
        "Annual Achievement Certificate"
    ),
    SPECIAL_RECOGNITION(
        "বিশেষ স্বীকৃতি",
        "Special Recognition",
        "বিশেষ স্বীকৃতি সনদপত্র",
        "Certificate of Special Recognition"
    ),
    EXCELLENCE(
        "উৎকর্ষতা",
        "Excellence",
        "শ্রেষ্ঠত্ব ও উৎকর্ষতা সনদপত্র",
        "Certificate of Excellence"
    ),
    PARTICIPATION(
        "অংশগ্রহণ",
        "Participation",
        "অংশগ্রহণ সনদপত্র",
        "Certificate of Participation"
    );

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): CertificateCategory =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: COURSE_COMPLETION
    }
}

enum class CertificateStyle(
    val labelBn: String,
    val labelEn: String,
    val primaryHex: String,
    val accentHex: String
) {
    CLASSIC("ক্লাসিক ফর্মাল", "Classic Formal", "#0D3B66", "#B8860B"),
    PREMIUM("প্রিমিয়াম গোল্ড", "Premium Gold", "#102A43", "#1E824C"),
    MODERN("মডার্ন ব্যালেন্সড", "Modern Balanced", "#1B4332", "#0D47A1"),
    MINIMAL("মিনিমাল ক্লিন", "Minimal Clean", "#1E293B", "#0F766E");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): CertificateStyle =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: CLASSIC
    }
}

enum class CertificateApplicationStatus(val labelBn: String, val labelEn: String) {
    PENDING("অনুমোদনের অপেক্ষায়", "Pending Approval"),
    APPROVED("অনুমোদিত (ইস্যুর জন্য প্রস্তুত)", "Approved (Ready to Issue)"),
    REJECTED("প্রত্যাখ্যাত", "Rejected"),
    ISSUED("ইস্যুকৃত", "Issued");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): CertificateApplicationStatus =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: PENDING
    }
}

enum class CertificateLifecycleStatus(val labelBn: String, val labelEn: String) {
    ISSUED("বৈধ / ইস্যুকৃত", "Issued & Valid"),
    REVOKED("বাতিলকৃত", "Revoked"),
    SUPERSEDED("নতুন সংস্করণে প্রতিস্থাপিত", "Superseded");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): CertificateLifecycleStatus =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: ISSUED
    }
}

enum class CertificateVerificationStatus(val labelBn: String, val labelEn: String) {
    VALID("বৈধ ও যাচাইকৃত", "Valid & Verified"),
    REVOKED("বাতিলকৃত", "Revoked"),
    SUPERSEDED("প্রতিস্থাপিত", "Superseded");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): CertificateVerificationStatus =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: VALID
    }
}

@Keep
@IgnoreExtraProperties
data class CertificateTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = CertificateCategory.COURSE_COMPLETION.name,
    val style: String = CertificateStyle.CLASSIC.name,
    val language: String = "bilingual",
    val titleBn: String = CertificateCategory.COURSE_COMPLETION.defaultTitleBn,
    val titleEn: String = CertificateCategory.COURSE_COMPLETION.defaultTitleEn,
    val bodyTemplateBn: String = "",
    val bodyTemplateEn: String = "",
    val primaryColorHex: String = "#0D3B66",
    val accentColorHex: String = "#B8860B",
    val defaultPaperSize: String = "A4",
    val defaultOrientation: String = "LANDSCAPE",
    val requiredApprovalsCount: Long = 1L,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): CertificateCategory = CertificateCategory.fromRaw(category)
    fun styleEnum(): CertificateStyle = CertificateStyle.fromRaw(style)

    fun toCreateMap(uid: String): Map<String, Any> = mutableMapOf<String, Any>(
        "userId" to uid,
        "createdAt" to FieldValue.serverTimestamp()
    ).apply { putAll(toUpdateMap()) }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().ifBlank { "Certificate Template" }.take(120),
        "category" to CertificateCategory.fromRaw(category).name,
        "style" to CertificateStyle.fromRaw(style).name,
        "language" to if (language in setOf("bn", "en", "bilingual")) language else "bilingual",
        "titleBn" to titleBn.trim().ifBlank { categoryEnum().defaultTitleBn }.take(160),
        "titleEn" to titleEn.trim().ifBlank { categoryEnum().defaultTitleEn }.take(160),
        "bodyTemplateBn" to bodyTemplateBn.trim().take(2000),
        "bodyTemplateEn" to bodyTemplateEn.trim().take(2000),
        "primaryColorHex" to primaryColorHex.trim().ifBlank { "#0D3B66" }.take(12),
        "accentColorHex" to accentColorHex.trim().ifBlank { "#B8860B" }.take(12),
        "defaultPaperSize" to if (defaultPaperSize == "A5") "A5" else "A4",
        "defaultOrientation" to if (defaultOrientation == "PORTRAIT") "PORTRAIT" else "LANDSCAPE",
        "requiredApprovalsCount" to requiredApprovalsCount.coerceIn(1L, 4L),
        "archived" to archived,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

object CertificateTemplateCatalog {
    fun defaultTemplates(): List<CertificateTemplate> {
        val list = mutableListOf<CertificateTemplate>()
        val styles = listOf(CertificateStyle.CLASSIC, CertificateStyle.PREMIUM, CertificateStyle.MODERN, CertificateStyle.MINIMAL)
        CertificateCategory.entries.forEachIndexed { catIdx, cat ->
            val primaryStyle = styles[catIdx % styles.size]
            val altStyle = styles[(catIdx + 1) % styles.size]
            list += CertificateTemplate(
                id = "preset_${cat.name.lowercase()}_1",
                name = "${cat.labelEn} — ${primaryStyle.labelEn}",
                category = cat.name,
                style = primaryStyle.name,
                language = "bilingual",
                titleBn = cat.defaultTitleBn,
                titleEn = cat.defaultTitleEn,
                bodyTemplateBn = "এই মর্মে প্রত্যয়ন করা যাচ্ছে যে তিনি ${cat.labelBn} কার্যক্রম সাফল্যের সাথে সম্পন্ন করেছেন।",
                bodyTemplateEn = "This certifies successful fulfillment of the ${cat.labelEn} program standards and administrative milestones.",
                primaryColorHex = primaryStyle.primaryHex,
                accentColorHex = primaryStyle.accentHex,
                defaultPaperSize = "A4",
                defaultOrientation = "LANDSCAPE",
                requiredApprovalsCount = if (cat == CertificateCategory.ANNUAL_ACHIEVEMENT || cat == CertificateCategory.EXCELLENCE) 2L else 1L
            )
            list += CertificateTemplate(
                id = "preset_${cat.name.lowercase()}_2",
                name = "${cat.labelEn} — ${altStyle.labelEn}",
                category = cat.name,
                style = altStyle.name,
                language = "bilingual",
                titleBn = cat.defaultTitleBn,
                titleEn = cat.defaultTitleEn,
                bodyTemplateBn = "${cat.labelBn} অর্জনের স্বীকৃতিস্বরূপ এই সম্মাননা সনদ প্রদান করা হলো।",
                bodyTemplateEn = "Presented in official recognition of verified ${cat.labelEn} performance and timely record keeping.",
                primaryColorHex = altStyle.primaryHex,
                accentColorHex = altStyle.accentHex,
                defaultPaperSize = "A4",
                defaultOrientation = if (catIdx % 2 == 0) "PORTRAIT" else "LANDSCAPE",
                requiredApprovalsCount = 1L
            )
        }
        return list
    }
}

@Keep
@IgnoreExtraProperties
data class CertificateApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workspaceId: String = "default",
    val templateId: String = "preset_course_completion_1",
    val category: String = CertificateCategory.COURSE_COMPLETION.name,
    val recipientDisplayName: String = "",
    val recipientOrgUnit: String = "",
    val title: String = "",
    val achievementSummary: String = "",
    val periodLabel: String = "",
    val sourceReportId: String = "",
    val eligibilityScore: Long = 0L,
    val eligibilityPassed: Boolean = false,
    val eligibilityNotes: String = "",
    val requiredApprovalsCount: Long = 1L,
    val approvalsCompletedCount: Long = 0L,
    val status: String = CertificateApplicationStatus.PENDING.name,
    val rejectionReason: String = "",
    val issuedCertificateId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): CertificateApplicationStatus = CertificateApplicationStatus.fromRaw(status)
    fun categoryEnum(): CertificateCategory = CertificateCategory.fromRaw(category)

    fun toCreateMap(uid: String): Map<String, Any> = mutableMapOf<String, Any>(
        "userId" to uid,
        "createdAt" to FieldValue.serverTimestamp()
    ).apply { putAll(toUpdateMap()) }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "templateId" to templateId.trim().ifBlank { "preset_course_completion_1" }.take(128),
        "category" to CertificateCategory.fromRaw(category).name,
        "recipientDisplayName" to recipientDisplayName.trim().ifBlank { "Recipient" }.take(120),
        "recipientOrgUnit" to recipientOrgUnit.trim().take(120),
        "title" to title.trim().ifBlank { categoryEnum().defaultTitleEn }.take(160),
        "achievementSummary" to achievementSummary.trim().take(2000),
        "periodLabel" to periodLabel.trim().ifBlank { "2026-12" }.take(60),
        "sourceReportId" to sourceReportId.trim().take(128),
        "eligibilityScore" to eligibilityScore.coerceIn(0L, 100L),
        "eligibilityPassed" to eligibilityPassed,
        "eligibilityNotes" to eligibilityNotes.trim().take(1000),
        "requiredApprovalsCount" to requiredApprovalsCount.coerceIn(1L, 4L),
        "approvalsCompletedCount" to approvalsCompletedCount.coerceIn(0L, 4L),
        "status" to CertificateApplicationStatus.fromRaw(status).name,
        "rejectionReason" to rejectionReason.trim().take(500),
        "issuedCertificateId" to issuedCertificateId.trim().take(128),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CertificateApproval(
    @DocumentId val id: String = "",
    val userId: String = "",
    val applicationId: String = "",
    val levelIndex: Long = 1L,
    val approverName: String = "",
    val approverDesignation: String = "",
    val decision: String = "APPROVED",
    val decisionNote: String = "",
    val signedDate: String = "",
    val signatureImageData: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mutableMapOf<String, Any>(
        "userId" to uid,
        "createdAt" to FieldValue.serverTimestamp()
    ).apply { putAll(toUpdateMap()) }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "applicationId" to applicationId.trim().take(128),
        "levelIndex" to levelIndex.coerceIn(1L, 4L),
        "approverName" to approverName.trim().ifBlank { "Approver" }.take(100),
        "approverDesignation" to approverDesignation.trim().ifBlank { "Coordinator" }.take(100),
        "decision" to if (decision.equals("REJECTED", ignoreCase = true)) "REJECTED" else "APPROVED",
        "decisionNote" to decisionNote.trim().take(500),
        "signedDate" to signedDate.trim().ifBlank { "2026-12-12" }.take(30),
        "signatureImageData" to signatureImageData.trim().take(15_500),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toSnapshotMap(): Map<String, Any> = mapOf(
        "levelIndex" to levelIndex.coerceIn(1L, 4L),
        "approverName" to approverName.trim().ifBlank { "Approver" }.take(100),
        "approverDesignation" to approverDesignation.trim().ifBlank { "Coordinator" }.take(100),
        "signedDate" to signedDate.trim().ifBlank { "2026-12-12" }.take(30),
        "signatureImageData" to signatureImageData.trim().take(15_500)
    )
}

data class CertificateApproverSignatureSnapshot(
    val levelIndex: Long = 1L,
    val approverName: String = "",
    val approverDesignation: String = "",
    val signedDate: String = "",
    val signatureImageData: String = ""
) {
    companion object {
        fun fromMap(map: Map<String, Any?>): CertificateApproverSignatureSnapshot =
            CertificateApproverSignatureSnapshot(
                levelIndex = (map["levelIndex"] as? Number)?.toLong() ?: 1L,
                approverName = (map["approverName"] as? String).orEmpty(),
                approverDesignation = (map["approverDesignation"] as? String).orEmpty(),
                signedDate = (map["signedDate"] as? String).orEmpty(),
                signatureImageData = (map["signatureImageData"] as? String).orEmpty()
            )
    }
}

@Keep
@IgnoreExtraProperties
data class CertificateRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workspaceId: String = "default",
    val applicationId: String = "",
    val templateId: String = "",
    val certificateNumber: String = "",
    val verificationCode: String = "",
    val category: String = CertificateCategory.COURSE_COMPLETION.name,
    val recipientDisplayName: String = "",
    val recipientOrgUnit: String = "",
    val title: String = "",
    val description: String = "",
    val periodLabel: String = "",
    val issuingDate: String = "",
    val language: String = "bilingual",
    val issuedFromApprovalCount: Long = 1L,
    val approverSignatures: List<Map<String, Any>> = emptyList(),
    val sha256Digest: String = "",
    val status: String = CertificateLifecycleStatus.ISSUED.name,
    val revokedReason: String = "",
    val supersededByCertId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): CertificateCategory = CertificateCategory.fromRaw(category)
    fun statusEnum(): CertificateLifecycleStatus = CertificateLifecycleStatus.fromRaw(status)
    fun typedSignatures(): List<CertificateApproverSignatureSnapshot> =
        approverSignatures.map { CertificateApproverSignatureSnapshot.fromMap(it) }

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "applicationId" to applicationId.trim().take(128),
        "templateId" to templateId.trim().take(128),
        "certificateNumber" to certificateNumber.trim().take(64),
        "verificationCode" to verificationCode.trim().take(64),
        "category" to CertificateCategory.fromRaw(category).name,
        "recipientDisplayName" to recipientDisplayName.trim().ifBlank { "Recipient" }.take(120),
        "recipientOrgUnit" to recipientOrgUnit.trim().take(120),
        "title" to title.trim().ifBlank { categoryEnum().defaultTitleEn }.take(160),
        "description" to description.trim().take(2000),
        "periodLabel" to periodLabel.trim().take(60),
        "issuingDate" to issuingDate.trim().ifBlank { "2026-12-12" }.take(30),
        "language" to if (language in setOf("bn", "en", "bilingual")) language else "bilingual",
        "issuedFromApprovalCount" to issuedFromApprovalCount.coerceIn(1L, 4L),
        "approverSignatures" to approverSignatures,
        "sha256Digest" to sha256Digest.trim().take(64),
        "status" to CertificateLifecycleStatus.ISSUED.name,
        "revokedReason" to revokedReason.trim().take(500),
        "supersededByCertId" to supersededByCertId.trim().take(128),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CertificateVersion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val certificateId: String = "",
    val versionNumber: Long = 1L,
    val style: String = CertificateStyle.CLASSIC.name,
    val language: String = "bilingual",
    val paperSize: String = "A4",
    val orientation: String = "LANDSCAPE",
    val primaryColorHex: String = "#0D3B66",
    val accentColorHex: String = "#B8860B",
    val borderStyle: String = "DOUBLE_GOLD",
    val fontStyle: String = "SERIF_CLASSIC",
    val sealStyle: String = "EMBLEM_GOLD",
    val customSubtitle: String = "E-Register Verified Credential",
    val headerNote: String = "E-Register",
    val footerNote: String = "Verified via E-Register QR Ledger",
    val showQrCode: Boolean = true,
    val showSignatures: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun styleEnum(): CertificateStyle = CertificateStyle.fromRaw(style)

    fun toCreateMap(uid: String): Map<String, Any> = mutableMapOf<String, Any>(
        "userId" to uid,
        "createdAt" to FieldValue.serverTimestamp()
    ).apply { putAll(toUpdateMap()) }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "certificateId" to certificateId.trim().take(128),
        "versionNumber" to versionNumber.coerceIn(1L, 500L),
        "style" to CertificateStyle.fromRaw(style).name,
        "language" to if (language in setOf("bn", "en", "bilingual")) language else "bilingual",
        "paperSize" to if (paperSize == "A5") "A5" else "A4",
        "orientation" to if (orientation == "PORTRAIT") "PORTRAIT" else "LANDSCAPE",
        "primaryColorHex" to primaryColorHex.trim().ifBlank { "#0D3B66" }.take(12),
        "accentColorHex" to accentColorHex.trim().ifBlank { "#B8860B" }.take(12),
        "borderStyle" to borderStyle.trim().ifBlank { "DOUBLE_GOLD" }.take(40),
        "fontStyle" to fontStyle.trim().ifBlank { "SERIF_CLASSIC" }.take(40),
        "sealStyle" to sealStyle.trim().ifBlank { "EMBLEM_GOLD" }.take(40),
        "customSubtitle" to customSubtitle.trim().take(200),
        "headerNote" to headerNote.trim().take(200),
        "footerNote" to footerNote.trim().take(200),
        "showQrCode" to showQrCode,
        "showSignatures" to showSignatures,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CertificateAuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val targetType: String = "CERTIFICATE",
    val targetId: String = "",
    val summary: String = "",
    val actorLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "action" to action.trim().ifBlank { "ACTION" }.take(60),
        "targetType" to if (targetType in setOf("APPLICATION", "APPROVAL", "CERTIFICATE", "VERSION", "TEMPLATE")) targetType else "CERTIFICATE",
        "targetId" to targetId.trim().ifBlank { uid }.take(128),
        "summary" to SecurityRedactor.redact(summary, 500).ifBlank { "Certificate action logged" },
        "actorLabel" to SecurityRedactor.redact(actorLabel, 120).ifBlank { "Administrator" },
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CertificateVerificationRecord(
    @DocumentId val id: String = "",
    val certCode: String = "",
    val certificateNumber: String = "",
    val certificateId: String = "",
    val ownerUid: String = "",
    val recipientLabel: String = "",
    val category: String = CertificateCategory.COURSE_COMPLETION.name,
    val title: String = "",
    val issuingDate: String = "",
    val status: String = CertificateVerificationStatus.VALID.name,
    val sha256Digest: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): CertificateCategory = CertificateCategory.fromRaw(category)
    fun statusEnum(): CertificateVerificationStatus = CertificateVerificationStatus.fromRaw(status)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "certCode" to certCode.trim().take(64),
        "certificateNumber" to certificateNumber.trim().take(64),
        "certificateId" to certificateId.trim().take(128),
        "ownerUid" to uid,
        "recipientLabel" to recipientLabel.trim().ifBlank { "Verified Recipient" }.take(120),
        "category" to CertificateCategory.fromRaw(category).name,
        "title" to title.trim().ifBlank { "Certificate" }.take(160),
        "issuingDate" to issuingDate.trim().ifBlank { "2026-12-12" }.take(30),
        "status" to CertificateVerificationStatus.fromRaw(status).name,
        "sha256Digest" to sha256Digest.trim().take(64),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class CertificateEligibilityResult(
    val periodLabel: String,
    val score: Int,
    val eligible: Boolean,
    val autoIssueBlocked: Boolean,
    val summaryBn: String,
    val summaryEn: String,
    val criteriaBreakdown: List<String>,
    val suggestedCategory: CertificateCategory,
    val matchingReportId: String
)

object CertificateEligibilityEngine {
    private val rng = SecureRandom()

    fun generateCertCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = buildString {
            repeat(10) { append(chars[rng.nextInt(chars.length)]) }
        }
        return "CERT_$suffix"
    }

    fun generateCertificateNumber(existingCount: Int, year: String = "2026"): String {
        val seq = (existingCount + 1).coerceAtLeast(1).toString().padStart(4, '0')
        return "ER-$year-$seq"
    }

    fun computeCertificateDigest(
        certificateNumber: String,
        verificationCode: String,
        recipientDisplayName: String,
        category: String,
        title: String,
        issuingDate: String,
        approverCount: Long
    ): String {
        val canonical = listOf(
            certificateNumber.trim(),
            verificationCode.trim(),
            recipientDisplayName.trim(),
            category.trim(),
            title.trim(),
            issuingDate.trim(),
            approverCount.toString()
        ).joinToString("|")
        return Phase5Calculations.sha256Hex(canonical)
    }

    fun evaluateMonthlyEligibility(
        periodLabel: String,
        reports: List<AdminReport>,
        activities: List<ActivityRecord>,
        workspaceId: String = "default",
        language: AppLanguage = AppLanguage.BENGALI
    ): CertificateEligibilityResult {
        val period = periodLabel.trim().ifBlank { "2026-12" }
        val scopedReports = reports.filter {
            (workspaceId == "default" || it.workspaceId == workspaceId) &&
                (it.periodLabel.equals(period, ignoreCase = true) || it.submittedDateLabel.startsWith(period) || reports.size <= 3)
        }
        val approvedReport = scopedReports.firstOrNull {
            it.statusEnum() == ReportWorkflowStatus.APPROVED
        }
        val submittedOrReviewReport = approvedReport ?: scopedReports.firstOrNull {
            it.statusEnum() in setOf(ReportWorkflowStatus.SUBMITTED, ReportWorkflowStatus.UNDER_REVIEW)
        }
        val completedActivities = activities.count {
            it.status == RecordStatus.COMPLETED.name &&
                (workspaceId == "default" || it.workspaceId == workspaceId) &&
                (it.activityDate.startsWith(period) || activities.size <= 5)
        }

        var score = 0
        val criteria = mutableListOf<String>()
        val bn = language == AppLanguage.BENGALI

        if (approvedReport != null) {
            score += 45
            criteria += if (bn) "অনুমোদিত প্রশাসনিক রিপোর্ট পাওয়া গেছে (${approvedReport.refNumber}): +৪৫"
            else "Approved administrative report verified (${approvedReport.refNumber}): +45"
        } else if (submittedOrReviewReport != null) {
            score += 20
            criteria += if (bn) "রিপোর্ট জমা আছে কিন্তু চূড়ান্ত অনুমোদনের অপেক্ষায় (${submittedOrReviewReport.refNumber}): +২০"
            else "Report submitted but still awaiting final approval (${submittedOrReviewReport.refNumber}): +20"
        } else {
            criteria += if (bn) "এই সময়কালের কোনো অনুমোদিত রিপোর্ট পাওয়া যায়নি: ০"
            else "No approved administrative report found for period $period: 0"
        }

        val eduAchieved = scopedReports.sumOf { it.eduAchieved }
        val eduTarget = scopedReports.sumOf { it.eduTarget }
        if (eduAchieved > 0L || completedActivities >= 2) {
            val eduPts = if (eduTarget > 0L && eduAchieved >= eduTarget) 30 else 20
            score += eduPts
            criteria += if (bn) "শিক্ষা/প্রশিক্ষণ ও কার্যক্রম অগ্রগতি ($eduAchieved/${eduTarget.coerceAtLeast(1)}): +$eduPts"
            else "Learning/training & activity completion ($eduAchieved/${eduTarget.coerceAtLeast(1)}): +$eduPts"
        } else {
            criteria += if (bn) "শিক্ষা/প্রশিক্ষণ বা কার্যক্রম সম্পন্ন তথ্য অপর্যাপ্ত: ০"
            else "Insufficient completed learning/activity milestones: 0"
        }

        val targetQualityReport = approvedReport ?: submittedOrReviewReport ?: scopedReports.firstOrNull()
        val qcResult = targetQualityReport?.let {
            ReportQualityControlEngine.evaluate(it, reports, language)
        }
        val hasCompleteSummary = scopedReports.any {
            it.generalSummary.trim().length >= 15 &&
                it.title.isNotBlank() &&
                FinancialReportValidationEngine.validate(
                    it.openingBalancePaisa,
                    it.incomeEntries,
                    it.expenseEntries,
                    it.welfareAllocationPaisa,
                    it.travelExpensePaisa,
                    language
                ).isValid
        }
        if (hasCompleteSummary && (qcResult == null || qcResult.passedRequired)) {
            val qualityPts = if (qcResult != null && qcResult.qualityScore >= 75) 25 else 20
            score += qualityPts
            criteria += if (bn) "তথ্যের পূর্ণতা ও মান যাচাই (${qcResult?.qualityScore ?: 100}%): +$qualityPts"
            else "Report completeness & quality check (${qcResult?.qualityScore ?: 100}%): +$qualityPts"
        } else if (qcResult != null && qcResult.blockingErrors.isNotEmpty()) {
            criteria += if (bn) "রিপোর্টের মান নিয়ন্ত্রণ ত্রুটি: ${qcResult.blockingErrors.first()}"
            else "Report quality blocking issue: ${qcResult.blockingErrors.first()}"
        } else {
            criteria += if (bn) "রিপোর্টের সারসংক্ষেপ বা হিসাব পূর্ণতা যাচাই অসম্পূর্ণ: ০"
            else "Summary or financial completeness check incomplete: 0"
        }

        val clamped = score.coerceIn(0, 100)
        // Strict rule: submission alone NEVER qualifies without approved report + quality check pass + minimum 70 score
        val eligible = approvedReport != null && (qcResult?.blockingErrors?.isEmpty() ?: true) && clamped >= 70
        val suggestedCategory = when {
            scopedReports.any { it.periodType == ReportingPeriodType.ANNUAL.name } -> CertificateCategory.ANNUAL_ACHIEVEMENT
            eduAchieved > 0L && eligible -> CertificateCategory.MONTHLY_LEARNING_ACHIEVEMENT
            completedActivities >= 2 -> CertificateCategory.TRAINING_COMPLETION
            else -> CertificateCategory.COURSE_COMPLETION
        }
        val summaryBn = if (eligible) {
            "যোগ্যতা পরীক্ষায় উত্তীর্ণ ($clamped/১০০)। স্বয়ংক্রিয়ভাবে সার্টিফিকেট ইস্যু হয় না—আবেদন জমা দিয়ে অনুমোদন সম্পন্ন করুন।"
        } else {
            "বর্তমানে অযোগ্য ($clamped/১০০)। অনুমোদিত রিপোর্ট, সম্পূর্ণ তথ্য ও অনুমোদন ছাড়া সার্টিফিকেট ইস্যু করা যাবে না।"
        }
        val summaryEn = if (eligible) {
            "Eligible ($clamped/100). Reports never auto-issue certificates—submit application for multi-level approval."
        } else {
            "Not yet eligible ($clamped/100). An approved report and required completeness milestones are needed before approval."
        }
        return CertificateEligibilityResult(
            periodLabel = period,
            score = clamped,
            eligible = eligible,
            autoIssueBlocked = true,
            summaryBn = summaryBn,
            summaryEn = summaryEn,
            criteriaBreakdown = criteria,
            suggestedCategory = suggestedCategory,
            matchingReportId = (approvedReport ?: submittedOrReviewReport)?.id.orEmpty()
        )
    }
}

data class CertificateDashboardAnalytics(
    val totalIssued: Int,
    val pendingApproval: Int,
    val approvedReadyToIssue: Int,
    val rejectedApplications: Int,
    val revokedOrSuperseded: Int,
    val monthlyCounts: Map<String, Int>,
    val categoryCounts: Map<CertificateCategory, Int>
)

object CertificateAnalyticsEngine {
    fun compute(
        applications: List<CertificateApplication>,
        certificates: List<CertificateRecord>
    ): CertificateDashboardAnalytics {
        val pending = applications.count { it.statusEnum() == CertificateApplicationStatus.PENDING }
        val approved = applications.count { it.statusEnum() == CertificateApplicationStatus.APPROVED }
        val rejected = applications.count { it.statusEnum() == CertificateApplicationStatus.REJECTED }
        val issued = certificates.count { it.statusEnum() == CertificateLifecycleStatus.ISSUED }
        val revokedOrSup = certificates.count {
            it.statusEnum() == CertificateLifecycleStatus.REVOKED ||
                it.statusEnum() == CertificateLifecycleStatus.SUPERSEDED
        }
        val monthly = linkedMapOf<String, Int>()
        certificates.forEach { cert ->
            val key = cert.periodLabel.ifBlank { cert.issuingDate.take(7) }.ifBlank { "Unspecified" }
            monthly[key] = (monthly[key] ?: 0) + 1
        }
        val byCat = linkedMapOf<CertificateCategory, Int>()
        certificates.forEach { cert ->
            val cat = cert.categoryEnum()
            byCat[cat] = (byCat[cat] ?: 0) + 1
        }
        return CertificateDashboardAnalytics(
            totalIssued = issued,
            pendingApproval = pending,
            approvedReadyToIssue = approved,
            rejectedApplications = rejected,
            revokedOrSuperseded = revokedOrSup,
            monthlyCounts = monthly,
            categoryCounts = byCat
        )
    }
}

object AiSafetyContextBuilder {
    const val SYSTEM_SAFETY_RULES =
        "You are the Smart AI Assistant inside E-Register (a bilingual Bengali/English administrative register, reporting, notebook, document, library, and certificate platform). " +
            "STRICT RULES: " +
            "1) NEVER claim that you submitted a report, approved a report, issued a certificate, or altered database records. State clearly that only the authorized user can submit, approve, save, or issue items. " +
            "2) Help users understand E-Register modules (Reports, Finance BDT Ledger, Library Inventory, Document Center, Smart AI Assistant, Certificate Center, QR Verify), improve Bengali/English spelling, grammar & formatting, summarize administrative reports concisely, explain PDF & Excel numeric metrics, and highlight incomplete/invalid form fields. " +
            "3) Keep guidance neutral, administrative, non-political, and never include any Roll field or request private personal secrets/API keys. " +
            "4) When suggesting improved text or summary text, include a clear section labeled '[SUGGESTED_DRAFT]' ... '[/SUGGESTED_DRAFT]' so the user can review and apply it explicitly with confirmation."

    fun buildRedactedPrompt(
        userQuery: String,
        mode: AiAssistantMode,
        language: AppLanguage,
        reports: List<AdminReport>,
        transactions: List<FinancialTransaction>,
        books: List<LibraryBookRecord>,
        draftReportTitle: String = "",
        draftReportSummary: String = ""
    ): String {
        val cleanQuery = SecurityRedactor.redact(userQuery, 2500)
        val langLabel = if (language == AppLanguage.BENGALI) "Bengali (বাংলা)" else "English"
        val latestReport = reports.firstOrNull()
        val totalIncome = transactions.filter { it.txType == TransactionType.INCOME.name }.sumOf { it.amountPaisa } / 100.0
        val totalExpense = transactions.filter { it.txType == TransactionType.EXPENDITURE.name }.sumOf { it.amountPaisa } / 100.0
        val bookSummary = LibraryInventoryEngine.computeSummary(books)

        val analyticsSummary = Phase9AdminAnalyticsEngine.buildAggregateAnalytics(
            granularity = AnalyticsGranularity.MONTHLY,
            startDate = "2000-01-01",
            endDate = "2099-12-31",
            documents = emptyList(),
            reports = reports,
            meetings = emptyList(),
            activities = emptyList(),
            transactions = transactions
        )
        val latestQc = latestReport?.let { ReportQualityControlEngine.evaluate(it, reports, language) }

        val missingChecks = buildList {
            if (draftReportTitle.isNotBlank() && draftReportTitle.length < 4) add("Draft report title is very short")
            if (draftReportTitle.isNotBlank() && draftReportSummary.isBlank()) add("Draft report summary/notes field is empty")
            latestQc?.blockingErrors?.forEach { add("Quality Error: $it") }
            latestQc?.warnings?.forEach { add("Quality Warning: $it") }
            latestReport?.let { r ->
                if (r.generalSummary.isBlank()) add("Latest report (${r.refNumber}) generalSummary is empty")
                if (r.periodLabel.isBlank()) add("Latest report (${r.refNumber}) periodLabel is missing")
            }
        }

        return buildString {
            appendLine("Assistant Mode: ${mode.name} (${mode.labelEn})")
            appendLine("Preferred Output Language: $langLabel")
            appendLine("Aggregated Non-Identifying Workspace Metrics (PII Redacted):")
            appendLine("- Reports count: ${reports.size}, Approved: ${analyticsSummary.approvedReportsCount} (${analyticsSummary.approvalRatePercent}%), Pending review: ${analyticsSummary.pendingReportsCount}, Returned/Revisions: ${analyticsSummary.returnedReportsCount}/${analyticsSummary.revisionCount} (${analyticsSummary.revisionRatePercent}%)")
            appendLine("- Report Quality & Completeness Averages: Avg Completeness=${analyticsSummary.avgCompletenessPercent}%, Avg Quality Score=${analyticsSummary.avgQualityScorePercent}%")
            appendLine("- Ledger totals: Income=BDT $totalIncome, Expenditure=BDT $totalExpense, Net=BDT ${totalIncome - totalExpense}")
            appendLine("- Library inventory: Titles=${bookSummary.totalTitles}, Total=${bookSummary.totalCopies}, Available=${bookSummary.availableCopies}, Issued=${bookSummary.issuedCopies}, Damaged/Missing=${bookSummary.damagedOrMissingCopies}")
            latestReport?.let { r ->
                appendLine("- Latest Report Ref=${SecurityRedactor.redact(r.refNumber, 40)}, Period=${r.periodLabel}, Status=${r.status}, Quality=${latestQc?.qualityScore ?: 0}%, Completeness=${latestQc?.completenessPercent ?: 0}%, Meetings=${r.meetingsCount}, Activities=${r.activitiesCompleted}/${r.activitiesTarget}, Edu=${r.eduAchieved}/${r.eduTarget}")
                if (r.generalSummary.isNotBlank()) {
                    appendLine("- Latest Summary Excerpt: ${SecurityRedactor.redact(r.generalSummary, 400)}")
                }
            }
            if (draftReportTitle.isNotBlank() || draftReportSummary.isNotBlank()) {
                appendLine("- Active Draft Excerpt: Title='${SecurityRedactor.redact(draftReportTitle, 120)}', Body='${SecurityRedactor.redact(draftReportSummary, 500)}'")
            }
            if (missingChecks.isNotEmpty()) {
                appendLine("- Quality Control & Form Alerts: ${missingChecks.distinct().joinToString("; ")}")
            }
            appendLine("User Request:")
            appendLine(cleanQuery)
        }
    }

    fun inspectFormCompleteness(
        title: String,
        periodLabel: String,
        summary: String,
        incomeRows: List<ReportIncomeRow>,
        expenseRows: List<ReportExpenseRow>,
        language: AppLanguage
    ): List<String> {
        val bn = language == AppLanguage.BENGALI
        val issues = mutableListOf<String>()
        if (title.trim().length < 3) {
            issues += if (bn) "রিপোর্টের শিরোনাম অসম্পূর্ণ (ন্যূনতম ৩ অক্ষর দিন)।" else "Report title is missing or too short."
        }
        if (periodLabel.trim().isEmpty()) {
            issues += if (bn) "সময়কাল (যেমন 2026-12) উল্লেখ করা হয়নি।" else "Reporting period label (e.g. 2026-12) is missing."
        }
        if (summary.trim().length < 15) {
            issues += if (bn) "সাধারণ সারসংক্ষেপ খুব সংক্ষিপ্ত বা খালি—মূল অর্জন যোগ করুন।" else "General summary is empty or too brief."
        }
        val fin = FinancialReportValidationEngine.validate(0L, incomeRows, expenseRows, 0L, 0L, language)
        issues.addAll(fin.errors)
        issues.addAll(fin.warnings)
        return issues
    }

    fun extractSuggestedDraft(aiText: String): String {
        val start = aiText.indexOf("[SUGGESTED_DRAFT]")
        val end = aiText.indexOf("[/SUGGESTED_DRAFT]")
        if (start >= 0 && end > start + 17) {
            return aiText.substring(start + 17, end).trim()
        }
        return ""
    }
}
