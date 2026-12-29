package com.paisaflow.app.ui.categories

import androidx.lifecycle.SavedStateHandle
import com.paisaflow.app.data.TestClock
import com.paisaflow.app.data.inMemoryDatabase
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import com.paisaflow.app.domain.model.TransactionType.INCOME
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CategoryViewModelTest {
    private val database = inMemoryDatabase()
    private val categories = CategoryRepository(database, TestClock())
    private val transactions = TransactionRepository(database, TestClock()) { LocalDate.MAX }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        database.close()
    }

    private fun editor(id: Long?, saved: SavedStateHandle = SavedStateHandle()) =
        CategoryEditorViewModel(categories, saved, id, EXPENSE)

    /** Writes finish on the database's own thread. */
    private fun waitUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out" }
            Thread.sleep(5)
        }
    }

    private fun stored() = runBlocking { categories.observeAll().first() }

    @Test
    fun savingANewCategoryStoresItAndCloses() {
        val editor = editor(null)
        editor.changeName("  Pets ")
        editor.changeIcon("family")
        editor.save()
        editor.save()
        waitUntil { editor.isFinished }

        val saved = stored().single()
        assertEquals("Pets", saved.name)
        assertEquals("family", saved.icon)
        assertEquals(EXPENSE, saved.type)
        assertEquals(CategoryChange.Added, editor.change)
    }

    @Test
    fun blankAndTakenNamesShowAnErrorAndKeepTheInput() {
        runBlocking { categories.add("Food", EXPENSE, "food", 1) }
        val editor = editor(null)
        editor.changeName("   ")
        editor.save()
        assertEquals(EditorError.BlankName, editor.error)

        editor.changeName("food")
        editor.save()
        waitUntil { editor.error != null && !editor.isBusy }
        assertEquals(EditorError.DuplicateName, editor.error)
        assertEquals("food", editor.name)
        assertFalse(editor.isFinished)
    }

    @Test
    fun onlyAChangedFormHasUnsavedInput() {
        val new = editor(null)
        assertFalse(new.hasUnsavedInput)
        new.changeName("Pets")
        assertTrue(new.hasUnsavedInput)

        val id = runBlocking { categories.add("Food", EXPENSE, "food", 7) }
        val existing = editor(id)
        waitUntil { existing.isReady && !existing.isBusy }
        assertFalse(existing.hasUnsavedInput)
        existing.changeColor(8)
        assertTrue(existing.hasUnsavedInput)
        existing.changeColor(7)
        assertFalse(existing.hasUnsavedInput)

        existing.remove()
        waitUntil { existing.isFinished }
        assertEquals(CategoryChange.Deleted, existing.change)
    }

    @Test
    fun nameIsCutAtTheLimit() {
        val editor = editor(null)
        editor.changeName("a".repeat(50))
        assertEquals(30, editor.name.length)
    }

    @Test
    fun editingLoadsTheCategoryAndArchivesOneInUse() {
        val id = runBlocking { categories.add("Food", EXPENSE, "food", 7) }
        runBlocking {
            transactions.add(TransactionDraft(500, EXPENSE, id, LocalDate.of(2026, 12, 1)))
        }
        val editor = editor(id)
        waitUntil { editor.isReady && !editor.isBusy }
        assertEquals("Food", editor.name)
        assertEquals(7, editor.color)
        assertTrue(editor.isInUse)

        editor.remove()
        waitUntil { editor.isFinished }
        assertEquals(CategoryChange.Archived, editor.change)
        assertTrue(stored().single().isArchived)
    }

    @Test
    fun typedTextSurvivesARestart() {
        val id = runBlocking { categories.add("Food", EXPENSE, "food", 7) }
        val editor = editor(id, SavedStateHandle(mapOf("name" to "Half typed")))
        waitUntil { editor.isReady && !editor.isBusy }
        assertEquals("Half typed", editor.name)
    }

    @Test
    fun listSplitsByTypeAndRestores() = runBlocking {
        val food = categories.add("Food", EXPENSE, "food", 1)
        categories.add("Salary", INCOME, "salary", 1)
        transactions.add(TransactionDraft(500, EXPENSE, food, LocalDate.of(2026, 12, 1)))
        categories.remove(food)

        val viewModel = CategoriesViewModel(
            categories,
            transactions,
            AccountRepository(database, TestClock()),
            { LocalDate.of(2026, 12, 24) },
            SavedStateHandle(),
        )
        suspend fun next(match: (CategoriesUiState) -> Boolean) =
            withTimeout(5_000) { viewModel.state.first(match) }

        assertEquals(listOf("Food"), next { !it.isLoading }.archived.map { it.name })
        viewModel.restore(food)
        assertEquals(listOf("Food"), next { it.active.isNotEmpty() }.active.map { it.name })
        viewModel.selectType(INCOME)
        assertEquals(listOf("Salary"), next { it.type == INCOME }.active.map { it.name })
    }

    @Test
    fun typedSubcategoriesAreCreatedOnSave() {
        runBlocking { categories.add("Fuel", EXPENSE, "fuel", 1) }
        val editor = editor(null)
        editor.changeName("Food")

        assertEquals(EditorError.BlankName, editor.addSubcategory("  "))
        assertEquals(EditorError.DuplicateName, editor.addSubcategory("food"))
        assertEquals(null, editor.addSubcategory(" Tea "))
        assertEquals(EditorError.DuplicateName, editor.addSubcategory("TEA"))
        editor.addSubcategory("Snacks")
        editor.removeNewSubcategory("Snacks")
        assertEquals(1, stored().size)
        editor.save()
        waitUntil { editor.isFinished }

        val food = stored().single { it.name == "Food" }
        assertEquals(listOf("Tea"), stored().filter { it.parentId == food.id }.map { it.name })
    }

    @Test
    fun thisMonthsAmountsIncludeSubcategoriesAndLeaveOutSavings() = runBlocking {
        val accounts = AccountRepository(database, TestClock())
        val food = categories.add("Meals", EXPENSE, "food", 1)
        val tea = categories.add("Tea", EXPENSE, "coffee", 1, parentId = food)
        val savings = accounts.add("Pot", "bank", 1, excludeFromTotals = true)
        val day = LocalDate.of(2026, 12, 3)
        transactions.add(TransactionDraft(500, EXPENSE, food, day))
        transactions.add(TransactionDraft(200, EXPENSE, tea, day))
        transactions.add(TransactionDraft(900, EXPENSE, food, day.minusMonths(1)))
        transactions.add(TransactionDraft(4_000, EXPENSE, food, day, accountId = savings))
        val viewModel = CategoriesViewModel(
            categories, transactions, accounts, { day }, SavedStateHandle(),
        )

        val state = withTimeout(5_000) { viewModel.state.first { !it.isLoading } }

        assertEquals(700L, state.amounts[food])
        assertEquals(700L, state.expensePaisa)
    }
}
