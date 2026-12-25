package com.paisaflow.app.domain.csv

import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.MAX_ACCOUNT_NAME_LENGTH
import com.paisaflow.app.domain.model.MAX_CATEGORY_NAME_LENGTH
import com.paisaflow.app.domain.model.MAX_NOTE_LENGTH
import java.time.LocalDate
import java.time.LocalTime

// Another app's file, read with the columns the user confirmed.

private const val NO_CATEGORY = "Other"

internal enum class TypeWord { INCOME, EXPENSE, TRANSFER, TRANSFER_OUT, TRANSFER_IN }

private val TYPE_WORDS: Map<String, TypeWord> = buildMap {
    listOf("expense", "expenses", "exp", "debit", "dr", "out", "outflow", "withdrawal", "spending", "spent", "payment", "moneyout", "-")
        .forEach { put(it, TypeWord.EXPENSE) }
    listOf("income", "incomes", "inc", "credit", "cr", "in", "inflow", "deposit", "earning", "received", "moneyin", "+")
        .forEach { put(it, TypeWord.INCOME) }
    listOf("transfer", "transfers", "xfer").forEach { put(it, TypeWord.TRANSFER) }
    put("transferout", TypeWord.TRANSFER_OUT)
    put("transferin", TypeWord.TRANSFER_IN)
}

private val NOT_TYPE_LETTERS = Regex("""[\s._/]""")

internal fun typeOf(text: String): TypeWord? {
    val word = text.lowercase().replace(NOT_TYPE_LETTERS, "")
    return TYPE_WORDS[word] ?: TYPE_WORDS[word.replace("-", "")]
}

private class Entry(
    val number: Int,
    val date: LocalDate,
    val time: LocalTime?,
    val paisa: Long,
    /** Null only for a transfer whose direction the file does not say. */
    val moneyIn: Boolean?,
    val transfer: Boolean,
    val account: String,
    val toAccount: String?,
    val category: String?,
    val subcategory: String?,
    val note: String?,
    /** For income and expenses named by a type column: whether the amount had a minus. */
    val typedSign: Boolean?,
)

