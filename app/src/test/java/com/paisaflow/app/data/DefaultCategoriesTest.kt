package com.paisaflow.app.data

import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.DuplicateCategoryNameException
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.model.CategoryColor
import com.paisaflow.app.domain.model.CategoryIcon
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import com.paisaflow.app.domain.model.TransactionType.INCOME
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Uses the real database file, so that creation and reopening behave as on a phone. */
@RunWith(RobolectricTestRunner::class)
class DefaultCategoriesTest {
    private val clock = TestClock()
    private var database = PaisaFlowDatabase.create(context(), clock)
    private var categories = CategoryRepository(database, clock)

    @After
    fun close() = database.close()

    private fun reopen() {
        database.close()
        database = PaisaFlowDatabase.create(context(), clock)
        categories = CategoryRepository(database, clock)
    }

    private suspend fun names(type: com.paisaflow.app.domain.model.TransactionType) =
        categories.observeActive(type).first().map { it.name }

    @Test
    fun newDatabaseHasTheDefaults() = runTest {
        assertEquals(
            listOf(
                "Food", "Groceries", "Transport", "Bills", "Rent",
                "Shopping", "Health", "Education", "Family", "Other",
            ),
            names(EXPENSE),
        )
        assertEquals(listOf("Salary", "Business", "Freelance", "Gift", "Other"), names(INCOME))
        categories.observeAll().first().forEach { category ->
            assertTrue(category.isDefault)
            assertFalse(category.isArchived)
            assertEquals(category.icon, CategoryIcon.fromKey(category.icon).key)
            assertTrue(CategoryColor.entries.any { it.argb == category.color })
        }
    }

    @Test
    fun removedAndRenamedDefaultsDoNotComeBack() = runTest {
        val all = categories.observeAll().first()
        val food = all.first { it.name == "Food" }
        categories.remove(food.id)
        categories.edit(all.first { it.name == "Bills" }.id, "Utilities", "bills", 1)

        reopen()

        assertEquals(14, categories.observeAll().first().size)
        assertFalse("Food" in names(EXPENSE))
        assertFalse("Bills" in names(EXPENSE))
        assertTrue("Utilities" in names(EXPENSE))
    }

    @Test
    fun archivedNameIsReportedSoItCanBeRestored() = runTest {
        val food = categories.observeAll().first().first { it.name == "Food" }
        TransactionRepository(database, clock) { LocalDate.MAX }
            .add(TransactionDraft(500, EXPENSE, food.id, LocalDate.of(2026, 12, 1)))
        assertTrue(categories.isInUse(food.id))
        categories.remove(food.id)

        val error = assertThrows(DuplicateCategoryNameException::class.java) {
            runBlocking { categories.add("food", EXPENSE, "food", 1) }
        }
        assertEquals(food.id, error.archivedId)
        val active = assertThrows(DuplicateCategoryNameException::class.java) {
            runBlocking { categories.add("Rent", EXPENSE, "rent", 1) }
        }
        assertNull(active.archivedId)
    }

    @Test
    fun renamingAUsedCategoryKeepsItsTransactions() = runTest {
        val food = categories.observeAll().first().first { it.name == "Food" }
        val transactions = TransactionRepository(database, clock) { LocalDate.MAX }
        val id = transactions.add(TransactionDraft(500, EXPENSE, food.id, LocalDate.of(2026, 12, 1)))

        categories.edit(food.id, "Eating out", "food", food.color)
        reopen()

        val saved = TransactionRepository(database, clock) { LocalDate.MAX }.observe(id).first()!!
        assertEquals("Eating out", categories.find(saved.categoryId)!!.name)
    }
}
