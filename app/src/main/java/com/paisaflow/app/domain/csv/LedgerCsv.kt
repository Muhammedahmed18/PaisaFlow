package com.paisaflow.app.domain.csv

import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.MAX_ACCOUNT_NAME_LENGTH
import com.paisaflow.app.domain.model.MAX_CATEGORY_NAME_LENGTH
import com.paisaflow.app.domain.model.MAX_NOTE_LENGTH
import com.paisaflow.app.domain.money.AmountParseResult
import com.paisaflow.app.domain.money.parsePkr
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime

/** The most rows an import reads, far above what a person records in many years. */
const val MAX_CSV_ROWS = 100_000

private val COLUMNS = listOf(
    "type", "date", "time", "amount", "currency", "account", "to_account", "category", "subcategory", "note", "left_out",
)
internal val REQUIRED_LEDGER_COLUMNS = listOf("type", "date", "amount", "account")

enum class CsvRowType { OPENING, INCOME, EXPENSE, TRANSFER }

/** One record of the file. Text is as the user sees it, without the formula guard. */
data class CsvRow(
    val type: CsvRowType,
    val amountPaisa: Long,
    val account: String,
    /** Null on opening balance rows only. */
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    /** Transfers only. */
    val toAccount: String? = null,
    /** Income and expenses only. */
    val category: String? = null,
    val note: String? = null,
    /** Opening balance rows only. */
    val leftOut: Boolean = false,
    /** Set when the entry is in a subcategory of [category]. */
    val subcategory: String? = null,
) {
    /** The category the entry is filed under: the subcategory when there is one. */
    val leafCategory: String? get() = subcategory ?: category
}

enum class CsvRowError {
    TYPE,
    DATE,
    FUTURE_DATE,
    TIME,
    AMOUNT,
    ACCOUNT_MISSING,
    TO_ACCOUNT_MISSING,
    SAME_ACCOUNT,
    CATEGORY_MISSING,
    NAME_TOO_LONG,
    NOTE_TOO_LONG,
    LEFT_OUT,
    SECOND_OPENING,

    /** TrackWallet files only: the amount's sign does not fit the kind of entry. */
    SIGN,

    /** TrackWallet files only: a transfer row without its other half. */
    TRANSFER_PAIR,

    /** Other apps' files only: the row is in another currency. */
    CURRENCY,
}

/** [number] counts from 1 at the header, as a spreadsheet numbers its rows. */
data class CsvBadRow(val number: Int, val error: CsvRowError)

/** Why none of the file could be read. */
sealed interface CsvFileError {
    data object Unreadable : CsvFileError
    data object TooLarge : CsvFileError
    data object NotCsv : CsvFileError
    data object Empty : CsvFileError
    data class WrongCurrency(val found: String) : CsvFileError
}

sealed interface CsvReadResult {
    data class Failed(val error: CsvFileError) : CsvReadResult
    data class Read(
        val rows: List<CsvRow>,
        val badRows: List<CsvBadRow>,
        /** The file is another app's export, converted as it was read. */
        val fromTrackWallet: Boolean = false,
        /** Rows whose note or a name was cut to the app's limit. */
        val shortened: Int = 0,
    ) : CsvReadResult

    /** Another app's file, waiting for the user to confirm what its columns hold. */
    data class NeedsColumns(val table: CsvTable, val suggested: ImportMapping) : CsvReadResult
}

/** Matches names the way the database does: ASCII letters ignore case. */
fun nameKey(name: String): String =
    buildString { name.forEach { append(if (it in 'A'..'Z') it + 32 else it) } }

/** The whole file, with a byte order mark so that spreadsheets read it as UTF-8. */
fun writeLedgerCsv(rows: List<CsvRow>, currency: Currency): String = buildString {
    append('\uFEFF')
    append(csvLine(COLUMNS))
    rows.forEach { row ->
        append(
            csvLine(
                listOf(
                    row.type.name.lowercase(),
                    row.date?.toString().orEmpty(),
                    row.time?.let { "%02d:%02d".format(java.util.Locale.ROOT, it.hour, it.minute) }.orEmpty(),
                    plainAmount(row.amountPaisa),
                    currency.name,
                    guardText(row.account),
                    guardText(row.toAccount.orEmpty()),
                    guardText(row.category.orEmpty()),
                    guardText(row.subcategory.orEmpty()),
                    guardText(row.note.orEmpty()),
                    if (row.type != CsvRowType.OPENING) "" else if (row.leftOut) "yes" else "no",
                ),
            ),
        )
    }
}

private fun plainAmount(paisa: Long): String =
    java.math.BigDecimal.valueOf(paisa, 2).toPlainString()

