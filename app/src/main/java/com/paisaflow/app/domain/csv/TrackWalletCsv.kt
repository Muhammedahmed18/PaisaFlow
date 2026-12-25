package com.paisaflow.app.domain.csv

import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.MAX_ACCOUNT_NAME_LENGTH
import com.paisaflow.app.domain.model.MAX_CATEGORY_NAME_LENGTH
import com.paisaflow.app.domain.model.MAX_NOTE_LENGTH
import com.paisaflow.app.domain.money.AmountParseResult
import com.paisaflow.app.domain.money.parsePkr
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

// The export of the TrackWallet app:
// Date,Transaction,Account,Currency,Amount,Amount_PKR,Category,Subcategory,Note
// Money out is negative. A transfer is two rows with the same date: one out, one in.

private const val NO_CATEGORY = "Other"

internal fun isTrackWallet(header: List<String>): Boolean =
    "type" !in header && header.containsAll(listOf("date", "transaction", "account", "amount", "amount_pkr"))

private class TransferLeg(
    val number: Int,
    val date: LocalDateTime,
    val paisa: Long,
    val isOut: Boolean,
    val account: String,
    val note: String?,
)

internal fun readTrackWalletCsv(
    lines: List<List<String>>,
    header: List<String>,
    currency: Currency,
    today: LocalDate,
): CsvReadResult {
    // Kept with their row numbers, so that a transfer takes the place of its first row.
    val rows = mutableListOf<Pair<Int, CsvRow>>()
    val bad = mutableListOf<CsvBadRow>()
    val legs = mutableListOf<TransferLeg>()
    var count = 0

    for (index in 1 until lines.size) {
        val line = lines[index]
        if (line.all { it.isBlank() }) continue
        if (++count > MAX_CSV_ROWS) return CsvReadResult.Failed(CsvFileError.TooLarge)
        val number = index + 1

        fun cell(name: String): String =
            header.indexOf(name).let { line.getOrNull(it)?.trim().orEmpty() }

        // Amount is in the row's own currency. TrackWallet also gives every row in rupees.
        val code = cell("currency")
        val amountText = when {
            code.isEmpty() || code.equals(currency.name, ignoreCase = true) -> cell("amount")
            currency == Currency.PKR && cell("amount_pkr").isNotEmpty() -> cell("amount_pkr")
            else -> return CsvReadResult.Failed(CsvFileError.WrongCurrency(code.uppercase()))
        }

        try {
            val kind = cell("transaction").lowercase()
            if (kind != "expense" && kind != "income" && kind != "transfer") {
                throw BadRow(CsvRowError.TYPE)
            }

            val isOut = amountText.startsWith('-')
            val amount = parsePkr(amountText.removePrefix("-")) as? AmountParseResult.Valid
                ?: throw BadRow(CsvRowError.AMOUNT)
            if ((kind == "expense" && !isOut) || (kind == "income" && isOut)) {
                throw BadRow(CsvRowError.SIGN)
            }

            val date = readDateTime(cell("date"))
            if (date.toLocalDate() > today) throw BadRow(CsvRowError.FUTURE_DATE)

            val account = cell("account")
            if (account.isEmpty()) throw BadRow(CsvRowError.ACCOUNT_MISSING)
            if (account.length > MAX_ACCOUNT_NAME_LENGTH) throw BadRow(CsvRowError.NAME_TOO_LONG)

            val note = cell("note").takeIf { it.isNotEmpty() }
            if (note != null && note.length > MAX_NOTE_LENGTH) throw BadRow(CsvRowError.NOTE_TOO_LONG)

            if (kind == "transfer") {
                legs.add(TransferLeg(number, date, amount.paisa, isOut, account, note))
            } else {
                // "Restaurant" under "Food & Drinks". A row with only one of the two has no parent.
                val under = cell("subcategory")
                val category = cell("category").ifEmpty { under }.ifEmpty { NO_CATEGORY }
                val subcategory = under.takeIf { it.isNotEmpty() && nameKey(it) != nameKey(category) }
                if (maxOf(category.length, subcategory?.length ?: 0) > MAX_CATEGORY_NAME_LENGTH) {
                    throw BadRow(CsvRowError.NAME_TOO_LONG)
                }
                rows.add(
                    number to CsvRow(
                        type = if (kind == "income") CsvRowType.INCOME else CsvRowType.EXPENSE,
                        amountPaisa = amount.paisa,
                        account = account,
                        date = date.toLocalDate(),
                        time = date.timeOrNull(),
                        category = category,
                        subcategory = subcategory,
                        note = note,
                    ),
                )
            }
        } catch (e: BadRow) {
            bad.add(CsvBadRow(number, e.error))
        }
    }

    for (group in legs.groupBy { it.date to it.paisa }.values) {
        val ins = group.filterNot { it.isOut }.toMutableList()
        for (out in group.filter { it.isOut }) {
            val match = ins.firstOrNull { nameKey(it.account) != nameKey(out.account) }
            if (match == null) {
                bad.add(CsvBadRow(out.number, CsvRowError.TRANSFER_PAIR))
                continue
            }
            ins.remove(match)
            rows.add(
                minOf(out.number, match.number) to CsvRow(
                    type = CsvRowType.TRANSFER,
                    amountPaisa = out.paisa,
                    account = out.account,
                    date = out.date.toLocalDate(),
                    time = out.date.timeOrNull(),
                    toAccount = match.account,
                    note = out.note ?: match.note,
                ),
            )
        }
        ins.forEach { bad.add(CsvBadRow(it.number, CsvRowError.TRANSFER_PAIR)) }
    }

    if (rows.isEmpty() && bad.isEmpty()) return CsvReadResult.Failed(CsvFileError.Empty)
    return CsvReadResult.Read(
        // The file is newest first, and an import adds oldest first.
        rows = rows.sortedByDescending { it.first }.map { it.second },
        badRows = bad.sortedBy { it.number },
        fromTrackWallet = true,
    )
}

/** A date such as 2026-12-04T16:15:00, or the date alone. */
private fun readDateTime(text: String): LocalDateTime = try {
    if ('T' in text) {
        LocalDateTime.parse(text).truncatedTo(ChronoUnit.MINUTES)
    } else {
        LocalDate.parse(text).atStartOfDay()
    }
} catch (e: DateTimeException) {
    throw BadRow(CsvRowError.DATE)
}

/** Exactly midnight is how a row without a time comes out. */
private fun LocalDateTime.timeOrNull(): LocalTime? = toLocalTime().takeIf { it != LocalTime.MIDNIGHT }
