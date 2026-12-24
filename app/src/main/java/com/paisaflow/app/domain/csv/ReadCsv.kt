package com.paisaflow.app.domain.csv

import com.paisaflow.app.domain.model.Currency
import java.time.LocalDate

private val DELIMITERS = listOf('\t', ';', '|', ',')
private const val DETECT_ROWS = 50

/** The mark between cells: the one that gives known column names, then the most even rows. */
internal fun detectDelimiter(text: String): Char {
    val scores = DELIMITERS.associateWith { score(text, it) }
    val best = scores.maxBy { it.value }
    // With nothing to go on, a comma: the file is then reported as a comma-separated one.
    return if (best.value == 0L) ',' else best.key
}

private fun score(text: String, delimiter: Char): Long {
    val lines = try {
        parseCsv(text, delimiter, DETECT_ROWS)
    } catch (e: MalformedCsvException) {
        return 0
    }
    val widths = lines.map { it.size }.filter { it > 1 }.groupingBy { it }.eachCount()
    val usual = widths.maxByOrNull { it.value * 100 + it.key }
    val names = lines.take(30).maxOfOrNull(::knownNames) ?: 0
    // Names first, then how many rows agree, then how many columns they have.
    return (if (names > 1) names else 0) * 1_000_000L + (usual?.value ?: 0) * 1_000L + (usual?.key ?: 0)
}

/** Excel's own way of saying which mark a file uses. */
private val SEPARATOR_LINE = Regex("""^\uFEFF?"?sep=(.)"?(?=\r|\n|$)""", RegexOption.IGNORE_CASE)

/**
 * Reads a PaisaFlow or TrackWallet file as it is. Any other file needs [mapping], and without a
 * usable one the result asks for it. [today] is the latest date an entry may have.
 */
fun readCsv(
    text: String,
    currency: Currency,
    today: LocalDate,
    mapping: ImportMapping? = null,
    existingAccounts: List<String> = emptyList(),
): CsvReadResult {
    val separator = SEPARATOR_LINE.find(text)
    // The line is emptied rather than removed, so that row numbers stay true.
    val body = if (separator == null) text else text.substring(separator.range.last + 1)
    val delimiter = separator?.groupValues?.get(1)?.single() ?: detectDelimiter(body)
    val lines = try {
        parseCsv(body, delimiter)
    } catch (e: MalformedCsvException) {
        return CsvReadResult.Failed(CsvFileError.NotCsv)
    }
    if (lines.all { line -> line.all { it.isBlank() } }) return CsvReadResult.Failed(CsvFileError.Empty)

    val header = lines.first().map { it.trim().lowercase() }
    if (isTrackWallet(header)) return readTrackWalletCsv(lines, header, currency, today)
    if (REQUIRED_LEDGER_COLUMNS.all { it in header }) {
        // A file exported by this app names all its columns. A shorter one is taken as ours only
        // if every row of it reads that way: another app may use the same few names.
        val ours = "to_account" in header || "left_out" in header
        val result = readLedgerLines(lines, header, currency, today)
        if (ours || (result is CsvReadResult.Read && result.badRows.isEmpty())) return result
    }

    val table = tableOf(lines)
    if (table.lines.isEmpty()) return CsvReadResult.Failed(CsvFileError.Empty)
    return if (mapping != null && mapping.isComplete) {
        readMappedCsv(table, mapping, currency, today, existingAccounts)
    } else {
        CsvReadResult.NeedsColumns(table, mapping ?: guessMapping(table, existingAccounts.firstOrNull().orEmpty()))
    }
}
