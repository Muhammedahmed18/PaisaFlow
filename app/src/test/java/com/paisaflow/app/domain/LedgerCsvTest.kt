package com.paisaflow.app.domain

import com.paisaflow.app.domain.csv.CsvBadRow
import com.paisaflow.app.domain.csv.CsvFileError
import com.paisaflow.app.domain.csv.CsvReadResult
import com.paisaflow.app.domain.csv.CsvRow
import com.paisaflow.app.domain.csv.CsvRowError
import com.paisaflow.app.domain.csv.CsvRowType
import com.paisaflow.app.domain.csv.guardText
import com.paisaflow.app.domain.csv.parseCsv
import com.paisaflow.app.domain.csv.readLedgerCsv
import com.paisaflow.app.domain.csv.unguardText
import com.paisaflow.app.domain.csv.writeLedgerCsv
import com.paisaflow.app.domain.model.Currency
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LedgerCsvTest {
    private val today = LocalDate.of(2026, 12, 24)

    private fun read(text: String) = readLedgerCsv(text, Currency.PKR, today)

    private fun rows(text: String) = (read(text) as CsvReadResult.Read).rows

    private fun error(text: String) = (read(text) as CsvReadResult.Failed).error

    private val header = "type,date,time,amount,currency,account,to_account,category,note,left_out\n"

    @Test
    fun writtenRowsReadBackUnchanged() {
        val original = listOf(
            CsvRow(CsvRowType.OPENING, 0, "Cash"),
            CsvRow(CsvRowType.OPENING, 5_000_000, "Savings, \"old\"", leftOut = true),
            CsvRow(
                CsvRowType.EXPENSE, 125_050, "Cash", today, LocalTime.of(8, 5),
                category = "=Food", note = "line one\nline two, with \"quotes\"",
            ),
            CsvRow(CsvRowType.INCOME, 1, "@work", today, category = "+Bonus", note = "تنخواہ"),
            CsvRow(CsvRowType.TRANSFER, 99_999_999_999, "Cash", today, toAccount = "-Bank"),
        )
        assertEquals(original, rows(writeLedgerCsv(original, Currency.PKR)))
    }

    @Test
    fun formulaTextIsGuardedAndRestoredExactly() {
        listOf("=1+1", "+92 300", "-5", "@x", "'=quoted", "''+two", "\tt", "＝wide").forEach {
            assertNotEquals(it, guardText(it))
            assertEquals(it, unguardText(guardText(it)))
        }
        listOf("Food", "'quoted'", "a=b", "").forEach { assertEquals(it, guardText(it)) }
        val file = writeLedgerCsv(
            listOf(CsvRow(CsvRowType.EXPENSE, 100, "Cash", today, category = "Food", note = "=HYPERLINK(1)")),
            Currency.PKR,
        )
        assertEquals("'=HYPERLINK(1)", parseCsv(file)[1][8])
    }

    @Test
    fun columnsMayBeReorderedAndExtraOnesIgnored() {
        val text = "Account,Amount,Type,Date,Category,mine\r\nCash,\"1,250.50\",Expense,2026-12-01,Food,x\r\n,,,,,\r\n"
        assertEquals(
            listOf(CsvRow(CsvRowType.EXPENSE, 125_050, "Cash", LocalDate.of(2026, 12, 1), category = "Food")),
            rows(text),
        )
    }

    @Test
    fun badRowsAreReportedWithTheirSpreadsheetNumbers() {
        val text = header + listOf(
            "spend,2026-12-01,,5,,Cash,,Food,,",
            "expense,12/01/2026,,5,,Cash,,Food,,",
            "expense,2026-02-30,,5,,Cash,,Food,,",
            "expense,2026-12-25,,5,,Cash,,Food,,",
            "expense,2026-12-01,25:00,5,,Cash,,Food,,",
            "expense,2026-12-01,,\"12,50\",,Cash,,Food,,",
            "expense,2026-12-01,,-5,,Cash,,Food,,",
            "expense,2026-12-01,,0,,Cash,,Food,,",
            "expense,2026-12-01,,5,,,,Food,,",
            "expense,2026-12-01,,5,,Cash,,,,",
            "transfer,2026-12-01,,5,,Cash,,,,",
            "transfer,2026-12-01,,5,,Cash,cash,,,",
            "expense,2026-12-01,,5,,${"a".repeat(31)},,Food,,",
            "expense,2026-12-01,,5,,Cash,,Food,${"n".repeat(201)},",
            "opening,,,5,,Cash,,,,maybe",
            "opening,,,5,,Bank,,,,",
            "opening,,,6,,bank,,,,",
        ).joinToString("\n")
        val expected = listOf(
            CsvRowError.TYPE, CsvRowError.DATE, CsvRowError.DATE, CsvRowError.FUTURE_DATE,
            CsvRowError.TIME, CsvRowError.AMOUNT, CsvRowError.AMOUNT, CsvRowError.AMOUNT,
            CsvRowError.ACCOUNT_MISSING, CsvRowError.CATEGORY_MISSING, CsvRowError.TO_ACCOUNT_MISSING,
            CsvRowError.SAME_ACCOUNT, CsvRowError.NAME_TOO_LONG, CsvRowError.NOTE_TOO_LONG,
            CsvRowError.LEFT_OUT,
        ).mapIndexed { index, error -> CsvBadRow(index + 2, error) } +
            CsvBadRow(18, CsvRowError.SECOND_OPENING)
        assertEquals(expected, (read(text) as CsvReadResult.Read).badRows)
    }

    @Test
    fun filesThatCannotBeReadSayWhy() {
        assertEquals(CsvFileError.Empty, error(""))
        assertEquals(CsvFileError.Empty, error(header))
        assertEquals(CsvFileError.NotCsv, error(header + "expense,\"open"))
        assertEquals(CsvFileError.MissingColumns(listOf("amount", "account")), error("type,date\n"))
        assertEquals(
            CsvFileError.WrongCurrency("USD"),
            error(header + "expense,2026-12-01,,5,usd,Cash,,Food,,"),
        )
    }
}
