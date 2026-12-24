package com.paisaflow.app.ui.insights

import androidx.lifecycle.SavedStateHandle
import com.paisaflow.app.data.TestClock
import com.paisaflow.app.data.inMemoryDatabase
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.domain.calculation.Totals
import com.paisaflow.app.domain.calculation.percentOf
import com.paisaflow.app.domain.calculation.totalsOf
import com.paisaflow.app.domain.model.FIRST_ACCOUNT_ID
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import com.paisaflow.app.domain.model.TransactionType.INCOME
import com.paisaflow.app.domain.model.TransferDraft
import com.paisaflow.app.domain.period.DateRange
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class InsightsViewModelTest {
    private var today = LocalDate.of(2026, 12, 24)
    private val database = inMemoryDatabase()
    private val categories = CategoryRepository(database, TestClock())
    private val transactions = TransactionRepository(database, TestClock()) { today }
    private val accounts = AccountRepository(database, TestClock())
    private val transfers = TransferRepository(database, TestClock()) { today }
    private var food = 0L
    private var rent = 0L
    private var salary = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        runBlocking {
            food = categories.add("Food", EXPENSE, "food", 1)
            rent = categories.add("Rent", EXPENSE, "rent", 1)
            salary = categories.add("Salary", INCOME, "salary", 1)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        database.close()
    }

    private fun viewModel() =
        InsightsViewModel(transactions, categories, accounts, SavedStateHandle()) { today }

    private fun InsightsViewModel.await(condition: (InsightsUiState) -> Boolean): InsightsUiState =
        runBlocking { withTimeout(5_000) { state.first { !it.isLoading && condition(it) } } }

    private fun add(amount: Long, category: Long, date: LocalDate, account: Long = FIRST_ACCOUNT_ID) =
        runBlocking {
            val type = if (category == salary) INCOME else EXPENSE
            transactions.add(TransactionDraft(amount, type, category, date, accountId = account))
        }

    private fun InsightsUiState.shares() = spending.map { it.category.name to it.paisa }

    @Test
    fun emptyLedger() {
        val state = viewModel().await { true }

        assertTrue(state.isLedgerEmpty)
        assertEquals(Totals(0, 0), state.totals)
        assertTrue(state.spending.isEmpty())
        assertEquals(InsightsPeriod.THIS_MONTH, state.period)
        assertTrue(!state.loadFailed)
    }

    @Test
    fun figuresMatchTheTransactionsOfEachPeriod() {
        add(10_000, salary, LocalDate.of(2026, 12, 1))
        add(300, food, LocalDate.of(2026, 12, 1))
        add(1_000, rent, LocalDate.of(2026, 12, 10))
        add(201, food, LocalDate.of(2026, 12, 24))
        add(700, food, LocalDate.of(2026, 11, 30))
        add(900, rent, LocalDate.of(2026, 11, 1))
        add(50, rent, LocalDate.of(2026, 10, 31))
        val viewModel = viewModel()

        val thisMonth = viewModel.await { true }
        assertEquals(Totals(10_000, 1_501), thisMonth.totals)
        assertEquals(listOf("Rent" to 1_000L, "Food" to 501L), thisMonth.shares())

        viewModel.chooseLastMonth()
        val lastMonth = viewModel.await { it.period == InsightsPeriod.LAST_MONTH }
        assertEquals(Totals(0, 1_600), lastMonth.totals)
        assertEquals(listOf("Rent" to 900L, "Food" to 700L), lastMonth.shares())

        // Both ends count, whichever is given first.
        viewModel.chooseDates(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 10, 31))
        val custom = viewModel.await { it.period == InsightsPeriod.CUSTOM }
        assertEquals(DateRange.inclusive(LocalDate.of(2026, 10, 31), LocalDate.of(2026, 12, 1)), custom.range)
        val all = runBlocking { transactions.observeAll().first() }
        assertEquals(totalsOf(all, custom.range), custom.totals)
        assertEquals(custom.totals.expensePaisa, custom.spending.sumOf { it.paisa })
    }

    @Test
    fun transfersAndLeftOutAccountsAreNotCounted() {
        val savings = runBlocking { accounts.add("Savings", "savings", 1, excludeFromTotals = true) }
        add(10_000, salary, today)
        add(500, food, today)
        add(4_000, salary, today, savings)
        add(800, rent, today, savings)
        runBlocking {
            transfers.add(TransferDraft(2_000, FIRST_ACCOUNT_ID, savings, today))
        }

        val state = viewModel().await { true }

        assertEquals(Totals(10_000, 500), state.totals)
        assertEquals(listOf("Food" to 500L), state.shares())
        assertTrue(state.someLeftOut)
    }

    @Test
    fun editsAndArchivedCategoriesStayCorrect() {
        val id = add(500, food, today)
        val viewModel = viewModel()
        viewModel.await { it.totals.expensePaisa == 500L }

        runBlocking {
            categories.remove(food)
            transactions.edit(id, TransactionDraft(900, EXPENSE, food, today))
        }

        val state = viewModel.await { it.totals.expensePaisa == 900L }
        assertEquals(listOf("Food" to 900L), state.shares())
    }

    @Test
    fun aNewMonthIsPickedUpOnReturn() {
        add(500, food, today)
        val viewModel = viewModel()
        viewModel.await { it.totals.expensePaisa == 500L }

        today = LocalDate.of(2027, 1, 1)
        viewModel.refreshDate()

        val state = viewModel.await { it.range.start == today }
        assertEquals(Totals(0, 0), state.totals)
        assertTrue(!state.isLedgerEmpty)
    }

    @Test
    fun percentagesRoundToWholeNumbers() {
        assertEquals(33, percentOf(1, 3))
        assertEquals(67, percentOf(2, 3))
        assertEquals(1, percentOf(1, 200))
        assertEquals(0, percentOf(1, 1_000))
        assertEquals(0, percentOf(0, 0))
    }
}
