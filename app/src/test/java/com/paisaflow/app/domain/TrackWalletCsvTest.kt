package com.paisaflow.app.domain

import com.paisaflow.app.domain.csv.CsvBadRow
import com.paisaflow.app.domain.csv.CsvFileError
import com.paisaflow.app.domain.csv.CsvReadResult
import com.paisaflow.app.domain.csv.CsvRow
import com.paisaflow.app.domain.csv.CsvRowError
import com.paisaflow.app.domain.csv.CsvRowType
import com.paisaflow.app.domain.csv.readCsv
import com.paisaflow.app.domain.model.Currency
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** All rows here are made up. */
class TrackWalletCsvTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val day = LocalDate.of(2026, 3, 5)

    private val header = "Date,Transaction,Account,Currency,Amount,Amount_PKR,Category,Subcategory,Note\n"

    private fun read(rows: String, currency: Currency = Currency.PKR) =
        readCsv(header + rows, currency, today)

    private fun rows(text: String) = (read(text) as CsvReadResult.Read).rows

    private fun badRows(text: String) = (read(text) as CsvReadResult.Read).badRows

    private fun line(
        kind: String,
        account: String,
        amount: String,
        category: String = "",
        sub: String = "",
        note: String = "",
        date: String = "2026-03-05T14:30:00",
    ) = "\"$date\",\"$kind\",\"$account\",\"PKR\",\"$amount\",\"$amount\",\"$category\",\"$sub\",\"$note\"\n"

    @Test
    fun entriesComeOutOldestFirstWithTheirSubcategory() {
        val text = line("Income", "Bank", "1000", "Salary") +
            line("Expense", "Bank", "-250", "Food", "Cafe", "Tea", "2026-03-05T09:15:42.123") +
            line("Expense", "Bank", "-10", date = "2026-03-05T00:00:00")

        assertEquals(
            listOf(
                CsvRow(CsvRowType.EXPENSE, 1_000, "Bank", day, category = "Other"),
                CsvRow(
                    CsvRowType.EXPENSE, 25_000, "Bank", day, LocalTime.of(9, 15),
                    category = "Food", note = "Tea", subcategory = "Cafe",
                ),
                CsvRow(CsvRowType.INCOME, 100_000, "Bank", day, LocalTime.of(14, 30), category = "Salary"),
            ),
            rows(text),
        )
    }

    @Test
    fun theTwoRowsOfATransferBecomeOneEntry() {
        // Two transfers of the same amount at the same moment, in opposite directions.
        val text = line("Transfer", "Bank", "-500") + line("Transfer", "Wallet", "500") +
            line("Transfer", "Wallet", "-500") + line("Transfer", "Bank", "500")

        val read = rows(text)

        assertEquals(2, read.size)
        assertEquals(
            setOf("Bank" to "Wallet", "Wallet" to "Bank"),
            read.map { it.account to it.toAccount }.toSet(),
        )
    }

    @Test
    fun rowsThatDoNotFitAreReportedByNumber() {
        val text = line("Transfer", "Bank", "-500") +
            line("Expense", "Bank", "500") +
            line("Refund", "Bank", "500") +
            line("Income", "Bank", "1.005") +
            line("Income", "Bank", "5", date = "2027-01-01T10:00:00")

        assertEquals(
            listOf(
                CsvBadRow(2, CsvRowError.TRANSFER_PAIR),
                CsvBadRow(3, CsvRowError.SIGN),
                CsvBadRow(4, CsvRowError.TYPE),
                CsvBadRow(5, CsvRowError.AMOUNT),
                CsvBadRow(6, CsvRowError.FUTURE_DATE),
            ),
            badRows(text),
        )
    }

    @Test
    fun aRupeeAppTakesTheRupeeAmountOfAForeignRow() {
        val text = "2026-03-05T10:00:00,Expense,Bank,USD,-2,-560,Food,,\n"

        assertEquals(56_000L, rows(text).single().amountPaisa)
        assertEquals(
            CsvReadResult.Failed(CsvFileError.WrongCurrency("PKR")),
            read(line("Expense", "Bank", "-1"), Currency.USD),
        )
    }
}
