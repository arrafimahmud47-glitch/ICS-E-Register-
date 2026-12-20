package com.example.data.model

import com.example.security.SecurityRedactor
import java.util.Locale

data class ReportQualityReport(
    val qualityScore: Int,
    val completenessPercent: Int,
    val passedRequired: Boolean,
    val blockingErrors: List<String>,
    val warnings: List<String>,
    val missingSections: List<String>,
    val duplicateConflictRef: String? = null,
    val isReadyForSubmission: Boolean = blockingErrors.isEmpty() && duplicateConflictRef == null
)

object ReportQualityControlEngine {

    fun evaluate(
        candidate: AdminReport,
        existingReports: List<AdminReport> = emptyList(),
        language: AppLanguage = AppLanguage.BENGALI
    ): ReportQualityReport {
        val bn = language == AppLanguage.BENGALI
        val blocking = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val missingSections = mutableListOf<String>()

        // 1. Required Field Validation
        if (candidate.title.trim().length < 3) {
            blocking += if (bn) "প্রতিবেদনের শিরোনাম আবশ্যক (ন্যূনতম ৩ অক্ষর)।" else "Report title is required (minimum 3 characters)."
        }
        if (candidate.refNumber.trim().length < 2) {
            blocking += if (bn) "প্রতিবেদন রেফারেন্স নম্বর আবশ্যক।" else "Report reference number is required."
        }
        if (candidate.workspaceName.trim().isBlank()) {
            blocking += if (bn) "ওয়ার্কস্পেস/ইউনিটের নাম উল্লেখ করা হয়নি।" else "Workspace/unit name is required."
        }
        if (candidate.periodLabel.trim().isBlank() &&
            (candidate.startDate.trim().isBlank() || candidate.endDate.trim().isBlank())
        ) {
            blocking += if (bn) "সময়কাল লেবেল অথবা শুরুর ও শেষ তারিখ আবশ্যক।" else "Reporting period label or start/end dates are required."
        }
        if (candidate.startDate.isNotBlank() && candidate.endDate.isNotBlank() && candidate.startDate > candidate.endDate) {
            blocking += if (bn) "শুরুর তারিখ শেষ তারিখের চেয়ে বড় হতে পারবে না।" else "Start date cannot be after end date."
        }
        if (candidate.isRevision && candidate.revisionNote.trim().length < 3) {
            blocking += if (bn) "সংশোধিত প্রতিবেদনের জন্য সংশোধনের কারণ উল্লেখ করা আবশ্যক।" else "Revision note is required when marking report as a revision."
        }

        // 2. Duplicate Period Detection
        val dup = ReportCalculations.hasDuplicatePeriodSubmission(existingReports, candidate)
        if (dup != null) {
            blocking += if (bn) {
                "ডুপ্লিকেট সময়কাল: এই ওয়ার্কস্পেস ও সময়কালে (${candidate.periodLabel}) ইতিমধ্যে ${dup.refNumber} দাখিল রয়েছে।"
            } else {
                "Duplicate period submission: ${dup.refNumber} already exists for ${candidate.periodLabel}."
            }
        }

        // 3. Financial Arithmetic & Consistency Validation
        val fin = FinancialReportValidationEngine.validate(
            previousBalancePaisa = candidate.openingBalancePaisa,
            incomeEntries = candidate.incomeEntries,
            expenseEntries = candidate.expenseEntries,
            welfareAllocationPaisa = candidate.welfareAllocationPaisa,
            travelExpensePaisa = candidate.travelExpensePaisa,
            language = language
        )
        blocking.addAll(fin.errors)
        warnings.addAll(fin.warnings)

        // 4. Cross-section Data Consistency Checks
        if (candidate.meetingsCount > 0L && candidate.totalAggregateAttendance <= 0L) {
            warnings += if (bn) {
                "সভা সংখ্যা ${candidate.meetingsCount}টি হলেও মোট উপস্থিতি ০ লেখা হয়েছে।"
            } else {
                "Meetings count is ${candidate.meetingsCount}, but aggregate attendance is 0."
            }
        }
        if (candidate.activitiesTarget > 0L && candidate.activitiesCompleted > candidate.activitiesTarget * 2L) {
            warnings += if (bn) {
                "সম্পন্ন কার্যক্রম (${candidate.activitiesCompleted}) লক্ষ্যমাত্রার (${candidate.activitiesTarget}) দ্বিগুণের বেশি — সংখ্যাটি যাচাই করুন।"
            } else {
                "Completed activities (${candidate.activitiesCompleted}) exceeds twice the target (${candidate.activitiesTarget})."
            }
        }
        if (candidate.eduTarget > 0L && candidate.eduAchieved > candidate.eduTarget * 2L) {
            warnings += if (bn) {
                "শিক্ষা অর্জন (${candidate.eduAchieved}) লক্ষ্যমাত্রার (${candidate.eduTarget}) তুলনায় অস্বাভাবিক বেশি।"
            } else {
                "Educational achievement (${candidate.eduAchieved}) markedly exceeds target (${candidate.eduTarget})."
            }
        }
        if (candidate.booksReturned > candidate.booksIssued + candidate.booksAvailable &&
            (candidate.booksIssued + candidate.booksAvailable) > 0L
        ) {
            warnings += if (bn) {
                "ফেরত আসা বইয়ের সংখ্যা (${candidate.booksReturned}) ইস্যু ও উপলব্ধ বইয়ের যোগফলের চেয়ে বেশি।"
            } else {
                "Returned books (${candidate.booksReturned}) exceeds issued + available library stock."
            }
        }
        if (candidate.travelTripsCount > 0L && candidate.travelDaysCount <= 0L) {
            warnings += if (bn) {
                "সফর সংখ্যা ${candidate.travelTripsCount}টি হলেও সফর দিবস ০ রয়েছে।"
            } else {
                "Travel trips recorded (${candidate.travelTripsCount}), but travel days is 0."
            }
        }

        // 5. Missing Information & Completeness Scoring (8 Core Checkpoints)
        var completedCheckpoints = 0
        val totalCheckpoints = 8

        if (candidate.title.trim().length >= 3 && candidate.refNumber.isNotBlank() && candidate.periodLabel.isNotBlank()) {
            completedCheckpoints += 1
        } else {
            missingSections += if (bn) "সাধারণ ও সময়কাল তথ্য" else "General & Period Metadata"
        }

        if (candidate.generalSummary.trim().length >= 15) {
            completedCheckpoints += 1
        } else {
            missingSections += if (bn) "সাধারণ সারসংক্ষেপ (ন্যূনতম ১৫ অক্ষর)" else "General Summary (15+ chars)"
            warnings += if (bn) {
                "সাধারণ সারসংক্ষেপ খালি বা অতি সংক্ষিপ্ত।"
            } else {
                "General summary is missing or very brief."
            }
        }

        if (candidate.meetingsCount > 0L || candidate.meetingHighlights.trim().length >= 8) {
            completedCheckpoints += 1
        } else {
            missingSections += if (bn) "সভা ও উপস্থিতি সারসংক্ষেপ" else "Meetings & Attendance"
        }

        if (candidate.activitiesTarget > 0L || candidate.activitiesCompleted > 0L || candidate.activityHighlights.trim().length >= 8) {
            completedCheckpoints += 1
        } else {
            missingSections += if (bn) "সাধারণ কার্যক্রম তথ্য" else "General Activities"
        }

        if (candidate.eduSessionsCount > 0L || candidate.eduAchieved > 0L || candidate.eduNotes.trim().length >= 8) {
            completedCheckpoints += 1
        } else {
            missingSections += if (bn) "শিক্ষা কর্মসূচি তথ্য" else "Educational Programs"
        }

        if (candidate.booksAvailable > 0L || candidate.booksIssued > 0L || candidate.readingResourcesCount > 0L) {
            completedCheckpoints += 1
        } else {
            missingSections += if (bn) "পাঠাগার পরিসংখ্যান" else "Library Inventory"
        }

        if (candidate.incomeEntries.isNotEmpty() || candidate.expenseEntries.isNotEmpty() || candidate.openingBalancePaisa > 0L) {
            completedCheckpoints += 1
        } else {
            missingSections += if (bn) "আর্থিক আয়-ব্যয় বিবরণী" else "Financial Income/Expense"
        }

        if (candidate.proposedActions.trim().length >= 8 || candidate.challengesFaced.trim().length >= 8 || candidate.signatureConfigs.isNotEmpty()) {
            completedCheckpoints += 1
        } else {
            missingSections += if (bn) "সমস্যা/প্রস্তাবনা বা স্বাক্ষর সেটআপ" else "Proposals/Challenges or Signatures"
        }

        val completeness = ((completedCheckpoints * 100.0) / totalCheckpoints).toInt().coerceIn(0, 100)
        val rawScore = completeness - (blocking.size * 18) - (warnings.size * 5)
        val qualityScore = rawScore.coerceIn(0, 100)

        return ReportQualityReport(
            qualityScore = qualityScore,
            completenessPercent = completeness,
            passedRequired = blocking.isEmpty(),
            blockingErrors = blocking.distinct(),
            warnings = warnings.distinct(),
            missingSections = missingSections.distinct(),
            duplicateConflictRef = dup?.refNumber,
            isReadyForSubmission = blocking.isEmpty() && dup == null
        )
    }

