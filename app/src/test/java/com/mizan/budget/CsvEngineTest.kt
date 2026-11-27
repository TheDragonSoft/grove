package com.mizan.budget

import com.mizan.budget.data.BudgetCycle
import com.mizan.budget.data.csv.CsvEngine
import com.mizan.budget.data.csv.CsvFileKind
import com.mizan.budget.data.csv.ParsedBudgetCategory
import com.mizan.budget.data.local.PocketGroup
import com.mizan.budget.data.local.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.LocalDate

class CsvEngineTest {

    @Test
    fun parsesUtf16BeIvyWalletCsvCorrectly() {
        val sample = """
            Date,Title,Category,Account,Amount,Currency,Type,Transfer Amount,Transfer Currency,To Account,Receive Amount,Receive Currency,Description,Due Date,ID
            2026-11-18T08:52:42.074,,Groceries,Bank,247.00,EGP,EXPENSE,,,,,,,,214dab66-7b8e-492e-8b10-13e0b96b7e1a
            2026-11-10T13:10:26.743,Ai,Bills & Fees,Bank,300.00,EGP,EXPENSE,,,,,,,,4dddc685-f5d0-4049-9d6b-1c894bdd4927
            2026-10-30T03:14:37.75,,Groceries,Cash,225.00,EGP,EXPENSE,,,,,,,,d90bdb0a-0e17-4834-9ad8-27069470fb8d
        """.trimIndent()

        val bom = byteArrayOf(0xFE.toByte(), 0xFF.toByte())
        val bytes = bom + sample.toByteArray(StandardCharsets.UTF_16BE)

        val result = CsvEngine.parseCsvBytes(bytes)
        assertEquals("Ivy Wallet CSV", result.formatDetected)
        assertEquals(3, result.transactions.size)
        assertEquals(0, result.skippedRows)
        assertEquals(772.0, result.transactions.sumOf { it.amount }, 0.01)
        assertEquals("Groceries", result.transactions[0].categoryName)
        assertEquals("Ai", result.transactions[1].title)
        assertEquals("Cash", result.transactions[2].accountName)
        assertEquals(TxType.EXPENSE, result.transactions[0].type)
    }

    @Test
    fun parsesYnabBudgetCsvCorrectly() {
        val sample = """
            Date,Payee,Category,Account,Memo,Outflow,Inflow
            2026-11-01,Salary,Income,Bank,Payday,,17000.00
            2026-11-02,Abo mazen,Dates,Telda,Dinner,302.00,
        """.trimIndent()

        val result = CsvEngine.parseCsvBytes(sample.toByteArray(StandardCharsets.UTF_8))
        assertEquals("Budget App (YNAB/Actual) CSV", result.formatDetected)
        assertEquals(2, result.transactions.size)
        assertEquals(TxType.INCOME, result.transactions[0].type)
        assertEquals(17000.0, result.transactions[0].amount, 0.01)
        assertEquals(TxType.EXPENSE, result.transactions[1].type)
        assertEquals(302.0, result.transactions[1].amount, 0.01)
    }

    @Test
    fun parsesRealDownloadsIvyReportIfPresent() {
        val realFile = File("C:\\Users\\ANXOMXR\\Downloads\\IvyWalletReport-20261118-1727.csv")
        if (realFile.exists()) {
            val res = CsvEngine.parseAnyCsvBytes(realFile.readBytes())
            assertEquals(CsvFileKind.TRANSACTIONS, res.kind)
            assertEquals(70, res.transactions.size)
            assertEquals(9391.0, res.transactions.sumOf { it.amount }, 0.01)
            assertTrue(res.transactions.all { it.currency == "EGP" })
        }
    }

    @Test
    fun parsesReal17kBudgetPlanCsv() {
        val planFile = File("C:\\Users\\ANXOMXR\\.gemini\\antigravity\\scratch\\ivy-wallet-analysis\\final_17k_budget_plan.csv")
        if (planFile.exists()) {
            val res = CsvEngine.parseAnyCsvBytes(planFile.readBytes())
            assertEquals(CsvFileKind.BUDGET_PLAN, res.kind)
            val plan = res.budgetPlan
            assertNotNull(plan)
            assertEquals(17000.0, plan!!.monthlyIncome!!, 0.01)
            assertEquals(6000.0, plan.rentAmount!!, 0.01)
            assertEquals(2000.0, plan.savingsGoal!!, 0.01)
            assertEquals(9, plan.categories.size)
            val byName = plan.categories.associateBy { it.categoryName }
            assertEquals(2950.0, byName["Groceries"]!!.monthlyBudget, 0.01)
            assertEquals(500.0, byName["Pets"]!!.monthlyBudget, 0.01)
            assertEquals(2000.0, byName["Dates"]!!.monthlyBudget, 0.01)
        }
    }

    @Test
    fun parsesRealOptionAGroceryPlanCsvWithCoreDeduplication() {
        val grocFile = File("C:\\Users\\ANXOMXR\\.gemini\\antigravity\\scratch\\ivy-wallet-analysis\\option_a_4week_shopping_trips.csv")
        if (grocFile.exists()) {
            val res = CsvEngine.parseAnyCsvBytes(grocFile.readBytes())
            assertEquals(CsvFileKind.GROCERY_PLAN, res.kind)
            val core = res.groceryItems.filter { it.weekNumber == 0 }
            val rotations = res.groceryItems.filter { it.weekNumber in 1..4 }
            assertEquals(8, core.size)
            assertEquals(18, rotations.size)
            assertEquals(487.88, core.sumOf { it.unitPrice }, 0.01)
            val grandMonth = core.sumOf { it.unitPrice } * 4 + rotations.sumOf { it.unitPrice }
            assertEquals(2912.86, grandMonth, 0.01)
        }
    }

    @Test
    fun roundTripExportAndImportBudgetPlan() {
        val bytes = CsvEngine.exportBudgetPlanCsv(
            monthlyIncome = 17000.0,
            categories = listOf(
                ParsedBudgetCategory(PocketGroup.POCKET_1, "Rent", 6000.0, ""),
                ParsedBudgetCategory(PocketGroup.POCKET_1, "Savings", 2000.0, ""),
                ParsedBudgetCategory(PocketGroup.POCKET_3, "Groceries", 2950.0, "")
            )
        )
        val parsed = CsvEngine.parseAnyCsvBytes(bytes)
        assertEquals(CsvFileKind.BUDGET_PLAN, parsed.kind)
        assertEquals(17000.0, parsed.budgetPlan!!.monthlyIncome!!, 0.01)
        assertEquals(3, parsed.budgetPlan!!.categories.size)
    }

    @Test
    fun customMonthStartOn26thComputesExactCycles() {
        val c1 = BudgetCycle.forDate(LocalDate.of(2026, 11, 18), startDay = 26)
        assertEquals(LocalDate.of(2026, 10, 26), c1.start)
        assertEquals(LocalDate.of(2026, 11, 25), c1.endInclusive)
        assertEquals(31, c1.totalDays)

        val c2 = BudgetCycle.forDate(LocalDate.of(2026, 11, 26), startDay = 26)
        assertEquals(LocalDate.of(2026, 11, 26), c2.start)
        assertEquals(LocalDate.of(2026, 12, 25), c2.endInclusive)
        assertEquals(30, c2.totalDays)

        val prev = c2.shift(-1, startDay = 26)
        assertEquals(c1, prev)
    }
}
