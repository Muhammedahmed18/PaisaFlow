package com.paisaflow.app.domain.csv

// Finding the header line and the columns of a file this app did not write.

/** What a column of another app's file can hold. */
enum class ImportField {
    DATE, TIME, AMOUNT, MONEY_OUT, MONEY_IN, TYPE, CATEGORY, SUBCATEGORY, ACCOUNT, TO_ACCOUNT, NOTE, CURRENCY,
}

/** How another app's file is read. The user sees this and may change it. */
data class ImportMapping(
    val columns: Map<ImportField, Int>,
    val dateOrder: DateOrder = DateOrder.DAY_FIRST,
    val decimalMark: DecimalMark = DecimalMark.POINT,
    /** What an amount with no sign and no type means. */
    val unsignedIsIncome: Boolean = false,
    /** Used where the file names no account. */
    val defaultAccount: String = "",
) {
    val isComplete: Boolean
        get() = ImportField.DATE in columns &&
            listOf(ImportField.AMOUNT, ImportField.MONEY_OUT, ImportField.MONEY_IN).any { it in columns }
}

/** One record and its row number, counted from 1 as a spreadsheet does. */
data class CsvLine(val number: Int, val cells: List<String>)

/** A file split into column names and records. */
data class CsvTable(
    /** Null where the file has no name for a column. */
    val names: List<String?>,
    val lines: List<CsvLine>,
)

/** The questions the file leaves open with this mapping. */
data class MappingQuestions(
    val dateOrder: Boolean = false,
    val decimalMark: Boolean = false,
    val direction: Boolean = false,
    val account: Boolean = false,
)

private val NAMES: Map<ImportField, List<String>> = mapOf(
    ImportField.DATE to listOf(
        "date", "transaction date", "trans date", "txn date", "posting date", "booking date", "value date",
        "date time", "datetime", "date and time", "timestamp", "expense date", "period", "created at", "day", "when",
    ),
    ImportField.TIME to listOf("time", "transaction time"),
    ImportField.AMOUNT to listOf(
        "amount", "transaction amount", "amt", "value", "sum", "total", "money", "price", "cost",
    ),
    ImportField.MONEY_OUT to listOf(
        "debit", "debit amount", "withdrawal", "withdrawals", "withdrawal amount", "money out", "paid out",
        "expense amount", "outflow", "expense",
    ),
    ImportField.MONEY_IN to listOf(
        "credit", "credit amount", "deposit", "deposits", "deposit amount", "money in", "paid in",
        "income amount", "inflow", "income",
    ),
    ImportField.TYPE to listOf(
        "type", "transaction type", "income expense", "expense income", "dr cr", "cr dr", "kind", "direction",
        "transaction",
    ),
    ImportField.CATEGORY to listOf("category", "category name", "categories"),
    ImportField.SUBCATEGORY to listOf("subcategory", "sub category"),
    ImportField.ACCOUNT to listOf(
        "account", "account name", "from account", "wallet", "source account", "payment method",
        "payment mode", "mode of payment",
    ),
    ImportField.TO_ACCOUNT to listOf(
        "to account", "to wallet", "destination account", "target account", "transfer to", "destination", "to",
    ),
    ImportField.NOTE to listOf(
        "note", "notes", "memo", "comment", "comments", "remarks", "description", "details", "narration",
        "particulars", "payee", "title", "merchant", "name",
    ),
    ImportField.CURRENCY to listOf("currency", "currency code", "ccy"),
)

private val BRACKETS = Regex("""\([^)]*\)|\[[^]]*]""")
private val NOT_A_WORD = Regex("""[^\p{L}\p{N}]+""")

/** "Amount (PKR)" and "Txn_Date" become "amount" and "txn date". */
private fun simpleName(name: String): String =
    name.replace(BRACKETS, " ").lowercase().replace(NOT_A_WORD, " ").trim()

internal fun knownNames(cells: List<String>): Int =
    cells.map(::simpleName).count { name -> NAMES.values.any { name in it } }

private const val HEADER_SEARCH = 30

private fun looksLikeDate(text: String) = readAnyDate(text, DateOrder.DAY_FIRST) != null ||
    readAnyDate(text, DateOrder.MONTH_FIRST) != null

private fun looksLikeAmount(text: String) =
    readAmount(text, DecimalMark.POINT) != null || readAmount(text, DecimalMark.COMMA) != null

/** Where the column names are: -1 if the file has none. Banks often put a few lines above them. */
private fun headerIndex(lines: List<List<String>>): Int {
    val top = lines.take(HEADER_SEARCH)
    val named = top.indexOfFirst { line ->
        val names = line.map(::simpleName)
        fun has(field: ImportField) = names.any { it in NAMES.getValue(field) }
        has(ImportField.DATE) &&
            (has(ImportField.AMOUNT) || has(ImportField.MONEY_OUT) || has(ImportField.MONEY_IN))
    }
    if (named >= 0) return named
    val firstRecord = top.indexOfFirst { line ->
        line.any(::looksLikeDate) && line.any { !looksLikeDate(it) && looksLikeAmount(it) }
    }
    if (firstRecord < 0) return lines.indexOfFirst { line -> line.count { it.isNotBlank() } > 1 }.coerceAtLeast(0)
    val above = firstRecord - 1
    return if (above >= 0 && lines[above].count { it.isNotBlank() } > 1) above else -1
}

