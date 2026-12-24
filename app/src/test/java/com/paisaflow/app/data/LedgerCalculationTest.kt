package com.paisaflow.app.data

import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.data.repository.BudgetRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.calculation.budgetStatus
import com.paisaflow.app.domain.calculation.currentBalancePaisa
import com.paisaflow.app.domain.calculation.totalOpeningPaisa
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.period.DateRange
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The calculations on figures that come out of the real database. */
@RunWith(RobolectricTestRunner::class)
class LedgerCalculationTest {
    private lateinit var database: PaisaFlowDatabase
    private val clock = TestClock()
    private val december = YearMonth.of(2026, 12)

    @Before
    fun open() {
        database = inMemoryDatabase()
    }

    @After
    fun close() = database.close()

    @Test
    fun editsAndDeletionsFlowIntoBalanceAndBudget() = runTest {
        val categories = CategoryRepository(database, clock)
        val transactions = TransactionRepository(database, clock) { LocalDate.MAX }
        val accounts = AccountRepository(database, clock)
        val budgets = BudgetRepository(database.budgetDao(), clock)
        val salary = categories.add("Salary", TransactionType.INCOME, "work", 0)
        val food = categories.add("Food", TransactionType.EXPENSE, "food", 0)

        suspend fun balance() = currentBalancePaisa(
            totalOpeningPaisa(accounts.observeAll().first()),
            transactions.observeAll().first(),
        )

        suspend fun spentInDecember(): Long {
            val range = DateRange.of(december)
            return budgetStatus(
                budgets.observeLimitPaisa(december).first(),
                december,
                transactions.observeBetween(range.start, range.endExclusive).first(),
            )!!.spentPaisa
        }

        accounts.setFirstOpening(1_000)
        budgets.setLimitPaisa(december.minusMonths(2), 5_000)
        transactions.add(
            TransactionDraft(10_000, TransactionType.INCOME, salary, LocalDate.of(2026, 12, 1)),
        )
        val lunch = TransactionDraft(400, TransactionType.EXPENSE, food, LocalDate.of(2026, 12, 2))
        val id = transactions.add(lunch)
        assertEquals(10_600L, balance())
        assertEquals(400L, spentInDecember())

        transactions.edit(id, lunch.copy(amountPaisa = 700))
        assertEquals(10_300L, balance())
        assertEquals(700L, spentInDecember())

        transactions.edit(id, lunch.copy(date = LocalDate.of(2026, 11, 30)))
        assertEquals(10_600L, balance())
        assertEquals(0L, spentInDecember())

        transactions.delete(id)
        assertEquals(11_000L, balance())
    }
}
