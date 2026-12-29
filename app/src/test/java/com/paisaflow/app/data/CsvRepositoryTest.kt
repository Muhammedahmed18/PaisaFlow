package com.paisaflow.app.data

import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.data.db.SeedDefaultCategories
import com.paisaflow.app.data.db.SeedFirstAccount
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.CsvRepository
import com.paisaflow.app.data.repository.ImportCheck
import com.paisaflow.app.data.repository.ImportSummary
import com.paisaflow.app.data.repository.ImportedBalance
import com.paisaflow.app.data.repository.NewCategory
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.FIRST_ACCOUNT_ID
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.TransferDraft
import java.time.LocalDate
import java.time.LocalTime
import androidx.room3.useWriterConnection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CsvRepositoryTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val clock = TestClock()

    private inner class Phone {
        val database: PaisaFlowDatabase = Room.inMemoryDatabaseBuilder<PaisaFlowDatabase>(context())
            .setDriver(AndroidSQLiteDriver())
            .addCallback(SeedDefaultCategories(clock))
            .addCallback(SeedFirstAccount(clock))
            .build()
        val accounts = AccountRepository(database, clock)
        val categories = CategoryRepository(database, clock)
        val transactions = TransactionRepository(database, clock) { today }
        val transfers = TransferRepository(database, clock) { today }
        val csv = CsvRepository(database, clock) { today }

        suspend fun export() = csv.export(Currency.PKR)

        suspend fun import(text: String, addDuplicates: Boolean = false) =
            (csv.import(text, Currency.PKR, addDuplicates) as ImportCheck.Ready).summary

        suspend fun preview(text: String, addDuplicates: Boolean = false) =
            (csv.preview(text, Currency.PKR, addDuplicates) as ImportCheck.Ready).summary

        suspend fun category(type: TransactionType, name: String) =
            categories.observeAll().first().first { it.type == type && it.name == name }

        suspend fun count() =
            transactions.observeAll().first().size + transfers.observeAll().first().size
    }

    private val phones = mutableListOf<Phone>()

    private fun phone() = Phone().also { phones.add(it) }

    @After
    fun close() = phones.forEach { it.database.close() }

    @Test
    fun aTrackWalletFileIsAddedOnceWithItsAccounts() = runTest {
        val phone = phone()
        // Made-up rows.
        val file = """
            Date,Transaction,Account,Currency,Amount,Amount_PKR,Category,Subcategory,Note
            2026-03-06T10:00:00,Transfer,Bank,PKR,-300,-300,,,
            2026-03-06T10:00:00,Transfer,Wallet,PKR,300,300,,,
            2026-03-05T12:00:00,Expense,Wallet,PKR,-100,-100,Food,Cafe,
            2026-03-04T09:00:00,Income,Bank,PKR,1000,1000,Salary,,
        """.trimIndent()

        val preview = phone.preview(file)
        assertTrue(preview.fromTrackWallet)
        assertEquals(0, phone.count())

        val done = phone.import(file)
        assertEquals(listOf("Bank", "Wallet"), done.newAccounts.sorted())
        assertEquals(listOf(NewCategory("Cafe", TransactionType.EXPENSE, parent = "Food")), done.newCategories)
        assertEquals(3, phone.count())
        assertTrue(ImportedBalance("Bank", 70_000, true) in done.balances)
        assertTrue(ImportedBalance("Wallet", 20_000, true) in done.balances)

        assertEquals(3, phone.import(file).duplicates)
        assertEquals(3, phone.count())
    }

    /** A phone with two accounts, a custom category, an archived one and every kind of entry. */
    private suspend fun usedPhone(): Phone {
        val phone = phone()
        phone.accounts.setFirstOpening(100_000)
        val savings = phone.accounts.add("=Savings", "savings", 1, 5_000_000, excludeFromTotals = true)
        val chai = phone.categories.add("Chai, snacks", TransactionType.EXPENSE, "food", 1)
        val salary = phone.category(TransactionType.INCOME, "Salary").id
        val expense = TransactionDraft(
            25_050, TransactionType.EXPENSE, chai, today, LocalTime.of(9, 30), "-2 cups\n\"strong\"",
        )
        phone.transactions.add(expense)
        phone.transactions.add(expense)
        phone.transactions.add(TransactionDraft(9_000_000, TransactionType.INCOME, salary, today.minusDays(3)))
        phone.transfers.add(TransferDraft(1_000_000, FIRST_ACCOUNT_ID, savings, today.minusDays(1)))
        phone.categories.remove(chai)
        return phone
    }

    @Test
    fun exportThenImportIntoAFreshInstallGivesTheSameRecords() = runTest {
        val old = usedPhone()
        val file = old.export()
        val new = phone()

        val preview = new.preview(file)
        assertEquals(0, new.count())
        val summary = new.import(file)

        assertEquals(preview, summary)
        assertEquals(1, summary.income)
        assertEquals(2, summary.expenses)
        assertEquals(1, summary.transfers)
        assertEquals(listOf("=Savings"), summary.newAccounts)
        assertEquals(listOf(NewCategory("Chai, snacks", TransactionType.EXPENSE)), summary.newCategories)
        assertEquals(listOf("Cash"), summary.changedOpenings)
        assertEquals(
            listOf(
                ImportedBalance("Cash", 100_000 + 9_000_000 - 50_100 - 1_000_000, false),
                ImportedBalance("=Savings", 6_000_000, true),
            ),
            summary.balances,
        )
        // Exporting again gives the identical file: openings, entries, order and text.
        assertEquals(file, new.export())
    }

    @Test
    fun importingAgainAddsNothing() = runTest {
        val phone = usedPhone()
        val file = phone.export()

        val summary = phone.import(file)

        assertEquals(4, summary.duplicates)
        assertEquals(false, summary.hasChanges)
        assertEquals(emptyList<String>(), summary.keptOpenings)
        assertEquals(4, phone.count())
    }

    @Test
    fun duplicatesCanBeAddedOnRequestAndOnlyMissingCopiesOtherwise() = runTest {
        val phone = usedPhone()
        val file = phone.export()
        val oneOfTheTwins = phone.transactions.observeAll().first().first { it.amountPaisa == 25_050L }
        phone.transactions.delete(oneOfTheTwins.id)

        val restored = phone.import(file)
        assertEquals(1, restored.entries)
        assertEquals(3, restored.duplicates)

        val doubled = phone.import(file, addDuplicates = true)
        assertEquals(4, doubled.entries)
        assertEquals(8, phone.count())
    }

    @Test
    fun oneBadRowStopsTheWholeImport() = runTest {
        val file = usedPhone().export() + "expense,2027-01-01,,5,PKR,New,,New,,\r\n"
        val new = phone()

        val summary = new.import(file)

        assertEquals(1, summary.badRows.size)
        assertEquals(0, new.count())
        assertEquals(1, new.accounts.observeAll().first().size)
    }

    @Test
    fun aFailureWhileSavingLeavesNothingBehind() = runTest {
        val file = usedPhone().export()
        val new = phone()
        new.database.useWriterConnection { connection ->
            connection.usePrepared(
                "CREATE TRIGGER fail BEFORE INSERT ON transfers BEGIN SELECT RAISE(ABORT, 'no'); END",
            ) { it.step() }
        }

        val result = runCatching { new.import(file) }

        assertTrue(result.isFailure)
        assertEquals(0, new.count())
        assertEquals(1, new.accounts.observeAll().first().size)
        assertEquals(15, new.categories.observeAll().first().size)
    }

    @Test
    fun anOpeningBalanceTheUserAlreadyHasIsKept() = runTest {
        val file = usedPhone().export()
        val new = phone()
        new.accounts.setFirstOpening(777)

        val summary = new.import(file)

        assertEquals(listOf("Cash"), summary.keptOpenings)
        assertEquals(777, new.accounts.find(FIRST_ACCOUNT_ID)!!.openingBalancePaisa)
    }

    @Test
    fun anOpeningBalanceBelowZeroSurvivesExportAndImport() = runTest {
        val old = phone()
        old.transfers.add(TransferDraft(500, old.accounts.add("Bank", "bank", 1), FIRST_ACCOUNT_ID, today))
        old.accounts.edit(FIRST_ACCOUNT_ID, "Cash", "cash", 1, 100, false)
        val new = phone()

        val summary = new.import(old.export())

        assertEquals(emptyList<Any>(), summary.badRows)
        assertEquals(-400, new.accounts.find(FIRST_ACCOUNT_ID)!!.openingBalancePaisa)
        assertEquals(100L, new.accounts.balanceOf(FIRST_ACCOUNT_ID))
    }

    @Test
    fun anArchivedAccountThatReceivesMoneyComesBack() = runTest {
        val phone = phone()
        val old = phone.accounts.add("Old", "bank", 1)
        phone.transfers.add(TransferDraft(100, FIRST_ACCOUNT_ID, old, today))
        phone.transfers.add(TransferDraft(100, old, FIRST_ACCOUNT_ID, today))
        phone.accounts.remove(old)

        val summary: ImportSummary =
            phone.import("type,date,amount,account,category\nincome,2026-12-01,5,old,salary\n")

        assertEquals(listOf("Old"), summary.restoredAccounts)
        assertEquals(emptyList<NewCategory>(), summary.newCategories)
        assertEquals(false, phone.accounts.find(old)!!.isArchived)
    }

    @Test
    fun subcategoriesSurviveExportAndImportUnderTheirParents() = runTest {
        val old = phone()
        val food = old.category(TransactionType.EXPENSE, "Food")
        val tea = old.categories.add("Tea", TransactionType.EXPENSE, "coffee", 0, parentId = food.id)
        old.transactions.add(TransactionDraft(500, TransactionType.EXPENSE, tea, today))
        old.transactions.add(TransactionDraft(900, TransactionType.EXPENSE, food.id, today))
        val file = old.export()
        assertTrue(file.contains("Food,Tea,"))

        val new = phone()
        val done = new.import(file)

        assertEquals(listOf(NewCategory("Tea", TransactionType.EXPENSE, parent = "Food")), done.newCategories)
        val parent = new.category(TransactionType.EXPENSE, "Food")
        val child = new.category(TransactionType.EXPENSE, "Tea")
        assertEquals(parent.id, child.parentId)
        assertEquals(parent.color, child.color)
        assertEquals(
            setOf(child.id, parent.id),
            new.transactions.observeAll().first().map { it.categoryId }.toSet(),
        )
        // Nothing is added a second time.
        assertEquals(2, new.preview(file).duplicates)
    }

    @Test
    fun anImportDoesNotMoveACategoryThatIsAlreadyThere() = runTest {
        val phone = phone()
        phone.categories.add("Cafe", TransactionType.EXPENSE, "coffee", 0)
        val file = """
            Date,Transaction,Account,Currency,Amount,Amount_PKR,Category,Subcategory,Note
            2026-03-05T12:00:00,Expense,Cash,PKR,-100,-100,Food,Cafe,
        """.trimIndent()

        val done = phone.import(file)

        assertTrue(done.newCategories.isEmpty())
        assertEquals(null, phone.category(TransactionType.EXPENSE, "Cafe").parentId)
    }
}
