package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ReportSignatureStatus(val labelBn: String, val labelEn: String) {
    PENDING("অপেক্ষমান", "Pending"),
    APPROVED("অনুমোদিত", "Approved"),
    REJECTED("বাতিল", "Rejected");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): ReportSignatureStatus =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class ReportSignatureEntry(
    val designationLabel: String = "",
    val authorizedSignatory: String = "",
    val signatureImageRef: String = "",
    val signedDate: String = "",
    val approvalStatus: String = ReportSignatureStatus.PENDING.name
) {
    fun statusEnum(): ReportSignatureStatus = ReportSignatureStatus.fromRaw(approvalStatus)

    fun toMap(): Map<String, Any> = mapOf(
        "designationLabel" to designationLabel.trim().ifBlank { "Authorized Signatory" }.take(80),
        "authorizedSignatory" to authorizedSignatory.trim().take(100),
        "signatureImageRef" to signatureImageRef.trim().take(2500),
        "signedDate" to signedDate.trim().take(30),
        "approvalStatus" to ReportSignatureStatus.fromRaw(approvalStatus).name
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): ReportSignatureEntry = ReportSignatureEntry(
            designationLabel = (map["designationLabel"] as? String).orEmpty(),
            authorizedSignatory = (map["authorizedSignatory"] as? String).orEmpty(),
            signatureImageRef = (map["signatureImageRef"] as? String).orEmpty(),
            signedDate = (map["signedDate"] as? String).orEmpty(),
            approvalStatus = ReportSignatureStatus.fromRaw(map["approvalStatus"] as? String).name
        )

        fun defaultEntries(language: AppLanguage): List<ReportSignatureEntry> =
            if (language == AppLanguage.BENGALI) {
                listOf(
                    ReportSignatureEntry(designationLabel = "প্রস্তুতকারীর স্বাক্ষর", approvalStatus = ReportSignatureStatus.PENDING.name),
                    ReportSignatureEntry(designationLabel = "পর্যালোচনাকারীর স্বাক্ষর", approvalStatus = ReportSignatureStatus.PENDING.name),
                    ReportSignatureEntry(designationLabel = "অনুমোদনকারীর স্বাক্ষর", approvalStatus = ReportSignatureStatus.PENDING.name)
                )
            } else {
                listOf(
                    ReportSignatureEntry(designationLabel = "Prepared By", approvalStatus = ReportSignatureStatus.PENDING.name),
                    ReportSignatureEntry(designationLabel = "Reviewed By", approvalStatus = ReportSignatureStatus.PENDING.name),
                    ReportSignatureEntry(designationLabel = "Approved By", approvalStatus = ReportSignatureStatus.PENDING.name)
                )
            }
    }
}

@Keep
@IgnoreExtraProperties
data class LibraryBookRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val refCode: String = "",
    val category: String = "General Reference",
    val totalCopies: Long = 1L,
    val availableCopies: Long = 1L,
    val issuedCopies: Long = 0L,
    val returnedCopies: Long = 0L,
    val damagedOrMissingCopies: Long = 0L,
    val notes: String = "",
    val workspaceId: String = "default",
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun accountedCopies(): Long = availableCopies + issuedCopies + damagedOrMissingCopies

    fun toCreateMap(uid: String): Map<String, Any> = mutableMapOf<String, Any>(
        "userId" to uid,
        "createdAt" to FieldValue.serverTimestamp()
    ).apply {
        putAll(toUpdateMap())
    }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().ifBlank { "Untitled Book" }.take(160),
        "refCode" to refCode.trim().ifBlank { "LIB-001" }.take(60),
        "category" to category.trim().ifBlank { "General Reference" }.take(60),
        "totalCopies" to totalCopies.coerceIn(0L, 1_000_000L),
        "availableCopies" to availableCopies.coerceIn(0L, 1_000_000L),
        "issuedCopies" to issuedCopies.coerceIn(0L, 1_000_000L),
        "returnedCopies" to returnedCopies.coerceIn(0L, 1_000_000L),
        "damagedOrMissingCopies" to damagedOrMissingCopies.coerceIn(0L, 1_000_000L),
        "notes" to notes.trim().take(2000),
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "archived" to archived,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class LibraryInventorySummary(
    val totalTitles: Int,
    val totalCopies: Long,
    val availableCopies: Long,
    val issuedCopies: Long,
    val returnedCopies: Long,
    val damagedOrMissingCopies: Long
)

