package com.paisaflow.app.domain.csv

/** The file is not well-formed CSV: a quoted cell is never closed. */
class MalformedCsvException : IllegalArgumentException("A quoted cell is never closed")

/**
 * Reads delimited text in the manner of RFC 4180: cells may be quoted, and a quoted cell may hold commas,
 * line breaks and doubled quotes. A leading byte order mark is ignored.
 */
fun parseCsv(
    text: String,
    delimiter: Char = ',',
    /** Stops after this many rows. */
    maxRows: Int = Int.MAX_VALUE,
): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var index = if (text.startsWith('\uFEFF')) 1 else 0

    fun endCell() {
        row.add(cell.toString())
        cell.clear()
    }

    fun endRow() {
        endCell()
        rows.add(row)
        row = mutableListOf()
    }

    while (index < text.length && rows.size < maxRows) {
        val char = text[index]
        when {
            quoted && char == '"' && text.getOrNull(index + 1) == '"' -> {
                cell.append('"')
                index++
            }
            quoted && char == '"' -> quoted = false
            quoted -> cell.append(char)
            char == '"' && cell.isEmpty() -> quoted = true
            char == delimiter -> endCell()
            char == '\r' || char == '\n' -> {
                if (char == '\r' && text.getOrNull(index + 1) == '\n') index++
                endRow()
            }
            else -> cell.append(char)
        }
        index++
    }
    if (rows.size >= maxRows) return rows
    if (quoted) throw MalformedCsvException()
    if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
    return rows
}

/** One line of CSV, ending in CR LF. */
fun csvLine(cells: List<String>): String = cells.joinToString(",", postfix = "\r\n") { cell ->
    if (cell.any { it == ',' || it == '"' || it == '\r' || it == '\n' }) {
        "\"" + cell.replace("\"", "\"\"") + "\""
    } else {
        cell
    }
}

// What makes a spreadsheet treat a cell as a formula, including the full-width forms.
private const val FORMULA_START = "[=+\\-@\\t\\r＝＋－＠]"
private val NEEDS_GUARD = Regex("^'*$FORMULA_START")
private val GUARDED = Regex("^'+$FORMULA_START")

/** Makes a spreadsheet show user text as text. [unguardText] gives back exactly what was passed. */
fun guardText(text: String): String = if (NEEDS_GUARD.containsMatchIn(text)) "'$text" else text

fun unguardText(text: String): String = if (GUARDED.containsMatchIn(text)) text.substring(1) else text
