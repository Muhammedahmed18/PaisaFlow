package com.paisaflow.app.ui.transactions

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import com.paisaflow.app.data.TestClock
import com.paisaflow.app.data.inMemoryDatabase
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.domain.model.FIRST_ACCOUNT_ID
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransferDraft
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import com.paisaflow.app.domain.model.TransactionType.INCOME
import com.paisaflow.app.domain.money.AmountError
import java.time.LocalDate
import java.time.LocalTime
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TransactionViewModelTest {
    private val today = LocalDate.of(2026, 12, 24)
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

    private fun editor(id: Long?, saved: SavedStateHandle = SavedStateHandle()) =
        TransactionEditorViewModel(
            transactions, categories, accounts, transfers, saved, id, { today },
        ) { LocalTime.of(13, 20, 59) }
            .also { editor -> waitUntil { editor.isReady || editor.isFinished } }

    private fun waitUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out" }
            Thread.sleep(5)
        }
    }

    private fun stored() = runBlocking { transactions.observeAll().first() }

    private fun draft(day: LocalDate = today, note: String? = null) =
        TransactionDraft(500, EXPENSE, food, day, note = note)

    @Test
    fun addsOnceWithTodayAndNowFilledIn() {
        val editor = editor(null)
        editor.amount.setTextAndPlaceCursorAtEnd("1234.5")
        editor.changeCategory(food)
        editor.changeNote("Lunch")
        editor.save()
        editor.save()
        waitUntil { editor.isFinished }
        editor.save()

        val saved = stored().single()
        assertEquals(123_450, saved.amountPaisa)
        assertEquals(today, saved.date)
        assertEquals(LocalTime.of(13, 20), saved.time)
        assertEquals("Lunch", saved.note)
        assertTrue(editor.isSaved)
    }

    @Test
    fun missingValuesShowErrorsAndKeepTheInput() {
        val editor = editor(null)
        editor.changeNote("Half done")
        editor.save()
        assertEquals(AmountError.EMPTY, editor.amountError)
        assertTrue(editor.categoryMissing)

        editor.amount.setTextAndPlaceCursorAtEnd("0")
        editor.save()
        assertEquals(AmountError.ZERO, editor.amountError)
        assertEquals("Half done", editor.note)
        assertTrue(stored().isEmpty())
        assertFalse(editor.isFinished)
    }

    @Test
    fun eachTypeKeepsItsOwnCategory() {
        val editor = editor(null)
        editor.changeCategory(food)
        editor.changeType(INCOME)
        assertNull(editor.categoryId)
        assertEquals(listOf(salary), editor.choices.map { it.id })
        editor.changeType(EXPENSE)
        assertEquals(food, editor.categoryId)
    }

    @Test
    fun editingKeepsAnArchivedCategoryButNewEntriesCannotPickIt() {
        val id = runBlocking { transactions.add(draft(note = "Old")) }
        runBlocking { categories.remove(food) }

        assertTrue(editor(null).choices.isEmpty())
        val editor = editor(id)
        assertEquals("5", editor.amount.text.toString())
        assertNull(editor.time)
        assertEquals(listOf(food), editor.choices.map { it.id })
        editor.amount.setTextAndPlaceCursorAtEnd("7")
        editor.save()
        waitUntil { editor.isFinished }

        val saved = stored().single()
        assertEquals(700, saved.amountPaisa)
        assertEquals(food, saved.categoryId)
        assertEquals("Old", saved.note)
        assertNull(saved.time)
    }

    @Test
    fun typedValuesSurviveARestart() {
        val id = runBlocking { transactions.add(draft()) }
        val editor = editor(id, SavedStateHandle(mapOf("amount" to "42", "note" to "Typed")))
        assertEquals("42", editor.amount.text.toString())
        assertEquals("Typed", editor.note)
    }

    @Test
    fun onlyRealChangesCountAsUnsavedInput() {
        val new = editor(null)
        assertFalse(new.hasUnsavedInput)
        new.changeType(INCOME)
        assertFalse(new.hasUnsavedInput)
        new.changeNote("Half done")
        assertTrue(new.hasUnsavedInput)

        val id = runBlocking { transactions.add(draft()) }
        val existing = editor(id)
        assertFalse(existing.hasUnsavedInput)
        existing.amount.setTextAndPlaceCursorAtEnd("6")
        assertTrue(existing.hasUnsavedInput)
        existing.amount.setTextAndPlaceCursorAtEnd("5")
        assertFalse(existing.hasUnsavedInput)
    }

    @Test
    fun futureDatesAreRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { transactions.add(draft(today.plusDays(1))) }
        }
        val id = runBlocking { transactions.add(draft()) }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { transactions.edit(id, draft(today.plusDays(1))) }
        }
    }

    @Test
    fun deletingRemovesItAndTheDetailsSayItIsGone() = runBlocking {
        val id = transactions.add(draft())
        val details = TransactionDetailsViewModel(transactions, categories, accounts, transfers, id)
        withTimeout(5_000) { details.state.first { it is DetailsUiState.Shown } }
        details.delete()
        waitUntil { details.isDeleted }
        assertTrue(stored().isEmpty())
        withTimeout(5_000) { details.state.first { it == DetailsUiState.Gone } }
        Unit
    }

    @Test
    fun historyGroupsByDayFiltersAndFollowsCategoryChanges() = runBlocking {
        transactions.add(draft(today, "Lunch"))
        transactions.add(draft(today.minusDays(1)))
        transactions.add(draft(today.minusMonths(1), "Old"))
        transactions.add(TransactionDraft(900, INCOME, salary, today))
        val history = HistoryViewModel(transactions, categories, accounts, transfers, SavedStateHandle()) { today }
        suspend fun next(match: (HistoryUiState) -> Boolean) =
            withTimeout(5_000) { history.state.first { !it.isLoading && match(it) } }
        fun HistoryUiState.count() = days.sumOf { it.entries.size }

        assertEquals(
            listOf(today, today.minusDays(1), today.minusMonths(1)),
            next { it.count() == 4 }.days.map { it.date },
        )
        history.choosePreset(DatePreset.LAST_MONTH)
        assertEquals(1, next { it.choices.preset == DatePreset.LAST_MONTH }.count())
        history.choosePreset(DatePreset.ALL)
        history.chooseCategory(food)
        next { it.count() == 3 }
        // A category of the other type is dropped with the type change.
        history.chooseType(INCOME)
        assertNull(next { it.choices.type == INCOME && it.count() == 1 }.choices.categoryId)
        history.clearFilters()

        // Renaming and archiving leave the entries in place under the current name.
        categories.edit(food, "Meals", "food", 1)
        categories.remove(food)
        history.changeQuery("meals")
        // Waits for the archiving, which can arrive after the new name.
        next { it.count() == 3 && it.categories.getValue(food).isArchived }

        history.chooseDates(today, today.minusDays(1))
        assertEquals(2, next { it.choices.preset == DatePreset.CUSTOM }.count())
        history.changeQuery("nothing like this")
        assertFalse(next { it.days.isEmpty() }.isLedgerEmpty)
    }

    private fun transferEditor(id: Long?) =
        TransactionEditorViewModel(
            transactions, categories, accounts, transfers, SavedStateHandle(), id, { today }, id != null,
        ) { LocalTime.of(9, 0) }
            .also { editor -> waitUntil { editor.isReady || editor.isFinished } }

    @Test
    fun aNewEntryStartsOnTheAccountUsedLast() {
        val bank = runBlocking {
            val bank = accounts.add("Bank", "bank", 1)
            transactions.add(draft().copy(accountId = bank))
            bank
        }

        val editor = editor(null)

        assertEquals(bank, editor.accountId)
        assertFalse(editor.hasUnsavedInput)
        editor.changeAccount(FIRST_ACCOUNT_ID)
        assertTrue(editor.hasUnsavedInput)
    }

    @Test
    fun savesEditsAndReopensATransfer() {
        val bank = runBlocking { accounts.add("Bank", "bank", 1) }
        val editor = editor(null)
        editor.chooseTransfer()
        editor.amount.setTextAndPlaceCursorAtEnd("25")
        // Choosing the account already on the other side swaps them.
        editor.changeAccount(bank)
        assertEquals(FIRST_ACCOUNT_ID, editor.toAccountId)
        editor.save()
        waitUntil { editor.isFinished }

        val saved = runBlocking { transfers.observeAll().first() }.single()
        assertEquals(bank, saved.fromAccountId)
        assertEquals(FIRST_ACCOUNT_ID, saved.toAccountId)
        assertEquals(2_500, saved.amountPaisa)
        assertTrue(stored().isEmpty())

        val again = transferEditor(saved.id)
        assertTrue(again.isTransfer)
        assertFalse(again.hasUnsavedInput)
        again.changeToAccount(bank)
        again.save()
        waitUntil { again.isFinished }

        val edited = runBlocking { transfers.observeAll().first() }.single()
        assertEquals(FIRST_ACCOUNT_ID, edited.fromAccountId)
        assertEquals(bank, edited.toAccountId)
    }

    @Test
    fun aTransferNeedsASecondAccount() {
        val editor = editor(null)
        editor.chooseTransfer()
        editor.amount.setTextAndPlaceCursorAtEnd("25")
        editor.save()

        assertTrue(editor.accountsMissing)
        assertFalse(editor.isFinished)
    }

    @Test
    fun historyFiltersByAccountAndByTransfers() {
        val bank = runBlocking {
            val bank = accounts.add("Bank", "bank", 1)
            transactions.add(draft())
            transfers.add(TransferDraft(100, bank, FIRST_ACCOUNT_ID, today))
            bank
        }
        val history = HistoryViewModel(transactions, categories, accounts, transfers, SavedStateHandle()) { today }

        fun entries(condition: (Int) -> Boolean) = runBlocking {
            withTimeout(5_000) {
                history.state.first { !it.isLoading && condition(it.days.sumOf { day -> day.entries.size }) }
            }.days.flatMap { it.entries }
        }

        assertEquals(2, entries { it == 2 }.size)
        history.chooseAccount(bank)
        assertFalse(entries { it == 1 }.single() is Transaction)
        history.chooseAccount(FIRST_ACCOUNT_ID)
        assertEquals(2, entries { it == 2 }.size)
        history.chooseType(EXPENSE)
        assertTrue(entries { it == 1 }.single() is Transaction)
        history.chooseTransfers()
        assertFalse(entries { list -> list == 1 && history.state.value.choices.transfersOnly }.single() is Transaction)
    }

    @Test
    fun aSubcategoryIsOfferedUnderItsCategoryAndCanBeTakenOffAgain() {
        val tea = runBlocking { categories.add("Tea", EXPENSE, "coffee", 1, parentId = food) }
        val editor = editor(null)

        assertEquals(listOf(food), editor.mainChoices.map { it.id })
        assertTrue(editor.subChoices.isEmpty())
        editor.changeCategory(food)
        val child = editor.subChoices.single()
        editor.toggleSubcategory(child)
        assertEquals(tea, editor.categoryId)
        assertEquals(food, editor.mainCategoryId)
        editor.toggleSubcategory(child)
        assertEquals(food, editor.categoryId)
    }

    @Test
    fun deletingFromTheFormRemovesTheEntry() {
        val id = runBlocking { transactions.add(draft()) }
        val editor = editor(id)

        editor.delete()
        waitUntil { editor.isFinished }

        assertTrue(editor.isDeleted)
        assertTrue(stored().isEmpty())
    }
}
