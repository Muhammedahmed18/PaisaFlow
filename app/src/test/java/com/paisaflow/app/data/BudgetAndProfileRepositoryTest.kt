package com.paisaflow.app.data

import com.paisaflow.app.data.repository.BudgetRepository
import com.paisaflow.app.data.repository.ProfileRepository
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
class BudgetAndProfileRepositoryTest {
    private val database = inMemoryDatabase()
    private val budgets = BudgetRepository(database.budgetDao(), TestClock())
    private val profile = ProfileRepository(database.profileDao(), TestClock())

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

    @Test
    fun openingBalanceStartsAtZeroAndCanBeChanged() = runTest {
        assertEquals(0L, profile.observeOpeningBalancePaisa().first())
        profile.setOpeningBalancePaisa(5_000)
        profile.setOpeningBalancePaisa(7_500)
        assertEquals(7_500L, profile.observeOpeningBalancePaisa().first())
    }

    @Test
    fun openingBalanceCannotBeNegative() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { profile.setOpeningBalancePaisa(-1) }
        }
    }
}
