package com.paisaflow.app.data

import com.paisaflow.app.data.repository.CategoryRemoval
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.DuplicateCategoryNameException
import com.paisaflow.app.data.repository.TransactionRepository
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

@RunWith(RobolectricTestRunner::class)
class CategoryRepositoryTest {
    private val database = inMemoryDatabase()
    private val clock = TestClock()
    private val categories = CategoryRepository(database, clock)
    private val transactions = TransactionRepository(database, clock) { LocalDate.MAX }

    @After
    fun close() = database.close()

    private suspend fun food() = categories.add("Food", EXPENSE, "food", 0xFF00FF00.toInt())

    private suspend fun names() = categories.observeAll().first().map { it.name }

    @Test
    fun addKeepsValuesAndOrdersWithinType() = runTest {
        food()
        categories.add("  Bills ", EXPENSE, "bills", 2)
        categories.add("Salary", INCOME, "salary", 3)

        val expense = categories.observeActive(EXPENSE).first()
        assertEquals(listOf("Food", "Bills"), expense.map { it.name })
        assertEquals(listOf(0, 1), expense.map { it.sortOrder })
        assertEquals(0xFF00FF00.toInt(), expense.first().color)
        assertEquals(0, categories.observeActive(INCOME).first().single().sortOrder)
    }

    @Test
    fun reorderSavesTheNewOrderAndNewOnesStillGoLast() = runTest {
        val food = food()
        val bills = categories.add("Bills", EXPENSE, "bills", 2)
        val rent = categories.add("Rent", EXPENSE, "rent", 3)

        categories.reorder(listOf(rent, food, bills))
        categories.add("Pets", EXPENSE, "family", 4)

        val names = categories.observeActive(EXPENSE).first().map { it.name }
        assertEquals(listOf("Rent", "Food", "Bills", "Pets"), names)
    }

    @Test
    fun nameIsUniqueWithinTypeIgnoringCase() = runTest {
        food()
        assertThrows(DuplicateCategoryNameException::class.java) {
            runBlocking { categories.add(" fOOD ", EXPENSE, "x", 0) }
        }
        categories.add("Food", INCOME, "x", 0)
        assertEquals(2, names().size)
    }

    @Test
    fun blankNameIsRejected() = runTest {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { categories.add("   ", EXPENSE, "x", 0) }
        }
        assertTrue(names().isEmpty())
    }

    @Test
    fun editChangesNameButRefusesAnotherCategorysName() = runTest {
        val food = food()
        categories.add("Bills", EXPENSE, "bills", 0)
        clock.time = 5_000

        assertTrue(categories.edit(food, "food", "new-icon", 7))
        val edited = categories.observeAll().first().first { it.id == food }
        assertEquals("food", edited.name)
        assertEquals("new-icon", edited.icon)
        assertEquals(1_000, edited.createdAt.toEpochMilli())
        assertEquals(5_000, edited.updatedAt.toEpochMilli())
        assertThrows(DuplicateCategoryNameException::class.java) {
            runBlocking { categories.edit(food, "BILLS", "x", 0) }
        }
        assertFalse(categories.edit(999, "Other", "x", 0))
    }

    @Test
    fun unusedCategoryIsDeleted() = runTest {
        val food = food()
        assertEquals(CategoryRemoval.DELETED, categories.remove(food))
        assertTrue(names().isEmpty())
        assertNull(categories.remove(food))
    }

    @Test
    fun usedCategoryIsArchivedAndKeepsHistory() = runTest {
        val food = food()
        val id = transactions.add(TransactionDraft(500, EXPENSE, food, LocalDate.of(2026, 12, 1)))

        assertEquals(CategoryRemoval.ARCHIVED, categories.remove(food))
        assertTrue(categories.observeActive(EXPENSE).first().isEmpty())
        assertTrue(categories.observeAll().first().single().isArchived)
        assertEquals(food, transactions.observe(id).first()?.categoryId)

        assertTrue(categories.restore(food))
        assertEquals(1, categories.observeActive(EXPENSE).first().size)
    }

    @Test
    fun databaseItselfRefusesToDeleteAUsedCategory() = runTest {
        val food = food()
        transactions.add(TransactionDraft(500, EXPENSE, food, LocalDate.of(2026, 12, 1)))

        val result = runCatching { database.categoryDao().delete(food) }
        assertTrue(result.isFailure)
        assertEquals(listOf("Food"), names())
    }
}
