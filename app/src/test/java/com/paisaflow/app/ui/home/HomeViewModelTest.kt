package com.paisaflow.app.ui.home

import com.paisaflow.app.R
import com.paisaflow.app.data.TestClock
import com.paisaflow.app.data.inMemoryDatabase
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.data.setFirstOpening
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.calculation.Totals
import com.paisaflow.app.domain.model.FIRST_ACCOUNT_ID
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.Transfer
import com.paisaflow.app.domain.model.TransferDraft
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import com.paisaflow.app.domain.model.TransactionType.INCOME
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
class HomeViewModelTest {
    private var today = LocalDate.of(2026, 12, 24)
    private val database = inMemoryDatabase()
    private val categories = CategoryRepository(database, TestClock())
    private val transactions = TransactionRepository(database, TestClock()) { today }
    private val accounts = AccountRepository(database, TestClock())
    private val transfers = TransferRepository(database, TestClock()) { today }
    private var food = 0L
    private var salary = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        runBlocking {
            food = categories.add("Food", EXPENSE, "food", 1)
            salary = categories.add("Salary", INCOME, "salary", 1)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        database.close()
    }

    private fun viewModel() = HomeViewModel(transactions, categories, accounts, transfers) { today }

    private fun HomeViewModel.await(condition: (HomeUiState) -> Boolean): HomeUiState = runBlocking {
        withTimeout(5_000) { state.first { !it.isLoading && condition(it) } }
    }

    private suspend fun add(amount: Long, date: LocalDate, income: Boolean = false): Long =
        transactions.add(
            if (income) TransactionDraft(amount, INCOME, salary, date)
            else TransactionDraft(amount, EXPENSE, food, date),
        )

    @Test
    fun emptyLedgerShowsOnlyTheOpeningBalance() {
        runBlocking { accounts.setFirstOpening(2_500_000) }

        val state = viewModel().await { true }

        assertEquals(2_500_000, state.balancePaisa)
        assertEquals(Totals(0, 0), state.month)
        assertTrue(state.recent.isEmpty())
        assertTrue(!state.loadFailed)
    }

    @Test
    fun balanceCoversEverythingAndTotalsCoverOnlyThisMonth() {
        runBlocking {
            accounts.setFirstOpening(1_000)
            add(50_000, LocalDate.of(2026, 11, 30), income = true)
            add(7_000, LocalDate.of(2026, 11, 30))
            add(20_000, LocalDate.of(2026, 12, 1), income = true)
            add(3_000, LocalDate.of(2026, 12, 24))
        }

        val state = viewModel().await { true }

        assertEquals(1_000 + 50_000 - 7_000 + 20_000 - 3_000L, state.balancePaisa)
        assertEquals(Totals(20_000, 3_000), state.month)
    }

    @Test
    fun listsTheNewestByDateAndFollowsEditsAndDeletes() {
        val ids = runBlocking {
            listOf(4, 1, 3, 2).map { add(it * 100L, LocalDate.of(2026, 12, it)) }
        }
        val model = viewModel()

        assertEquals(
            listOf(400L, 300L, 200L),
            model.await { true }.recent.map { it.amountPaisa },
        )

        runBlocking { transactions.delete(ids[0]) }
        val after = model.await { it.recent.first().amountPaisa == 300L }

        assertEquals(listOf(300L, 200L, 100L), after.recent.map { it.amountPaisa })
        assertEquals(-600, after.balancePaisa)
        assertEquals(Totals(0, 600), after.month)
    }

    @Test
    fun deletingFromTheListUpdatesTheFiguresAndSaysSo() {
        val id = runBlocking { add(900, today) }
        val model = viewModel()
        model.await { it.recent.size == 1 }

        model.deleter.delete(model.await { true }.recent.single { it.id == id })
        val state = model.await { it.recent.isEmpty() }

        assertEquals(0, state.balancePaisa)
        assertEquals(Totals(0, 0), state.month)
        runBlocking { withTimeout(5_000) { while (model.deleter.message == null) delay(5) } }
        assertEquals(R.string.transaction_deleted, model.deleter.message)
    }

    @Test
    fun aNewMonthStartsFromZeroAndKeepsTheBalance() {
        runBlocking { add(900, today) }
        val model = viewModel()
        model.await { it.month.expensePaisa == 900L }

        today = LocalDate.of(2027, 1, 1)
        model.refreshDate()
        val state = model.await { it.today == today }

        assertEquals(Totals(0, 0), state.month)
        assertEquals(-900, state.balancePaisa)
        assertEquals(1, state.recent.size)
    }

    @Test
    fun transfersMoveMoneyWithoutTouchingTheTotalsAndShowInRecent() {
        val bank = runBlocking {
            accounts.setFirstOpening(1_000)
            accounts.add("Bank", "bank", 1, 5_000)
        }
        runBlocking { transfers.add(TransferDraft(2_000, bank, FIRST_ACCOUNT_ID, today)) }

        val state = viewModel().await { it.recent.size == 1 }

        assertEquals(6_000, state.balancePaisa)
        assertEquals(Totals(0, 0), state.month)
        assertEquals(listOf(3_000L, 3_000L), state.accountCards.map { it.balancePaisa })
        assertTrue(state.recent.single() is Transfer)
    }

    @Test
    fun anAccountLeftOutCountsNeitherInTheBalanceNorInIncomeOrExpenses() {
        runBlocking {
            val savings = accounts.add("Savings", "savings", 1, excludeFromTotals = true)
            add(20_000, today, income = true)
            transactions.add(TransactionDraft(7_000, INCOME, salary, today, accountId = savings))
            transactions.add(TransactionDraft(1_000, EXPENSE, food, today, accountId = savings))
        }

        val state = viewModel().await { true }

        assertEquals(Totals(20_000, 0), state.month)
        assertEquals(20_000, state.balancePaisa)
        assertEquals(6_000, state.savingsPaisa)
        // Its own card still shows what is in it.
        assertEquals(listOf(20_000L, 6_000L), state.accountCards.map { it.balancePaisa })
    }
}