    fun normalizeAdministrativeText(rawText: String, language: AppLanguage): String {
        val redacted = SecurityRedactor.redact(rawText, 2000)
        val cleaned = redacted
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
        if (cleaned.isBlank()) {
            return if (language == AppLanguage.BENGALI) {
                "নির্ধারিত সময়কালে নিয়মিত প্রশাসনিক সভা আয়োজন, শিক্ষা ও পাঠাগার কার্যক্রম তদারকি এবং আর্থিক আয়-ব্যয়ের হিসাব সুষ্ঠুভাবে সম্পন্ন ও সংরক্ষণ করা হয়েছে।"
            } else {
                "During the reporting period, scheduled administrative meetings, educational and library activities, and financial ledger reconciliations were systematically completed and archived."
            }
        }
        return if (language == AppLanguage.BENGALI) {
            if (cleaned.endsWith("।") || cleaned.endsWith("!") || cleaned.endsWith("?")) cleaned else "$cleaned।"
        } else {
            val capitalized = cleaned.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
            }
            if (capitalized.endsWith(".") || capitalized.endsWith("!") || capitalized.endsWith("?")) capitalized else "$capitalized."
        }
    }

    fun buildInlinePolishPrompt(report: AdminReport, language: AppLanguage): String {
        val langName = if (language == AppLanguage.BENGALI) "Bengali" else "English"
        val safeTitle = SecurityRedactor.redact(report.title, 140)
        val safeSummary = SecurityRedactor.redact(report.generalSummary, 1000)
        val safeChallenges = SecurityRedactor.redact(report.challengesFaced, 500)
        return buildString {
            appendLine("Polish and improve spelling, clarity, grammar, and formal administrative register formatting in $langName.")
            appendLine("Keep facts unchanged; do NOT invent numbers or submit/approve anything.")
            appendLine("Output concise improved text strictly inside [SUGGESTED_DRAFT]...[/SUGGESTED_DRAFT] tags.")
            appendLine("Title: $safeTitle (${report.periodLabel})")
            appendLine("Metrics: Meetings=${report.meetingsCount}, Attendance=${report.totalAggregateAttendance}, Activities=${report.activitiesCompleted}/${report.activitiesTarget}, Edu=${report.eduAchieved}/${report.eduTarget}, Income=BDT ${report.totalIncomePaisa() / 100.0}, Expense=BDT ${report.totalExpensePaisa() / 100.0}")
            appendLine("Original Summary: ${safeSummary.ifBlank { "(empty - draft a concise neutral administrative summary based strictly on metrics above)" }}")
            if (safeChallenges.isNotBlank()) {
                appendLine("Challenges Noted: $safeChallenges")
            }
        }
    }
}