internal fun readMappedCsv(
    table: CsvTable,
    mapping: ImportMapping,
    currency: Currency,
    today: LocalDate,
    existingAccounts: List<String>,
): CsvReadResult {
    if (table.lines.size > MAX_CSV_ROWS) return CsvReadResult.Failed(CsvFileError.TooLarge)
    if (table.lines.isEmpty()) return CsvReadResult.Failed(CsvFileError.Empty)

    val bad = mutableListOf<CsvBadRow>()
    val entries = mutableListOf<Entry>()
    val shortened = mutableSetOf<Int>()
    val otherCurrencies = mutableListOf<String>()
    val amountColumn = mapping.columns[ImportField.AMOUNT]
    val signed = amountColumn != null && table.lines.any {
        readAmount(it.cells.getOrNull(amountColumn).orEmpty(), mapping.decimalMark)?.negative == true
    }

    for (line in table.lines) {
        fun cell(field: ImportField): String =
            mapping.columns[field]?.let { line.cells.getOrNull(it) }?.trim().orEmpty()

        fun short(text: String, max: Int): String {
            if (text.length <= max) return text
            shortened.add(line.number)
            // Never between the two halves of an emoji.
            val end = if (text[max - 1].isHighSurrogate()) max - 1 else max
            return text.substring(0, end).trim()
        }

        try {
            val code = cell(ImportField.CURRENCY)
            if (!isCurrency(code, currency)) {
                otherCurrencies.add(code.uppercase())
                throw BadRow(CsvRowError.CURRENCY)
            }

            val dateText = cell(ImportField.DATE)
            val date = readAnyDate(dateText, mapping.dateOrder) ?: throw BadRow(CsvRowError.DATE)
            if (date > today) throw BadRow(CsvRowError.FUTURE_DATE)
            val timeText = cell(ImportField.TIME)
            val time = if (timeText.isEmpty()) {
                // Exactly midnight is how apps write a date that has no time.
                readTimeOfDay(dateText)?.takeIf { it != LocalTime.MIDNIGHT }
            } else {
                readTimeOfDay(timeText) ?: throw BadRow(CsvRowError.TIME)
            }

            fun amount(field: ImportField): SignedAmount? = cell(field).takeIf { it.isNotEmpty() }
                ?.let { readAmount(it, mapping.decimalMark) ?: throw BadRow(CsvRowError.AMOUNT) }

            val paisa: Long
            var negative: Boolean? = null
            var fromColumn: Boolean? = null
            if (amountColumn != null) {
                val value = amount(ImportField.AMOUNT) ?: throw BadRow(CsvRowError.AMOUNT)
                paisa = value.paisa
                negative = value.negative
            } else {
                val out = amount(ImportField.MONEY_OUT)?.paisa ?: 0
                val into = amount(ImportField.MONEY_IN)?.paisa ?: 0
                if (out != 0L && into != 0L) throw BadRow(CsvRowError.AMOUNT)
                paisa = if (out != 0L) out else into
                fromColumn = into != 0L
            }
            if (paisa == 0L) throw BadRow(CsvRowError.AMOUNT)

            val typeText = cell(ImportField.TYPE)
            val word = if (typeText.isEmpty()) null else typeOf(typeText) ?: throw BadRow(CsvRowError.TYPE)
            val toText = cell(ImportField.TO_ACCOUNT)
            val transfer = when (word) {
                TypeWord.TRANSFER, TypeWord.TRANSFER_OUT, TypeWord.TRANSFER_IN -> true
                null -> toText.isNotEmpty()
                else -> false
            }
            val moneyIn = when {
                word == TypeWord.INCOME || word == TypeWord.TRANSFER_IN -> true
                word == TypeWord.EXPENSE || word == TypeWord.TRANSFER_OUT -> false
                fromColumn != null -> fromColumn
                negative != null -> !negative
                // A plain amount beside negative ones is money in.
                transfer -> if (signed) true else null
                else -> mapping.unsignedIsIncome
            }

            val account = cell(ImportField.ACCOUNT).ifEmpty { mapping.defaultAccount.trim() }
            if (account.isEmpty()) throw BadRow(CsvRowError.ACCOUNT_MISSING)
            val under = cell(ImportField.SUBCATEGORY)
            val category = cell(ImportField.CATEGORY).ifEmpty { under }
            val subcategory = under.takeIf { it.isNotEmpty() && nameKey(it) != nameKey(category) }
            val note = cell(ImportField.NOTE)

            entries.add(
                Entry(
                    number = line.number,
                    date = date,
                    time = time,
                    paisa = paisa,
                    moneyIn = moneyIn,
                    transfer = transfer,
                    account = short(account, MAX_ACCOUNT_NAME_LENGTH),
                    toAccount = toText.takeIf { it.isNotEmpty() }?.let { short(it, MAX_ACCOUNT_NAME_LENGTH) },
                    category = category.takeIf { it.isNotEmpty() }?.let {
                        // In a transfer this cell may name the other account.
                        short(it, if (transfer) MAX_ACCOUNT_NAME_LENGTH else MAX_CATEGORY_NAME_LENGTH)
                    },
                    subcategory = subcategory?.let {
                        short(it, if (transfer) MAX_ACCOUNT_NAME_LENGTH else MAX_CATEGORY_NAME_LENGTH)
                    },
                    note = note.takeIf { it.isNotEmpty() }?.let { short(it, MAX_NOTE_LENGTH) },
                    typedSign = if (word != null && !transfer && amountColumn != null) negative == true else null,
                ),
            )
        } catch (e: BadRow) {
            bad.add(CsvBadRow(line.number, e.error))
        }
    }

    if (entries.isEmpty() && otherCurrencies.size == table.lines.size) {
        return CsvReadResult.Failed(CsvFileError.WrongCurrency(otherCurrencies.first()))
    }

    // A refund written as a negative expense must not be counted as spending: of one kind of entry,
    // the rows whose sign differs from the rest are reported.
    for (kind in listOf(true, false)) {
        val typed = entries.filter { it.typedSign != null && it.moneyIn == kind }
        val (minus, plus) = typed.partition { it.typedSign == true }
        if (minus.isEmpty() || plus.isEmpty()) continue
        // With as many of each, the usual way wins: spending with a minus, income without.
        val odd = when {
            plus.size < minus.size -> plus
            minus.size < plus.size -> minus
            else -> if (kind) minus else plus
        }
        odd.forEach { bad.add(CsvBadRow(it.number, CsvRowError.SIGN)) }
        entries.removeAll(odd.toSet())
    }

    val accounts = (entries.map { it.account } + existingAccounts + mapping.defaultAccount)
        .associateBy(::nameKey)
    val rows = mutableListOf<Pair<Int, CsvRow>>()

    fun add(entry: Entry) {
        rows.add(
            entry.number to CsvRow(
                type = if (entry.moneyIn == true) CsvRowType.INCOME else CsvRowType.EXPENSE,
                amountPaisa = entry.paisa,
                account = entry.account,
                date = entry.date,
                time = entry.time,
                category = entry.category?.take(MAX_CATEGORY_NAME_LENGTH)?.trim() ?: NO_CATEGORY,
                subcategory = entry.subcategory?.take(MAX_CATEGORY_NAME_LENGTH)?.trim(),
                note = entry.note,
            ),
        )
    }

    fun addTransfer(number: Int, from: String, to: String, entry: Entry, note: String?) {
        rows.add(
            number to CsvRow(
                CsvRowType.TRANSFER, entry.paisa, from, entry.date, entry.time, toAccount = to, note = note,
            ),
        )
    }

    val (transfers, plain) = entries.partition { it.transfer }
    plain.forEach(::add)

    for (group in transfers.groupBy { Triple(it.date, it.time, it.paisa) }.values) {
        val ins = group.filter { it.moneyIn == true }.toMutableList()
        val rest = group.filter { it.moneyIn != true }.toMutableList()
        // Two rows, one out and one in, are one transfer.
        for (out in rest.filter { it.moneyIn == false }) {
            val match = ins.firstOrNull {
                nameKey(it.account) != nameKey(out.account) &&
                    (out.toAccount == null || nameKey(out.toAccount) == nameKey(it.account))
            } ?: continue
            ins.remove(match)
            rest.remove(out)
            addTransfer(minOf(out.number, match.number), out.account, match.account, out, out.note ?: match.note)
        }
        for (entry in rest + ins) {
            val other = entry.toAccount ?: (entry.subcategory ?: entry.category)?.let { accounts[nameKey(it)] }
                ?.takeIf { nameKey(it) != nameKey(entry.account) }
            when {
                other != null && nameKey(other) == nameKey(entry.account) ->
                    bad.add(CsvBadRow(entry.number, CsvRowError.SAME_ACCOUNT))
                other != null && entry.moneyIn == true ->
                    addTransfer(entry.number, other, entry.account, entry, entry.note)
                other != null -> addTransfer(entry.number, entry.account, other, entry, entry.note)
                entry.moneyIn != null -> add(entry)
                else -> bad.add(CsvBadRow(entry.number, CsvRowError.TRANSFER_PAIR))
            }
        }
    }

    // An import adds oldest first, and many apps write the newest first.
    val inFileOrder = rows.sortedBy { it.first }
    val newestFirst = inFileOrder.size > 1 && inFileOrder.first().second.date!! > inFileOrder.last().second.date
    return CsvReadResult.Read(
        rows = (if (newestFirst) inFileOrder.asReversed() else inFileOrder).map { it.second },
        badRows = bad.sortedBy { it.number },
        shortened = shortened.size,
    )
}