object LibraryInventoryEngine {
    val defaultCategoriesBn = listOf("প্রশাসনিক ও নীতিমালা", "শিক্ষা ও রেফারেন্স", "হিসাব ও অর্থ", "সাধারণ জ্ঞান", "বিবিধ")
    val defaultCategoriesEn = listOf("Administration & Policy", "Education & Reference", "Finance & Ledger", "General Reference", "Miscellaneous")

    fun validateBookCounts(book: LibraryBookRecord): Pair<Boolean, String> {
        if (book.title.trim().isEmpty()) {
            return false to "Book title is required"
        }
        if (book.refCode.trim().isEmpty()) {
            return false to "Book reference code is required"
        }
        if (book.totalCopies < 0 || book.availableCopies < 0 || book.issuedCopies < 0 || book.returnedCopies < 0 || book.damagedOrMissingCopies < 0) {
            return false to "Book copy counts cannot be negative"
        }
        val activeSum = book.availableCopies + book.issuedCopies + book.damagedOrMissingCopies
        if (activeSum > book.totalCopies) {
            return false to "Available (${book.availableCopies}) + Issued (${book.issuedCopies}) + Damaged/Missing (${book.damagedOrMissingCopies}) exceeds Total Copies (${book.totalCopies})"
        }
        return true to ""
    }

    fun filterBooks(
        books: List<LibraryBookRecord>,
        query: String = "",
        categoryFilter: String = "ALL",
        stockFilter: String = "ALL"
    ): List<LibraryBookRecord> {
        val q = query.trim().lowercase()
        return books.filter { book ->
            val matchesQuery = q.isEmpty() ||
                book.title.lowercase().contains(q) ||
                book.refCode.lowercase().contains(q) ||
                book.category.lowercase().contains(q) ||
                book.notes.lowercase().contains(q)
            val matchesCategory = categoryFilter == "ALL" || book.category.equals(categoryFilter, ignoreCase = true)
            val matchesStock = when (stockFilter) {
                "AVAILABLE" -> book.availableCopies > 0 && !book.archived
                "ISSUED" -> book.issuedCopies > 0 && !book.archived
                "DAMAGED" -> book.damagedOrMissingCopies > 0 && !book.archived
                "ARCHIVED" -> book.archived
                else -> !book.archived
            }
            matchesQuery && matchesCategory && matchesStock
        }
    }

    fun computeSummary(books: List<LibraryBookRecord>): LibraryInventorySummary {
        val active = books.filter { !it.archived }
        return LibraryInventorySummary(
            totalTitles = active.size,
            totalCopies = active.sumOf { it.totalCopies },
            availableCopies = active.sumOf { it.availableCopies },
            issuedCopies = active.sumOf { it.issuedCopies },
            returnedCopies = active.sumOf { it.returnedCopies },
            damagedOrMissingCopies = active.sumOf { it.damagedOrMissingCopies }
        )
    }
}

data class FinancialArithmeticValidationResult(
    val previousBalancePaisa: Long,
    val totalBudgetAllocationPaisa: Long,
    val totalRowOpeningPaisa: Long,
    val totalReceivedPaisa: Long,
    val totalOutstandingPaisa: Long,
    val totalIncomePaisa: Long,
    val totalExpenditurePaisa: Long,
    val surplusOrDeficitPaisa: Long,
    val closingBalancePaisa: Long,
    val budgetVariancePaisa: Long,
    val errors: List<String>,
    val warnings: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
    val isDeficit: Boolean get() = surplusOrDeficitPaisa < 0L
}

