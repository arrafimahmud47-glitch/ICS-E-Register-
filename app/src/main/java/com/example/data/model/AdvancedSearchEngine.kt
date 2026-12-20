package com.example.data.model

import java.util.Locale

data class AdvancedSearchFilter(
    val query: String = "",
    val exactDate: String = "",
    val month: String = "",
    val year: String = "",
    val category: String = "",
    val workspaceId: String = "",
    val languageCode: String = "",
    val approvalStatus: String = ""
)

enum class SearchHitModule(val labelBn: String, val labelEn: String) {
    DOCUMENT("নথি আর্কাইভ", "Document Center"),
    ADMIN_REPORT("প্রশাসনিক প্রতিবেদন", "Administrative Report"),
    CUSTOM_REGISTER("কাস্টম রেজিস্টার", "Custom Register"),
    MEETING("সভা রেজিস্টার", "Meeting Register"),
    FINANCE("আর্থিক রেজিস্টার", "Financial Register"),
    NOTEBOOK("নোটবুক", "Digital Notebook"),
    ACTIVITY("কার্যক্রম", "Activity Register"),
    DECISION("সিদ্ধান্ত ও কাজ", "Decisions & Tasks"),
    LIBRARY("পাঠাগার ও বই তালিকা", "Library Inventory");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn
}

data class AdvancedSearchHit(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val refNumber: String,
    val dateLabel: String,
    val periodLabel: String,
    val workspaceId: String,
    val languageCode: String,
    val approvalStatus: String,
    val module: SearchHitModule,
    val relevanceScore: Int
)

