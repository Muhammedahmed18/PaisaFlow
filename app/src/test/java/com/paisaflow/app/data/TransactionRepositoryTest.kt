package com.paisaflow.app.data

import com.paisaflow.app.data.db.TransactionEntity
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.model.MAX_TRANSACTION_PAISA
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import com.paisaflow.app.domain.model.TransactionType.INCOME
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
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

@RunWith(RobolectricTestRunner::class)
class TransactionRepositoryTest {
    private val database = inMemoryDatabase()
    private val clock = TestClock()
    private val categories = CategoryRepository(database, clock)
    private val transactions = TransactionRepository(database, clock) { LocalDate.MAX }
    private var food = 0L
    private var salary = 0L

    @Before
    fun addCategories() = runBlocking {
        food = categories.add("Food", EXPENSE, "food", 0)
        salary = categories.add("Salary", INCOME, "salary", 0)
    }

    @After
    fun close() = database.close()

    private fun expense(
        day: LocalDate = LocalDate.of(2026, 12, 15),
        paisa: Long = 12_345,
        time: LocalTime? = null,
        note: String? = null,
    ) = TransactionDraft(paisa, EXPENSE, food, day, time, note)

    private fun assertRejected(block: suspend () -> Unit) {
        assertThrows(IllegalArgumentException::class.java) { runBlocking { block() } }
    }

    @Test
    fun addAndReadBack() = runTest {
        val id = transactions.add(expense(time = LocalTime.of(23, 59, 30), note = "  lunch "))

        val saved = transactions.observe(id).first()!!
        assertEquals(12_345, saved.amountPaisa)
        assertEquals(EXPENSE, saved.type)
        assertEquals(LocalDate.of(2026, 12, 15), saved.date)
        assertEquals(LocalTime.of(23, 59), saved.time)
        assertEquals("lunch", saved.note)
    }

    @Test
    fun blankNoteAndMissingTimeAreStoredAsNull() = runTest {
        val id = transactions.add(expense(note = "   "))
        val saved = transactions.observe(id).first()!!
        assertNull(saved.note)
        assertNull(saved.time)
    }

    @Test
    fun editKeepsCreationTimeAndUpdatesTheRest() = runTest {
        val id = transactions.add(expense())
        clock.time = 9_000

        assertTrue(transactions.edit(id, TransactionDraft(50, INCOME, salary, LocalDate.of(2027, 1, 1))))
        val saved = transactions.observeAll().first().single()
        assertEquals(50, saved.amountPaisa)
        assertEquals(INCOME, saved.type)
        assertEquals(salary, saved.categoryId)
        assertEquals(1_000, saved.createdAt.toEpochMilli())
        assertEquals(9_000, saved.updatedAt.toEpochMilli())
        assertFalse(transactions.edit(999, expense()))
    }

    @Test
    fun delete() = runTest {
        val id = transactions.add(expense())
        assertTrue(transactions.delete(id))
        assertFalse(transactions.delete(id))
        assertTrue(transactions.observeAll().first().isEmpty())
    }

    @Test
    fun amountLimits() = runTest {
        assertRejected { transactions.add(expense(paisa = 0)) }
        assertRejected { transactions.add(expense(paisa = -1)) }
        assertRejected { transactions.add(expense(paisa = MAX_TRANSACTION_PAISA + 1)) }
        transactions.add(expense(paisa = 1))
        transactions.add(expense(paisa = MAX_TRANSACTION_PAISA))
        assertEquals(2, transactions.observeAll().first().size)
    }

    @Test
    fun categoryMustExistAndMatchType() = runTest {
        assertRejected { transactions.add(expense().copy(categoryId = 999)) }
        assertRejected { transactions.add(expense().copy(categoryId = salary)) }
        assertTrue(transactions.observeAll().first().isEmpty())
    }

    @Test
    fun databaseItselfRefusesATypeMismatch() = runTest {
        val wrong = TransactionEntity(
            amountPaisa = 1, type = INCOME, categoryId = food, accountId = 1, dateEpochDay = 0,
            minuteOfDay = null, note = null, createdAt = 0, updatedAt = 0,
        )
        assertTrue(runCatching { database.transactionDao().insert(wrong) }.isFailure)
    }

    @Test
    fun archivedCategoryStaysOnOldEntriesOnly() = runTest {
        val id = transactions.add(expense())
        categories.remove(food)

        assertRejected { transactions.add(expense()) }
        assertTrue(transactions.edit(id, expense(paisa = 99)))
    }

    @Test
    fun newestFirstByDayThenTime() = runTest {
        val day = LocalDate.of(2026, 12, 10)
        val noTime = transactions.add(expense(day))
        val morning = transactions.add(expense(day, time = LocalTime.of(8, 0)))
        val evening = transactions.add(expense(day, time = LocalTime.of(20, 0)))
        val older = transactions.add(expense(day.minusDays(1), time = LocalTime.of(23, 0)))
        val newer = transactions.add(expense(day.plusDays(1)))

        val order = transactions.observeAll().first().map { it.id }
        assertEquals(listOf(newer, evening, morning, noTime, older), order)
        assertEquals(listOf(newer, evening), transactions.observeRecent(2).first().map { it.id })
    }

    @Test
    fun rangeIncludesStartAndExcludesEnd() = runTest {
        transactions.add(expense(LocalDate.of(2027, 12, 31)))
        val first = transactions.add(expense(LocalDate.of(2028, 1, 1)))
        val leapDay = transactions.add(expense(LocalDate.of(2028, 2, 29)))
        transactions.add(expense(LocalDate.of(2028, 3, 1)))

        val inRange = transactions
            .observeBetween(LocalDate.of(2028, 1, 1), LocalDate.of(2028, 3, 1))
            .first()
        assertEquals(listOf(leapDay, first), inRange.map { it.id })
    }
}