/** The rows of a file in this app's own layout. [header] is its first line, in lower case. */
internal fun readLedgerLines(
    lines: List<List<String>>,
    header: List<String>,
    currency: Currency,
    today: LocalDate,
): CsvReadResult {
    val rows = mutableListOf<CsvRow>()
    val bad = mutableListOf<CsvBadRow>()
    val openings = mutableSetOf<String>()
    for (index in 1 until lines.size) {
        val line = lines[index]
        // Spreadsheets often leave rows of empty cells at the end.
        if (line.all { it.isBlank() }) continue
        if (rows.size + bad.size >= MAX_CSV_ROWS) return failed(CsvFileError.TooLarge)

        fun cell(name: String): String =
            header.indexOf(name).let { line.getOrNull(it)?.trim().orEmpty() }

        val code = cell("currency")
        if (code.isNotEmpty() && !code.equals(currency.name, ignoreCase = true)) {
            return failed(CsvFileError.WrongCurrency(code.uppercase()))
        }

        try {
            val row = readRow(::cell, today)
            if (row.type == CsvRowType.OPENING && !openings.add(nameKey(row.account))) {
                throw BadRow(CsvRowError.SECOND_OPENING)
            }
            rows.add(row)
        } catch (e: BadRow) {
            bad.add(CsvBadRow(index + 1, e.error))
        }
    }
    if (rows.isEmpty() && bad.isEmpty()) return failed(CsvFileError.Empty)
    return CsvReadResult.Read(rows, bad)
}

internal class BadRow(val error: CsvRowError) : Exception()

private fun failed(error: CsvFileError) = CsvReadResult.Failed(error)

private val DATE = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
private val TIME = Regex("([0-9]{1,2}):([0-9]{2})(?::00)?")

private fun readRow(cell: (String) -> String, today: LocalDate): CsvRow {
    val type = CsvRowType.entries.firstOrNull { it.name.equals(cell("type"), ignoreCase = true) }
        ?: throw BadRow(CsvRowError.TYPE)
    val opening = type == CsvRowType.OPENING

    // Only an opening balance can be below zero: it is worked out from the balance the user gives.
    val amountText = cell("amount")
    val below = opening && amountText.startsWith('-')
    val parsed = parsePkr(if (below) amountText.drop(1) else amountText, allowZero = opening)
        as? AmountParseResult.Valid ?: throw BadRow(CsvRowError.AMOUNT)
    val amountPaisa = if (below) -parsed.paisa else parsed.paisa

    fun name(column: String, missing: CsvRowError, max: Int): String {
        val value = unguardText(cell(column)).trim()
        if (value.isEmpty()) throw BadRow(missing)
        if (value.length > max) throw BadRow(CsvRowError.NAME_TOO_LONG)
        return value
    }

    val account = name("account", CsvRowError.ACCOUNT_MISSING, MAX_ACCOUNT_NAME_LENGTH)

    if (opening) {
        val leftOut = when (cell("left_out").lowercase()) {
            "yes" -> true
            "no", "" -> false
            else -> throw BadRow(CsvRowError.LEFT_OUT)
        }
        return CsvRow(type, amountPaisa, account, leftOut = leftOut)
    }

    val date = readDate(cell("date"))
    if (date > today) throw BadRow(CsvRowError.FUTURE_DATE)
    val time = cell("time").takeIf { it.isNotEmpty() }?.let(::readTime)
    val note = unguardText(cell("note")).trim().takeIf { it.isNotEmpty() }
    if (note != null && note.length > MAX_NOTE_LENGTH) throw BadRow(CsvRowError.NOTE_TOO_LONG)

    var toAccount: String? = null
    var category: String? = null
    var subcategory: String? = null
    if (type == CsvRowType.TRANSFER) {
        toAccount = name("to_account", CsvRowError.TO_ACCOUNT_MISSING, MAX_ACCOUNT_NAME_LENGTH)
        if (nameKey(toAccount) == nameKey(account)) throw BadRow(CsvRowError.SAME_ACCOUNT)
    } else {
        category = name("category", CsvRowError.CATEGORY_MISSING, MAX_CATEGORY_NAME_LENGTH)
        if (unguardText(cell("subcategory")).isNotBlank()) {
            subcategory = name("subcategory", CsvRowError.CATEGORY_MISSING, MAX_CATEGORY_NAME_LENGTH)
                .takeIf { nameKey(it) != nameKey(category) }
        }
    }
    return CsvRow(
        type, amountPaisa, account, date, time, toAccount, category, note,
        subcategory = subcategory,
    )
}

private fun readDate(text: String): LocalDate {
    if (!DATE.matches(text)) throw BadRow(CsvRowError.DATE)
    return try {
        LocalDate.parse(text)
    } catch (e: DateTimeException) {
        throw BadRow(CsvRowError.DATE)
    }
}

private fun readTime(text: String): LocalTime {
    val match = TIME.matchEntire(text) ?: throw BadRow(CsvRowError.TIME)
    val (hour, minute) = match.destructured
    if (hour.toInt() > 23 || minute.toInt() > 59) throw BadRow(CsvRowError.TIME)
    return LocalTime.of(hour.toInt(), minute.toInt())
}
