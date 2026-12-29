package com.paisaflow.app.data

import com.paisaflow.app.data.repository.AccountNotEmptyException
import com.paisaflow.app.data.repository.AccountRemoval
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.DuplicateAccountNameException
import com.paisaflow.app.data.repository.LastAccountException
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.domain.calculation.accountBalances
import com.paisaflow.app.domain.model.FIRST_ACCOUNT_ID
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import com.paisaflow.app.domain.model.TransferDraft
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccountRepositoryTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val database = inMemoryDatabase()
    private val accounts = AccountRepository(database, TestClock())
    private val categories = CategoryRepository(database, TestClock())
    private val transactions = TransactionRepository(database, TestClock()) { today }
    private val transfers = TransferRepository(database, TestClock()) { today }

    @After
    fun close() = database.close()

    private suspend fun balances() = accountBalances(
        accounts.observeAll().first(),
        transactions.observeAll().first(),
        transfers.observeAll().first(),
    )

    private suspend fun spend(paisa: Long, account: Long) = transactions.add(
        TransactionDraft(paisa, EXPENSE, categories.add("C$paisa", EXPENSE, "food", 0), today, accountId = account),
    )

    @Test
    fun balancesFollowEntriesAndTransfers() = runBlocking {
        val bank = accounts.add("Bank", "bank", 1, 10_000)
        spend(300, FIRST_ACCOUNT_ID)
        val id = transfers.add(TransferDraft(2_000, bank, FIRST_ACCOUNT_ID, today))
        assertEquals(mapOf(FIRST_ACCOUNT_ID to 1_700L, bank to 8_000L), balances())

        transfers.edit(id, TransferDraft(500, bank, FIRST_ACCOUNT_ID, today))
        assertEquals(mapOf(FIRST_ACCOUNT_ID to 200L, bank to 9_500L), balances())

        transfers.delete(id)
        assertEquals(mapOf(FIRST_ACCOUNT_ID to -300L, bank to 10_000L), balances())
    }

    @Test
    fun aCurrentBalanceSetsTheOpeningOneAndLeavesTheEntries() = runBlocking {
        val bank = accounts.add("Bank", "bank", 1)
        spend(11_550, bank)

        accounts.edit(bank, "Bank", "bank", 1, 11_550, false)
        assertEquals(11_550L, accounts.balanceOf(bank))
        assertEquals(23_100L, accounts.find(bank)!!.openingBalancePaisa)
        assertEquals(1, transactions.observeAll().first().size)

        spend(2_500, bank)
        assertEquals(9_050L, accounts.balanceOf(bank))
    }

    @Test
    fun theOpeningBalanceCanEndUpBelowZero() = runBlocking {
        val bank = accounts.add("Bank", "bank", 1, 10_000)
        transfers.add(TransferDraft(4_000, FIRST_ACCOUNT_ID, bank, today))

        accounts.edit(bank, "Bank", "bank", 1, 1_000, false)

        assertEquals(-3_000L, accounts.find(bank)!!.openingBalancePaisa)
        assertEquals(1_000L, balances().getValue(bank))
    }

    @Test
    fun editingWithoutABalanceKeepsTheOpeningOne() = runBlocking {
        spend(300, FIRST_ACCOUNT_ID)

        accounts.edit(FIRST_ACCOUNT_ID, "Wallet", "cash", 1, null, false)

        assertEquals(0L, accounts.find(FIRST_ACCOUNT_ID)!!.openingBalancePaisa)
        assertEquals(-300L, accounts.balanceOf(FIRST_ACCOUNT_ID))
    }

    @Test
    fun namesAreUniqueIgnoringCase(): Unit = runBlocking {
        assertThrows(DuplicateAccountNameException::class.java) {
            runBlocking { accounts.add(" cash ", "cash", 1) }
        }
    }

    @Test
    fun theOnlyAccountStays(): Unit = runBlocking {
        assertThrows(LastAccountException::class.java) {
            runBlocking { accounts.remove(FIRST_ACCOUNT_ID) }
        }
    }

    @Test
    fun anUnusedAccountIsDeletedAndAUsedOneArchivedOnlyWhenEmpty() = runBlocking {
        val unused = accounts.add("Unused", "wallet", 1, 700)
        assertEquals(AccountRemoval.DELETED, accounts.remove(unused))

        val bank = accounts.add("Bank", "bank", 1, 1_000)
        spend(400, bank)
        val error = assertThrows(AccountNotEmptyException::class.java) {
            runBlocking { accounts.remove(bank) }
        }
        assertEquals(600, error.balancePaisa)

        transfers.add(TransferDraft(600, bank, FIRST_ACCOUNT_ID, today))
        assertEquals(AccountRemoval.ARCHIVED, accounts.remove(bank))

        // Nothing new may go into it until it is restored.
        assertThrows(IllegalArgumentException::class.java) { runBlocking { spend(5, bank) } }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { transfers.add(TransferDraft(5, FIRST_ACCOUNT_ID, bank, today)) }
        }
        accounts.restore(bank)
        spend(6, bank)
        Unit
    }

    @Test
    fun aTransferNeedsTwoDifferentAccountsAndAnAmount(): Unit = runBlocking {
        val bank = accounts.add("Bank", "bank", 1)
        listOf(
            TransferDraft(100, bank, bank, today),
            TransferDraft(0, bank, FIRST_ACCOUNT_ID, today),
            TransferDraft(100, bank, 99, today),
            TransferDraft(100, bank, FIRST_ACCOUNT_ID, today.plusDays(1)),
        ).forEach { draft ->
            assertThrows(IllegalArgumentException::class.java) { runBlocking { transfers.add(draft) } }
        }
    }
}
