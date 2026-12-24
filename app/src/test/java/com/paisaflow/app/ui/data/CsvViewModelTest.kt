package com.paisaflow.app.ui.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.paisaflow.app.R
import com.paisaflow.app.data.TestClock
import com.paisaflow.app.data.context
import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.data.db.SeedFirstAccount
import com.paisaflow.app.data.files.CsvText
import com.paisaflow.app.data.files.decode
import com.paisaflow.app.data.repository.CsvRepository
import com.paisaflow.app.domain.csv.CsvFileError
import com.paisaflow.app.domain.csv.ImportField
import com.paisaflow.app.domain.model.Currency
import java.io.IOException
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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CsvViewModelTest {
    private val database = Room.inMemoryDatabaseBuilder<PaisaFlowDatabase>(context())
        .setDriver(AndroidSQLiteDriver())
        .addCallback(SeedFirstAccount(TestClock()))
        .build()
    private val csv = CsvRepository(database, TestClock()) { LocalDate.of(2026, 12, 24) }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        database.close()
    }

    private suspend fun await(condition: () -> Boolean) =
        withTimeout(5_000) { while (!condition()) delay(10) }

    private fun importOf(text: String) =
        ImportViewModel(csv, { Currency.PKR }) { CsvText.Read(text) }

    @Test
    fun aFileIsPreviewedThenImportedOnConfirm() = runBlocking {
        val viewModel = importOf("type,date,amount,account,category\nexpense,2026-12-01,5,Cash,Food\n")
        await { viewModel.state is ImportState.Preview }
        assertEquals(0, database.transactionDao().getAll().size)

        await {
            viewModel.confirm()
            viewModel.state !is ImportState.Preview || (viewModel.state as ImportState.Preview).saving
        }
        await { viewModel.state == ImportState.Done }
        assertEquals(1, database.transactionDao().getAll().size)
    }

    @Test
    fun anotherAppsFileAsksForColumnsAndCanSkipBadRows() = runBlocking {
        val viewModel = importOf("Datum,Betrag\n05/03/2026,-5\nTotal,-5\n")
        await { viewModel.state is ImportState.Columns }
        // Only half the rows of the first column are dates, so the user names it.
        viewModel.changeColumn(ImportField.DATE, 0)
        viewModel.confirmColumns()
        await { viewModel.state is ImportState.Preview }
        assertEquals(1, (viewModel.state as ImportState.Preview).summary.badRows.size)

        viewModel.editColumns()
        assertEquals(true, viewModel.state is ImportState.Columns)
        viewModel.changeColumn(ImportField.AMOUNT, null)
        viewModel.confirmColumns()
        assertEquals(true, viewModel.state is ImportState.Columns)
        viewModel.changeColumn(ImportField.AMOUNT, 1)
        viewModel.confirmColumns()
        await { viewModel.state is ImportState.Preview }

        viewModel.changeSkipBadRows(true)
        await { (viewModel.state as ImportState.Preview).summary.expenses == 1 }
        await {
            viewModel.confirm()
            viewModel.state !is ImportState.Preview || (viewModel.state as ImportState.Preview).saving
        }
        await { viewModel.state == ImportState.Done }
        assertEquals(1, database.transactionDao().getAll().size)
    }

    @Test
    fun anUnreadableFileSaysWhy() = runBlocking {
        val viewModel = ImportViewModel(csv, { Currency.PKR }) { decode(byteArrayOf(-1, -2, 65)) }
        await { viewModel.state != ImportState.Reading }
        assertEquals(ImportState.Failed(CsvFileError.NotCsv), viewModel.state)
    }

    @Test
    fun exportReportsSuccessAndFailure() = runBlocking {
        var saved = ""
        val working = ExportViewModel({ csv.export(Currency.PKR) }) { _, text -> saved = text }
        working.exportTo("file")
        await { working.message != null }
        assertEquals(R.string.csv_exported, working.message)
        assertEquals(true, "opening,,,0.00,PKR,Cash" in saved)

        val broken = ExportViewModel({ "x" }) { _, _ -> throw IOException() }
        broken.exportTo("file")
        await { broken.message != null }
        assertEquals(R.string.csv_export_failed, broken.message)
    }
}
