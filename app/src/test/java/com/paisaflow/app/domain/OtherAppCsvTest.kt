package com.paisaflow.app.domain

import com.paisaflow.app.data.files.CsvText
import com.paisaflow.app.data.files.decode
import com.paisaflow.app.domain.csv.CsvBadRow
import com.paisaflow.app.domain.csv.CsvFileError
import com.paisaflow.app.domain.csv.CsvReadResult
import com.paisaflow.app.domain.csv.CsvRow
import com.paisaflow.app.domain.csv.CsvRowError
import com.paisaflow.app.domain.csv.CsvRowType
import com.paisaflow.app.domain.csv.DateOrder
import com.paisaflow.app.domain.csv.DecimalMark
import com.paisaflow.app.domain.csv.ImportField
import com.paisaflow.app.domain.csv.ImportMapping
import com.paisaflow.app.domain.csv.questionsFor
import com.paisaflow.app.domain.csv.readCsv
import com.paisaflow.app.domain.model.Currency
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Files in the layouts other apps and banks use. All rows here are made up. */
class OtherAppCsvTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val march5 = LocalDate.of(2026, 3, 5)
    private val march20 = LocalDate.of(2026, 3, 20)

    private fun asked(text: String) =
        readCsv(text, Currency.PKR, today, existingAccounts = listOf("Cash")) as CsvReadResult.NeedsColumns

    /** Reads with the app's own guess, as a user who changes nothing would. */
    private fun read(text: String, change: (ImportMapping) -> ImportMapping = { it }) =
        readCsv(text, Currency.PKR, today, change(asked(text).suggested), listOf("Cash")) as CsvReadResult.Read

    private fun entry(
        type: CsvRowType,
        paisa: Long,
        date: LocalDate = march5,
        account: String = "Cash",
        category: String? = "Other",
        time: LocalTime? = null,
        note: String? = null,
        toAccount: String? = null,
    ) = CsvRow(type, paisa, account, date, time, toAccount, category, note)

    @Test
    fun aTypeColumnAndSemicolonsAndDecimalCommas() {
        val result = read(
            "Date;Type;Amount;Category;Payment Method;Description\n" +
                "20/03/2026 14:05;Income;1.500,50;Salary;Bank;\n" +
                "05/03/2026;Expense;250;Food;;Lunch\n",
        )
        assertEquals(
            listOf(
                entry(CsvRowType.EXPENSE, 25_000, category = "Food", note = "Lunch"),
                entry(CsvRowType.INCOME, 150_050, march20, "Bank", "Salary", LocalTime.of(14, 5)),
            ),
            result.rows,
        )
        assertEquals(emptyList<CsvBadRow>(), result.badRows)
    }

    @Test
    fun aBankStatementWithLinesAboveTheHeaderAndDebitAndCredit() {
        val text = "Statement of account\nName,Someone\n\n" +
            "Txn Date,Particulars,Debit,Credit,Balance\n" +
            "05-Mar-2026,Shop,\"1,200.00\",,8800.00\n" +
            "20-Mar-2026,Salary,,\"5,000.00\",13800.00\n" +
            "Total,,\"1,200.00\",\"5,000.00\",\n"
        val result = read(text)
        assertEquals(
            listOf(
                entry(CsvRowType.EXPENSE, 120_000, note = "Shop"),
                entry(CsvRowType.INCOME, 500_000, march20, note = "Salary"),
            ),
            result.rows,
        )
        assertEquals(listOf(CsvBadRow(7, CsvRowError.DATE)), result.badRows)
    }

    @Test
    fun signedAmountsWithAmericanDatesAndNewestFirst() {
        val result = read("Date,Amount,Memo\n03/20/2026,\$2000,Pay\n03/05/2026,-\$45.5,Fuel\n")
        assertEquals(
            listOf(
                entry(CsvRowType.EXPENSE, 4_550, note = "Fuel"),
                entry(CsvRowType.INCOME, 200_000, march20, note = "Pay"),
            ),
            result.rows.map { it },
        )
    }

    @Test
    fun openQuestionsAreAskedAndTheAnswersAreUsed() {
        val text = "Date,Amount\n03/04/2026,1250\n"
        val file = asked(text)
        val questions = questionsFor(file.table, file.suggested)
        assertTrue(questions.dateOrder && questions.direction && questions.account)
        assertEquals("Cash", file.suggested.defaultAccount)

        assertEquals(
            listOf(entry(CsvRowType.EXPENSE, 125_000, LocalDate.of(2026, 4, 3))),
            read(text).rows,
        )
        val other = read(text) {
            it.copy(dateOrder = DateOrder.MONTH_FIRST, decimalMark = DecimalMark.COMMA, unsignedIsIncome = true)
        }
        // With a decimal comma, "1250" is still twelve hundred and fifty.
        assertEquals(listOf(entry(CsvRowType.INCOME, 125_000, LocalDate.of(2026, 3, 4))), other.rows)
    }

    @Test
    fun columnsInAnotherLanguageAreLeftForTheUser() {
        val text = "Datum,Betrag\n05.03.2026,\"-12,50\"\n"
        val file = asked(text)
        assertEquals(mapOf(ImportField.DATE to 0, ImportField.AMOUNT to 1), file.suggested.columns)
        assertEquals(listOf("Datum", "Betrag"), file.table.names)
        assertEquals(listOf(entry(CsvRowType.EXPENSE, 1_250)), read(text).rows)
    }

    @Test
    fun aFileWithoutColumnNames() {
        val result = read("2026-03-05\t-10\n2026-03-20\t-20\n")
        assertEquals(2, result.rows.size)
        assertEquals(emptyList<CsvBadRow>(), result.badRows)
    }

    @Test
    fun transfersAreJoinedOnlyWhenBothAccountsAreShown() {
        val result = read(
            "Date,Account,Category,Amount,Income/Expense\n" +
                // Both halves.
                "05/03/2026,Cash,,100,Transfer-Out\n" +
                "05/03/2026,Bank,,100,Transfer-In\n" +
                // The other account is named where the category would be.
                "20/03/2026,Bank,Cash,200,Transfer-Out\n" +
                // Nothing says where the money went.
                "20/03/2026,Bank,ATM,300,Transfer-Out\n",
        )
        assertEquals(
            listOf(
                entry(CsvRowType.TRANSFER, 10_000, toAccount = "Bank", category = null),
                entry(CsvRowType.TRANSFER, 20_000, march20, "Bank", null, toAccount = "Cash"),
                entry(CsvRowType.EXPENSE, 30_000, march20, "Bank", "ATM"),
            ),
            result.rows,
        )
    }

    @Test
    fun rowsThatCannotBeReadAreReported() {
        val long = "n".repeat(250)
        val result = read(
            "Date,Type,Amount,Currency,Note\n" +
                "05/03/2026,Expense,-5,PKR,$long\n" +
                "05/03/2026,Expense,-6,Rs,\n" +
                "05/03/2026,Expense,7,PKR,refund\n" +
                "05/03/2026,Expense,-8,USD,\n" +
                "05/03/2026,Expense,1.2345,PKR,\n" +
                "05/03/2027,Expense,-9,PKR,\n" +
                "05/03/2026,Barter,-9,PKR,\n",
        )
        assertEquals(listOf(500L, 600L), result.rows.map { it.amountPaisa })
        assertEquals(200, result.rows.first().note!!.length)
        assertEquals(1, result.shortened)
        assertEquals(
            listOf(
                CsvBadRow(4, CsvRowError.SIGN),
                CsvBadRow(5, CsvRowError.CURRENCY),
                CsvBadRow(6, CsvRowError.AMOUNT),
                CsvBadRow(7, CsvRowError.FUTURE_DATE),
                CsvBadRow(8, CsvRowError.TYPE),
            ),
            result.badRows,
        )
    }

    @Test
    fun aFileAllInAnotherCurrencyIsRefused() {
        val text = "Date,Amount,Currency\n05/03/2026,5,USD\n"
        val result = readCsv(text, Currency.PKR, today, asked(text).suggested)
        assertEquals(CsvReadResult.Failed(CsvFileError.WrongCurrency("USD")), result)
    }

    @Test
    fun excelEncodingsAndSeparatorLine() {
        val text = "sep=;\nDate;Amount;Note\n05/03/2026;-1;Café\n"
        val utf16 = byteArrayOf(-1, -2) + text.toByteArray(Charsets.UTF_16LE)
        val windows = text.toByteArray(charset("windows-1252"))
        for (bytes in listOf(utf16, windows, text.toByteArray())) {
            val decoded = (decode(bytes) as CsvText.Read).text
            assertEquals("Café", read(decoded).rows.single().note)
        }
        assertEquals(CsvText.Failed(CsvFileError.NotCsv), decode("PK\u0003\u0004rest".toByteArray()))
    }
}
