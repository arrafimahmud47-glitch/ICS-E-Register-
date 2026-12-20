package com.example

import com.example.data.model.AppLanguage
import com.example.data.model.CustomRegisterTemplate
import com.example.data.model.DashboardSearchKind
import com.example.data.model.DashboardSearchResult
import com.example.data.model.DashboardSearchUtils
import com.example.data.model.FinancialTransaction
import com.example.data.model.NotebookDesignConfig
import com.example.data.model.NotebookDesignPreset
import com.example.data.model.NotebookPageStyle
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.print.PrintTemplateType
import com.example.ui.i18n.BilingualStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `financial balance formula calculates opening plus income minus expenditure`() {
        val openingBalancePaisa = 100_000L // 1000.00 BDT
        val transactions = listOf(
            FinancialTransaction(txType = TransactionType.INCOME.name, amountPaisa = 250_000L),
            FinancialTransaction(txType = TransactionType.EXPENDITURE.name, amountPaisa = 75_000L)
        )
        val totalIncome = transactions.filter { it.typeEnum() == TransactionType.INCOME }.sumOf { it.amountPaisa }
        val totalExpense = transactions.filter { it.typeEnum() == TransactionType.EXPENDITURE }.sumOf { it.amountPaisa }
        val currentBalance = openingBalancePaisa + totalIncome - totalExpense
        assertEquals(275_000L, currentBalance)
        assertEquals("৳ ২,৭৫০.০০", BilingualStrings.formatBdt(currentBalance, AppLanguage.BENGALI))
    }

    @Test
    fun `rbac permissions enforce least privilege`() {
        assertTrue(UserRole.ADMIN.canEdit())
        assertTrue(UserRole.ADMIN.canManageSettings())
        assertTrue(UserRole.EDITOR.canEdit())
        assertFalse(UserRole.EDITOR.canManageSettings())
        assertFalse(UserRole.VIEWER.canEdit())
        assertFalse(UserRole.VIEWER.canManageSettings())
    }

    @Test
    fun `notebook design center includes all 8 free presets and 3 page styles`() {
        assertEquals(8, NotebookDesignPreset.entries.size)
        assertEquals(3, NotebookPageStyle.entries.size)
        assertEquals(13, PrintTemplateType.entries.size)

        val design = NotebookDesignConfig(
            presetKey = NotebookDesignPreset.MODERN_GOLD.name,
            coverTitle = "Annual Ledger",
            fontSizePt = 25L, // exceeds max -> clamped to 18L
            marginPt = 8L // below min -> clamped to 16L
        )
        val map = design.toCreateMap("uid_1")
        assertFalse(map.containsKey("id"))
        assertEquals(18L, map["fontSizePt"])
        assertEquals(16L, map["marginPt"])

        val tplMap = CustomRegisterTemplate(
            baseTemplateType = PrintTemplateType.CASHBOOK.name,
            name = "Custom Cashbook",
            paperSize = "A5",
            orientation = "LANDSCAPE"
        ).toCreateMap("uid_1")
        assertFalse(tplMap.containsKey("id"))
        assertEquals("A5", tplMap["paperSize"])
        assertEquals("LANDSCAPE", tplMap["orientation"])
    }

    @Test
    fun `dashboard search builds distinct case variants and deduplicates sorted results`() {
        assertTrue(DashboardSearchUtils.buildQueryVariants("   ").isEmpty())
        assertEquals(
            listOf("budget report", "Budget Report"),
            DashboardSearchUtils.buildQueryVariants("  budget report ")
        )
        assertEquals(
            listOf("সভা"),
            DashboardSearchUtils.buildQueryVariants("সভা")
        )

        val duplicatesAndMixed = listOf(
            DashboardSearchResult("1", "General Operations", "Finance", "2026-12-01", DashboardSearchKind.ACTIVITY, "activities"),
            DashboardSearchResult("2", "Monthly Finance Sheet", "Finance", "2026-12-02", DashboardSearchKind.NOTEBOOK, "notes"),
            DashboardSearchResult("2", "Monthly Finance Sheet", "Finance", "2026-12-02", DashboardSearchKind.NOTEBOOK, "notes"),
            DashboardSearchResult("3", "Finance Committee Note", "Admin", "2026-12-03", DashboardSearchKind.NOTEBOOK, "notes")
        )
        val sorted = DashboardSearchUtils.sortAndDeduplicate("finance", duplicatesAndMixed)
        assertEquals(3, sorted.size)
        assertEquals("3", sorted[0].id)
        assertEquals("1", sorted[1].id)
        assertEquals("2", sorted[2].id)
    }
}
