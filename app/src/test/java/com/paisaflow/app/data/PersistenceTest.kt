package com.paisaflow.app.data

import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.data.repository.BudgetRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.ProfileRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PersistenceTest {
    @Test
    fun recordsSurviveClosingAndReopeningTheDatabaseFile() = runBlocking {
        val clock = TestClock()
        val month = YearMonth.of(2026, 12)

        val first = PaisaFlowDatabase.create(context())
        val category = CategoryRepository(first, clock).add("Food", EXPENSE, "food", 0)
        TransactionRepository(first, clock)
            .add(TransactionDraft(250, EXPENSE, category, LocalDate.of(2026, 12, 24)))
        BudgetRepository(first.budgetDao(), clock).setLimitPaisa(month, 900)
        ProfileRepository(first.profileDao(), clock).setOpeningBalancePaisa(1_000)
        first.close()

        val reopened = PaisaFlowDatabase.create(context())
        try {
            assertEquals("Food", CategoryRepository(reopened, clock).observeAll().first().single().name)
            assertEquals(
                250L,
                TransactionRepository(reopened, clock).observeAll().first().single().amountPaisa,
            )
            assertEquals(
                900L,
                BudgetRepository(reopened.budgetDao(), clock).observeLimitPaisa(month).first(),
            )
            assertEquals(
                1_000L,
                ProfileRepository(reopened.profileDao(), clock).observeOpeningBalancePaisa().first(),
            )
        } finally {
            reopened.close()
        }
    }
}