object AdvancedSearchEngine {
    fun searchAuthorized(
        filter: AdvancedSearchFilter,
        authorizedWorkspaceIds: Set<String>,
        reports: List<AdminReport>,
        documents: List<ArchiveDocument>,
        customRegisters: List<CustomRegisterSchema>,
        meetings: List<MeetingRecord>,
        transactions: List<FinancialTransaction>,
        notes: List<NoteRecord>,
        activities: List<ActivityRecord>,
        decisions: List<DecisionTask>,
        libraryBooks: List<LibraryBookRecord> = emptyList()
    ): List<AdvancedSearchHit> {
        val q = filter.query.trim().lowercase(Locale.getDefault())
        val hits = mutableListOf<AdvancedSearchHit>()

        fun isWorkspaceAuthorized(wsId: String): Boolean {
            if (authorizedWorkspaceIds.isEmpty()) return true
            val normalized = wsId.ifBlank { "default" }
            return normalized in authorizedWorkspaceIds || normalized == "default"
        }

        fun passesFilters(
            title: String,
            desc: String,
            category: String,
            ref: String,
            date: String,
            period: String,
            wsId: String,
            lang: String,
            status: String
        ): Int? {
            if (!isWorkspaceAuthorized(wsId)) return null
            if (filter.exactDate.isNotBlank() && date != filter.exactDate.trim()) return null
            if (filter.month.isNotBlank()) {
                val m = filter.month.trim()
                if (!date.contains(m, ignoreCase = true) && !period.contains(m, ignoreCase = true)) return null
            }
            if (filter.year.isNotBlank()) {
                val y = filter.year.trim()
                if (!date.startsWith(y) && !period.contains(y)) return null
            }
            if (filter.category.isNotBlank()) {
                val targetCat = filter.category.trim()
                val matchedCatEnum = DocumentCategory.entries.firstOrNull {
                    it.name.equals(targetCat, ignoreCase = true) ||
                        it.key.equals(targetCat, ignoreCase = true) ||
                        it.labelBn.equals(targetCat, ignoreCase = true) ||
                        it.labelEn.equals(targetCat, ignoreCase = true)
                }
                val catMatches = category.equals(targetCat, ignoreCase = true) ||
                    (matchedCatEnum != null && (
                        category.equals(matchedCatEnum.key, ignoreCase = true) ||
                            category.equals(matchedCatEnum.name, ignoreCase = true) ||
                            category.equals(matchedCatEnum.labelBn, ignoreCase = true) ||
                            category.equals(matchedCatEnum.labelEn, ignoreCase = true)
                        ))
                if (!catMatches) return null
            }
            if (filter.workspaceId.isNotBlank() && wsId != filter.workspaceId.trim()) return null
            if (filter.languageCode.isNotBlank() && !lang.equals(filter.languageCode.trim(), ignoreCase = true)) return null
            if (filter.approvalStatus.isNotBlank() && !status.equals(filter.approvalStatus.trim(), ignoreCase = true)) return null

            if (q.isEmpty()) return 5
            val tLow = title.lowercase(Locale.getDefault())
            val dLow = desc.lowercase(Locale.getDefault())
            val cLow = category.lowercase(Locale.getDefault())
            val rLow = ref.lowercase(Locale.getDefault())
            val pLow = period.lowercase(Locale.getDefault())
            return when {
                tLow.startsWith(q) || rLow.equals(q, ignoreCase = true) -> 100
                tLow.contains(q) -> 80
                rLow.contains(q) || pLow.contains(q) -> 70
                cLow.contains(q) -> 60
                dLow.contains(q) -> 40
                else -> null
            }
        }

        documents.forEach { d ->
            passesFilters(
                title = d.title,
                desc = d.description,
                category = d.category,
                ref = d.refNumber,
                date = d.uploadDate,
                period = d.uploadDate.take(7),
                wsId = d.workspaceId,
                lang = d.languageCode,
                status = d.approvalStatus
            )?.let { score ->
                hits += AdvancedSearchHit(
                    id = d.id,
                    title = d.title,
                    description = d.description.ifBlank { "${d.fileType} • ${d.category}" },
                    category = d.category,
                    refNumber = d.refNumber,
                    dateLabel = d.uploadDate,
                    periodLabel = d.uploadDate.take(7),
                    workspaceId = d.workspaceId,
                    languageCode = d.languageCode,
                    approvalStatus = d.approvalStatus,
                    module = SearchHitModule.DOCUMENT,
                    relevanceScore = score
                )
            }
        }

        reports.forEach { r ->
            passesFilters(
                title = r.title,
                desc = "${r.generalSummary} ${r.reviewerComments}",
                category = r.reportLevel,
                ref = r.refNumber,
                date = r.startDate,
                period = r.periodLabel,
                wsId = r.workspaceId,
                lang = "bilingual",
                status = r.status
            )?.let { score ->
                hits += AdvancedSearchHit(
                    id = r.id,
                    title = r.title,
                    description = r.generalSummary.ifBlank { "${r.workspaceName} (${r.periodLabel})" },
                    category = r.reportLevel,
                    refNumber = r.refNumber,
                    dateLabel = r.startDate,
                    periodLabel = r.periodLabel,
                    workspaceId = r.workspaceId,
                    languageCode = "bilingual",
                    approvalStatus = r.status,
                    module = SearchHitModule.ADMIN_REPORT,
                    relevanceScore = score
                )
            }
        }

        customRegisters.forEach { reg ->
            passesFilters(
                title = reg.name,
                desc = reg.description,
                category = reg.category,
                ref = "REG-${reg.id.take(6)}",
                date = "",
                period = "",
                wsId = reg.workspaceId,
                lang = "bilingual",
                status = if (reg.archived) "ARCHIVED" else "APPROVED"
            )?.let { score ->
                hits += AdvancedSearchHit(
                    id = reg.id,
                    title = reg.name,
                    description = reg.description.ifBlank { "${reg.columns.size} cols • ${reg.rows.size} rows" },
                    category = reg.category,
                    refNumber = reg.id.take(8),
                    dateLabel = "",
                    periodLabel = "",
                    workspaceId = reg.workspaceId,
                    languageCode = "bilingual",
                    approvalStatus = if (reg.archived) "ARCHIVED" else "APPROVED",
                    module = SearchHitModule.CUSTOM_REGISTER,
                    relevanceScore = score
                )
            }
        }

        meetings.forEach { m ->
            passesFilters(
                title = m.title,
                desc = "${m.agenda} ${m.decisions}",
                category = m.category,
                ref = m.refNumber,
                date = m.meetingDate,
                period = m.meetingDate.take(7),
                wsId = m.workspaceId,
                lang = "bilingual",
                status = if (m.archived) "ARCHIVED" else "APPROVED"
            )?.let { score ->
                hits += AdvancedSearchHit(
                    id = m.id,
                    title = m.title,
                    description = m.agenda.ifBlank { m.location },
                    category = m.category,
                    refNumber = m.refNumber,
                    dateLabel = m.meetingDate,
                    periodLabel = m.meetingDate.take(7),
                    workspaceId = m.workspaceId,
                    languageCode = "bilingual",
                    approvalStatus = if (m.archived) "ARCHIVED" else "APPROVED",
                    module = SearchHitModule.MEETING,
                    relevanceScore = score
                )
            }
        }

        transactions.forEach { tx ->
            passesFilters(
                title = "${tx.category} (${tx.reference})",
                desc = tx.description,
                category = tx.category,
                ref = tx.reference,
                date = tx.txDate,
                period = tx.txDate.take(7),
                wsId = "default",
                lang = "bilingual",
                status = "APPROVED"
            )?.let { score ->
                hits += AdvancedSearchHit(
                    id = tx.id,
                    title = "${tx.category} (${tx.txType})",
                    description = tx.description.ifBlank { tx.receiptName },
                    category = tx.category,
                    refNumber = tx.reference,
                    dateLabel = tx.txDate,
                    periodLabel = tx.txDate.take(7),
                    workspaceId = "default",
                    languageCode = "bilingual",
                    approvalStatus = "APPROVED",
                    module = SearchHitModule.FINANCE,
                    relevanceScore = score
                )
            }
        }

        notes.forEach { n ->
            passesFilters(
                title = n.title,
                desc = n.content,
                category = n.category,
                ref = n.templateName,
                date = n.dateLabel,
                period = n.dateLabel.take(7),
                wsId = "default",
                lang = "bilingual",
                status = if (n.archived) "ARCHIVED" else "DRAFT"
            )?.let { score ->
                hits += AdvancedSearchHit(
                    id = n.id,
                    title = n.title,
                    description = n.content.take(120),
                    category = n.category,
                    refNumber = n.templateName,
                    dateLabel = n.dateLabel,
                    periodLabel = n.dateLabel.take(7),
                    workspaceId = "default",
                    languageCode = "bilingual",
                    approvalStatus = if (n.archived) "ARCHIVED" else "DRAFT",
                    module = SearchHitModule.NOTEBOOK,
                    relevanceScore = score
                )
            }
        }

        activities.forEach { a ->
            passesFilters(
                title = a.title,
                desc = a.description,
                category = a.category,
                ref = a.budgetRef.ifBlank { a.relatedDocs },
                date = a.activityDate,
                period = a.activityDate.take(7),
                wsId = a.workspaceId,
                lang = "bilingual",
                status = a.status
            )?.let { score ->
                hits += AdvancedSearchHit(
                    id = a.id,
                    title = a.title,
                    description = a.description.take(120),
                    category = a.category,
                    refNumber = a.budgetRef,
                    dateLabel = a.activityDate,
                    periodLabel = a.activityDate.take(7),
                    workspaceId = a.workspaceId,
                    languageCode = "bilingual",
                    approvalStatus = a.status,
                    module = SearchHitModule.ACTIVITY,
                    relevanceScore = score
                )
            }
        }

        decisions.forEach { dec ->
            passesFilters(
                title = dec.title,
                desc = dec.description,
                category = dec.responsibleRole,
                ref = dec.refNumber,
                date = dec.decisionDate,
                period = dec.decisionDate.take(7),
                wsId = "default",
                lang = "bilingual",
                status = dec.status
            )?.let { score ->
                hits += AdvancedSearchHit(
                    id = dec.id,
                    title = dec.title,
                    description = dec.description.take(120),
                    category = dec.responsibleRole,
                    refNumber = dec.refNumber,
                    dateLabel = dec.decisionDate,
                    periodLabel = dec.decisionDate.take(7),
                    workspaceId = "default",
                    languageCode = "bilingual",
                    approvalStatus = dec.status,
                    module = SearchHitModule.DECISION,
                    relevanceScore = score
                )
            }
        }

        libraryBooks.forEach { bk ->
            passesFilters(
                title = bk.title,
                desc = "${bk.notes} Total:${bk.totalCopies} Avail:${bk.availableCopies}",
                category = bk.category,
                ref = bk.refCode,
                date = "",
                period = "",
                wsId = bk.workspaceId,
                lang = "bilingual",
                status = if (bk.archived) "ARCHIVED" else "APPROVED"
            )?.let { score ->
                hits += AdvancedSearchHit(
                    id = bk.id,
                    title = bk.title,
                    description = "${bk.refCode} • Avail ${bk.availableCopies}/${bk.totalCopies}",
                    category = bk.category,
                    refNumber = bk.refCode,
                    dateLabel = "",
                    periodLabel = "",
                    workspaceId = bk.workspaceId,
                    languageCode = "bilingual",
                    approvalStatus = if (bk.archived) "ARCHIVED" else "APPROVED",
                    module = SearchHitModule.LIBRARY,
                    relevanceScore = score
                )
            }
        }

        return hits.sortedWith(
            compareByDescending<AdvancedSearchHit> { it.relevanceScore }
                .thenByDescending { it.dateLabel }
                .thenBy { it.title }
        )
    }

    fun suggestionsFor(
        documents: List<ArchiveDocument>,
        reports: List<AdminReport>,
        language: AppLanguage
    ): List<String> {
        val dynamic = (documents.map { it.refNumber } + reports.map { it.periodLabel } + documents.map { it.category })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(5)
        val defaults = if (language == AppLanguage.BENGALI) {
            listOf("মাসিক প্রতিবেদন", "ক্যাশবুক", "সভার কার্যবিবরণী", "২০২৬-১২", "APPROVED")
        } else {
            listOf("Monthly Report", "Financial Documents", "Meeting Documents", "APPROVED", "PDF Reports")
        }
        return (dynamic + defaults).distinct().take(8)
    }
}
