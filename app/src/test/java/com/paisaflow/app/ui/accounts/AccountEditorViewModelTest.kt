package com.paisaflow.app.ui.accounts

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import com.paisaflow.app.data.TestClock
import com.paisaflow.app.data.inMemoryDatabase
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.model.FIRST_ACCOUNT_ID
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
class AccountEditorViewModelTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val database = inMemoryDatabase()
    private val accounts = AccountRepository(database, TestClock())

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        database.close()
    }

    private fun spend(paisa: Long) = runBlocking {
        val category = CategoryRepository(database, TestClock()).add("C$paisa", EXPENSE, "food", 0)
        TransactionRepository(database, TestClock()) { today }.add(
            TransactionDraft(paisa, EXPENSE, category, today, accountId = FIRST_ACCOUNT_ID),
        )
    }

    private fun editor() = AccountEditorViewModel(accounts, SavedStateHandle(), FIRST_ACCOUNT_ID).also {
        runBlocking { withTimeout(5_000) { while (!it.isReady) delay(10) } }
    }

    private fun AccountEditorViewModel.saveAndWait() = runBlocking {
        save(balanceConfirmed = true)
        withTimeout(5_000) { while (!isFinished) delay(10) }
    }

    private fun balance() = runBlocking { accounts.balanceOf(FIRST_ACCOUNT_ID) }

    @Test
    fun theFieldOpensWithTheCurrentBalanceAndANewOneIsConfirmed() = runBlocking {
        accounts.edit(FIRST_ACCOUNT_ID, "Cash", "cash", 1, 100_000, false)
        spend(25_000)
        val editor = editor()
        assertEquals("750", editor.balance.text.toString())
        assertFalse(editor.hasUnsavedInput)

        editor.balance.setTextAndPlaceCursorAtEnd("900")
        editor.save()
        assertTrue(editor.confirmBalance)
        editor.saveAndWait()

        assertEquals(90_000L, balance())
    }

    @Test
    fun aBalanceBelowZeroIsNotShownAsMoneyAndStaysUntilOneIsTyped() {
        spend(11_550)
        val editor = editor()
        assertEquals("", editor.balance.text.toString())
        assertEquals(-11_550L, editor.savedBalancePaisa)

        editor.changeName("NayaPay")
        editor.save()
        assertFalse(editor.confirmBalance)
        editor.saveAndWait()

        assertEquals(-11_550L, balance())
    }

    @Test
    fun zeroCanBeTypedOverABalanceBelowZero() {
        spend(500)
        val editor = editor()

        editor.balance.setTextAndPlaceCursorAtEnd("0")
        editor.saveAndWait()

        assertEquals(0L, balance())
    }
}