internal fun tableOf(lines: List<List<String>>): CsvTable {
    val header = headerIndex(lines)
    val records = lines.mapIndexed { index, cells -> CsvLine(index + 1, cells.map { it.trim() }) }
        .drop(header + 1)
        .filter { line -> line.cells.any { it.isNotEmpty() } }
    val width = maxOf(lines.getOrNull(header)?.size ?: 0, records.maxOfOrNull { it.cells.size } ?: 0)
    val names = (0 until width).map { column ->
        lines.getOrNull(header)?.getOrNull(column)?.trim()?.takeIf { it.isNotEmpty() }
    }
    return CsvTable(names, records)
}

private const val SAMPLE = 500

private fun CsvTable.values(column: Int): Sequence<String> =
    lines.asSequence().map { it.cells.getOrNull(column).orEmpty() }.filter { it.isNotEmpty() }

private fun CsvTable.mostly(column: Int, test: (String) -> Boolean): Boolean {
    val sample = values(column).take(SAMPLE).toList()
    return sample.isNotEmpty() && sample.count(test) * 5 >= sample.size * 4
}

/** The app's best guess, which the user then confirms. */
internal fun guessMapping(table: CsvTable, defaultAccount: String): ImportMapping {
    val columns = LinkedHashMap<ImportField, Int>()
    val names = table.names.map { it?.let(::simpleName).orEmpty() }
    for ((field, wanted) in NAMES) {
        val column = wanted.firstNotNullOfOrNull { name ->
            names.indices.firstOrNull { names[it] == name && it !in columns.values }
                // A "type" column of bank codes says nothing about income or expense.
                ?.takeIf { field != ImportField.TYPE || table.mostly(it) { word -> typeOf(word) != null } }
        }
        if (column != null) columns[field] = column
    }
    // Separate columns for money out and in are used only as a pair when there is an amount column.
    if (ImportField.MONEY_OUT in columns && ImportField.MONEY_IN in columns) {
        columns.remove(ImportField.AMOUNT)
    } else if (ImportField.AMOUNT in columns) {
        columns.remove(ImportField.MONEY_OUT)
        columns.remove(ImportField.MONEY_IN)
    }
    if (ImportField.DATE !in columns) {
        table.names.indices.firstOrNull { it !in columns.values && table.mostly(it, ::looksLikeDate) }
            ?.let { columns[ImportField.DATE] = it }
    }
    if (listOf(ImportField.AMOUNT, ImportField.MONEY_OUT, ImportField.MONEY_IN).none { it in columns }) {
        // Only when there is no doubt: a second column of numbers may be a running balance.
        table.names.indices.filter { it !in columns.values && table.mostly(it, ::looksLikeAmount) }
            .singleOrNull()
            ?.let { columns[ImportField.AMOUNT] = it }
    }
    return withFormats(table, ImportMapping(columns, defaultAccount = defaultAccount))
}

private fun CsvTable.amounts(mapping: ImportMapping): Sequence<String> =
    listOf(ImportField.AMOUNT, ImportField.MONEY_OUT, ImportField.MONEY_IN)
        .mapNotNull { mapping.columns[it] }
        .asSequence()
        .flatMap { values(it) }

private fun CsvTable.dates(mapping: ImportMapping): Sequence<String> =
    mapping.columns[ImportField.DATE]?.let { values(it) } ?: emptySequence()

private fun CsvTable.hasMinus(mapping: ImportMapping): Boolean =
    amounts(mapping).any { readAmount(it, mapping.decimalMark)?.negative == true }

/** [mapping] with the date and number formats its columns are written in. */
fun withFormats(table: CsvTable, mapping: ImportMapping): ImportMapping {
    val read = mapping.copy(
        dateOrder = detectDateOrder(table.dates(mapping)).first,
        decimalMark = detectDecimalMark(table.amounts(mapping)).first,
    )
    // With some amounts marked as money out, the plain ones are money in.
    return read.copy(unsignedIsIncome = table.hasMinus(read))
}

fun questionsFor(table: CsvTable, mapping: ImportMapping): MappingQuestions {
    val account = mapping.columns[ImportField.ACCOUNT]
    val fromSign = ImportField.AMOUNT in mapping.columns && ImportField.TYPE !in mapping.columns
    return MappingQuestions(
        dateOrder = detectDateOrder(table.dates(mapping)).second,
        decimalMark = detectDecimalMark(table.amounts(mapping)).second,
        direction = fromSign,
        account = account == null || table.lines.any { it.cells.getOrNull(account).isNullOrEmpty() },
    )
}
