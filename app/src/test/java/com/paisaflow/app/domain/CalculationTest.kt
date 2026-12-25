package com.paisaflow.app.domain

import com.paisaflow.app.domain.calculation.spendingByCategory
import com.paisaflow.app.domain.calculation.spendingByMainCategory
import com.paisaflow.app.domain.calculation.BudgetStatus
import com.paisaflow.app.domain.calculation.Totals
import com.paisaflow.app.domain.calculation.budgetStatus
import com.paisaflow.app.domain.calculation.currentBalancePaisa
import com.paisaflow.app.domain.calculation.totalsOf
import com.paisaflow.app.domain.model.MAX_TRANSACTION_PAISA
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import com.paisaflow.app.domain.model.TransactionType.INCOME
import com.paisaflow.app.domain.period.DateRange
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private fun entry(type: TransactionType, paisa: Long, date: String = "2026-12-15") = Transaction(
    id = 0,
    amountPaisa = paisa,
    type = type,
    categoryId = 1,
    date = LocalDate.parse(date),
    time = null,
    note = null,
    createdAt = Instant.EPOCH,
    updatedAt = Instant.EPOCH,
)

class CalculationTest {
    private val december = YearMonth.of(2026, 12)
    private val ledger = listOf(
        entry(INCOME, 10_000, "2026-11-30"),
        entry(EXPENSE, 2_500, "2026-11-30"),
        entry(INCOME, 50_000, "2026-12-01"),
        entry(EXPENSE, 7_001, "2026-12-31"),
        entry(EXPENSE, 999, "2027-01-01"),
    )

    @Test
    fun balanceIsOpeningPlusIncomeMinusExpenses() {
        assertEquals(1_000L, currentBalancePaisa(1_000, emptyList()))
        assertEquals(1_000 + 60_000 - 10_500L, currentBalancePaisa(1_000, ledger))
        assertEquals(-400L, currentBalancePaisa(100, listOf(entry(EXPENSE, 500))))
    }

    @Test
    fun periodTotalsStopAtTheMonthBoundaries() {
        assertEquals(Totals(50_000, 7_001), totalsOf(ledger, DateRange.of(december)))
        assertEquals(42_999L, totalsOf(ledger, DateRange.of(december)).netPaisa)
        assertEquals(Totals(10_000, 2_500), totalsOf(ledger, DateRange.of(december.minusMonths(1))))
        assertEquals(Totals(0, 0), totalsOf(ledger, DateRange.of(YearMonth.of(2025, 12))))
        assertEquals(Totals(60_000, 10_500), totalsOf(ledger))
    }

    @Test
    fun largeSumsStayExact() {
        val many = List(10_000) { entry(INCOME, MAX_TRANSACTION_PAISA) }
        assertEquals(999_999_999_990_000L, totalsOf(many).incomePaisa)
    }

    @Test
    fun overflowFailsInsteadOfWrapping() {
        assertThrows(ArithmeticException::class.java) {
            currentBalancePaisa(Long.MAX_VALUE, listOf(entry(INCOME, 1)))
        }
    }

    @Test
    fun budgetCountsOnlyThatMonthsExpenses() {
        val status = budgetStatus(10_000, december, ledger)!!
        assertEquals(BudgetStatus(limitPaisa = 10_000, spentPaisa = 7_001), status)
        assertEquals(2_999L, status.remainingPaisa)
        assertEquals(70L, status.percentUsed)
        assertFalse(status.isOverBudget)
    }

    @Test
    fun budgetEdges() {
        val almost = BudgetStatus(limitPaisa = 100_000, spentPaisa = 99_999)
        assertEquals(99L, almost.percentUsed)
        assertFalse(almost.isOverBudget)

        val exact = BudgetStatus(limitPaisa = 100_000, spentPaisa = 100_000)
        assertEquals(100L, exact.percentUsed)
        assertEquals(0L, exact.remainingPaisa)
        assertFalse(exact.isOverBudget)

        val over = BudgetStatus(limitPaisa = 100_000, spentPaisa = 100_001)
        assertEquals(100L, over.percentUsed)
        assertEquals(-1L, over.remainingPaisa)
        assertTrue(over.isOverBudget)

        assertEquals(250L, BudgetStatus(limitPaisa = 100, spentPaisa = 250).percentUsed)
    }

    @Test
    fun noLimitMeansNoStatusAndAZeroLimitIsRefused() {
        assertNull(budgetStatus(null, december, ledger))
        assertThrows(IllegalArgumentException::class.java) { budgetStatus(0, december, ledger) }
    }

    @Test
    fun subcategorySpendingIsAddedToItsMainCategory() {
        val range = DateRange.of(YearMonth.of(2026, 12))
        val flat = spendingByCategory(ledger, range)
        val first = flat.first().categoryId

        val rolled = spendingByMainCategory(ledger, range) { 99L.takeIf { _ -> it == first } }

        assertEquals(flat.sumOf { it.paisa }, rolled.sumOf { it.paisa })
        val parent = rolled.single { it.categoryId == 99L }
        assertEquals(listOf(first), parent.parts.map { it.categoryId })
        assertTrue(rolled.filter { it.categoryId != 99L }.all { it.parts.isEmpty() })
    }
}
