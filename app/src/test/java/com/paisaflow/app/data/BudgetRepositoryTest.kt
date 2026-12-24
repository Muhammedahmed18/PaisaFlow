package com.paisaflow.app.data

import com.paisaflow.app.data.repository.BudgetRepository
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BudgetRepositoryTest {
    private val database = inMemoryDatabase()
    private val budgets = BudgetRepository(database.budgetDao(), TestClock())

    @After
    fun close() = database.close()

    private suspend fun limit(month: String) =
        budgets.observeLimitPaisa(YearMonth.parse(month)).first()

    @Test
    fun limitCarriesForwardUntilChanged() = runTest {
        budgets.setLimitPaisa(YearMonth.of(2026, 11), 1_000)
        budgets.setLimitPaisa(YearMonth.of(2027, 2), 2_000)

        assertNull(limit("2026-10"))
        assertEquals(1_000L, limit("2026-11"))
        assertEquals(1_000L, limit("2027-01"))
        assertEquals(2_000L, limit("2027-02"))
        assertEquals(2_000L, limit("2030-01"))
    }

    @Test
    fun limitCanBeReplacedAndRemoved() = runTest {
        budgets.setLimitPaisa(YearMonth.of(2026, 11), 1_000)
        budgets.setLimitPaisa(YearMonth.of(2026, 11), 1_500)
        assertEquals(1_500L, limit("2026-11"))

        budgets.setLimitPaisa(YearMonth.of(2026, 12), null)
        assertEquals(1_500L, limit("2026-11"))
        assertNull(limit("2027-06"))
    }

    @Test
    fun limitMustBeAboveZero() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { budgets.setLimitPaisa(YearMonth.of(2026, 1), 0) }
        }
    }
}