object FinancialReportValidationEngine {
    fun validate(
        previousBalancePaisa: Long,
        incomeEntries: List<ReportIncomeRow>,
        expenseEntries: List<ReportExpenseRow>,
        welfareAllocationPaisa: Long = 0L,
        travelExpensePaisa: Long = 0L,
        language: AppLanguage = AppLanguage.ENGLISH
    ): FinancialArithmeticValidationResult {
        val bn = language == AppLanguage.BENGALI
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (previousBalancePaisa < 0L) {
            errors += if (bn) "পূর্ববর্তী জের ঋণাত্মক হতে পারবে না।" else "Previous balance cannot be negative."
        }
        if (welfareAllocationPaisa < 0L || travelExpensePaisa < 0L) {
            errors += if (bn) "কল্যাণ বা ভ্রমণ ব্যয় ঋণাত্মক হতে পারবে না।" else "Welfare or travel expenses cannot be negative."
        }

        incomeEntries.forEachIndexed { idx, row ->
            if (row.category.trim().isEmpty()) {
                errors += if (bn) "আয় সারি #${idx + 1}: খাতের নাম দিন।" else "Income row #${idx + 1}: category is required."
            }
            if (row.budgetAllocationPaisa < 0L || row.openingPaisa < 0L || row.receivedPaisa < 0L || row.outstandingPaisa < 0L) {
                errors += if (bn) "আয় সারি #${idx + 1} (${row.category}): টাকার পরিমাণ ঋণাত্মক হতে পারবে না।"
                else "Income row #${idx + 1} (${row.category}): negative BDT amount is not allowed."
            }
            if (row.budgetAllocationPaisa > 0L && (row.receivedPaisa + row.outstandingPaisa) > row.budgetAllocationPaisa) {
                warnings += if (bn) {
                    "${row.category}: প্রাপ্তি ও বকেয়ার যোগফল বাজেট বরাদ্দের চেয়ে বেশি।"
                } else {
                    "${row.category}: Received + Outstanding exceeds Budget Allocation."
                }
            }
        }

        expenseEntries.forEachIndexed { idx, row ->
            if (row.category.trim().isEmpty()) {
                errors += if (bn) "ব্যয় সারি #${idx + 1}: খাতের নাম দিন।" else "Expense row #${idx + 1}: category is required."
            }
            if (row.amountPaisa < 0L) {
                errors += if (bn) "ব্যয় সারি #${idx + 1} (${row.category}): ব্যয় ঋণাত্মক হতে পারবে না।"
                else "Expense row #${idx + 1} (${row.category}): negative expenditure is not allowed."
            }
        }

        val totalBudget = incomeEntries.sumOf { it.budgetAllocationPaisa.coerceAtLeast(0L) }
        val totalRowOpening = incomeEntries.sumOf { it.openingPaisa.coerceAtLeast(0L) }
        val totalReceived = incomeEntries.sumOf { it.receivedPaisa.coerceAtLeast(0L) }
        val totalOutstanding = incomeEntries.sumOf { it.outstandingPaisa.coerceAtLeast(0L) }
        val totalIncome = incomeEntries.sumOf { it.totalPaisa() }
        val totalExpense = expenseEntries.sumOf { it.amountPaisa.coerceAtLeast(0L) }
        val surplusOrDeficit = totalIncome - totalExpense
        val closingBalance = previousBalancePaisa + totalIncome - totalExpense

        if (closingBalance < 0L) {
            warnings += if (bn) {
                "সতর্কতা: সমাপনী জের ঘাটতিতে রয়েছে (${closingBalance / 100.0} BDT)।"
            } else {
                "Notice: Closing balance is in deficit (${closingBalance / 100.0} BDT)."
            }
        }

        return FinancialArithmeticValidationResult(
            previousBalancePaisa = previousBalancePaisa,
            totalBudgetAllocationPaisa = totalBudget,
            totalRowOpeningPaisa = totalRowOpening,
            totalReceivedPaisa = totalReceived,
            totalOutstandingPaisa = totalOutstanding,
            totalIncomePaisa = totalIncome,
            totalExpenditurePaisa = totalExpense,
            surplusOrDeficitPaisa = surplusOrDeficit,
            closingBalancePaisa = closingBalance,
            budgetVariancePaisa = totalReceived - totalBudget,
            errors = errors,
            warnings = warnings
        )
    }
}
