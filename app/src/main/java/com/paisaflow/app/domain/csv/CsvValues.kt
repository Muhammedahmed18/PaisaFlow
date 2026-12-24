package com.paisaflow.app.domain.csv

import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.money.MAX_AMOUNT_PAISA
import java.math.BigDecimal
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime

// Reading the dates, times and amounts that other apps and banks write.

/** Which number comes first in a date such as 03/04/2026. */
enum class DateOrder { DAY_FIRST, MONTH_FIRST }

/** What separates whole units from paisa. The other mark may group the thousands. */
enum class DecimalMark { POINT, COMMA }

private val TIME_OF_DAY = Regex(
    """(?<![0-9])([0-9]{1,2}):([0-9]{2})(?::[0-9]{2}(?:\.[0-9]+)?)?(?:\s*([AaPp])\.?[Mm]\.?)?""" +
        """(?:\s*(?:Z|GMT|UTC)?\s*(?:[+-][0-9]{2}:?[0-9]{2})?)?""",
)
private val WEEKDAY = Regex("""^(?:mon|tue|wed|thu|fri|sat|sun)[a-z]*\.?,?\s+""", RegexOption.IGNORE_CASE)
private val YEAR_FIRST = Regex("""([0-9]{4})[-/. ]([0-9]{1,2})[-/. ]([0-9]{1,2})""")
private val COMPACT = Regex("""([0-9]{4})([0-9]{2})([0-9]{2})""")
private val TWO_NUMBERS = Regex("""([0-9]{1,2})[-/. ]([0-9]{1,2})[-/. ]([0-9]{4}|[0-9]{2})""")
private val DAY_NAME_YEAR =
    Regex("""([0-9]{1,2})(?:st|nd|rd|th)?[-/ ]+([A-Za-z]{3,9})\.?,?[-/ ]+'?([0-9]{4}|[0-9]{2})""")
private val NAME_DAY_YEAR =
    Regex("""([A-Za-z]{3,9})\.?[-/ ]+([0-9]{1,2})(?:st|nd|rd|th)?,?[-/ ]+'?([0-9]{4}|[0-9]{2})""")
private val MONTHS = listOf(
    "january", "february", "march", "april", "may", "june",
    "july", "august", "september", "october", "november", "december",
)

/** The date part of a cell that may also hold a time. */
private fun datePart(text: String): String = text.trim()
    .replace(WEEKDAY, "")
    .replace(TIME_OF_DAY, "")
    .trim()
    .removeSuffix("T")
    .removeSuffix(" at")
    .trim()
    .removeSuffix(",")
    .trim()

/** The time written in [text], or null if there is none or it is not a real time of day. */
internal fun readTimeOfDay(text: String): LocalTime? {
    val match = TIME_OF_DAY.find(text) ?: return null
    val (hourText, minuteText, half) = match.destructured
    var hour = hourText.toInt()
    if (half.isNotEmpty()) {
        if (hour !in 1..12) return null
        hour = hour % 12 + if (half.equals("p", ignoreCase = true)) 12 else 0
    }
    val minute = minuteText.toInt()
    return if (hour <= 23 && minute <= 59) LocalTime.of(hour, minute) else null
}

/** [order] settles dates written with two numbers. Null if [text] is not a date. */
internal fun readAnyDate(text: String, order: DateOrder): LocalDate? {
    val date = datePart(text)
    YEAR_FIRST.matchEntire(date)?.destructured?.let { (year, month, day) -> return dateOf(year, month, day) }
    COMPACT.matchEntire(date)?.destructured?.let { (year, month, day) -> return dateOf(year, month, day) }
    TWO_NUMBERS.matchEntire(date)?.destructured?.let { (first, second, year) ->
        return if (order == DateOrder.DAY_FIRST) dateOf(year, second, first) else dateOf(year, first, second)
    }
    DAY_NAME_YEAR.matchEntire(date)?.destructured?.let { (day, month, year) ->
        return dateOf(year, monthNumber(month) ?: return null, day)
    }
    NAME_DAY_YEAR.matchEntire(date)?.destructured?.let { (month, day, year) ->
        return dateOf(year, monthNumber(month) ?: return null, day)
    }
    return null
}

private fun monthNumber(name: String): String? {
    val lower = name.lowercase()
    val index = MONTHS.indexOfFirst { it.startsWith(lower) || (lower == "sept" && it == "september") }
    return if (index < 0) null else (index + 1).toString()
}

private fun dateOf(year: String, month: String, day: String): LocalDate? = try {
    val full = year.toInt().let { if (year.length == 2) 2000 + it else it }
    if (full !in 1900..2200) null else LocalDate.of(full, month.toInt(), day.toInt())
} catch (e: DateTimeException) {
    null
}

/** The order the dates of a column are written in, and whether the file leaves it open. */
internal fun detectDateOrder(values: Sequence<String>): Pair<DateOrder, Boolean> {
    var dayFirst = false
    var monthFirst = false
    var undecided = false
    for (value in values) {
        val match = TWO_NUMBERS.matchEntire(datePart(value)) ?: continue
        val first = match.groupValues[1].toInt()
        val second = match.groupValues[2].toInt()
        if (first > 12) dayFirst = true
        if (second > 12) monthFirst = true
        if (first != second) undecided = true
    }
    return when {
        dayFirst && !monthFirst -> DateOrder.DAY_FIRST to false
        monthFirst && !dayFirst -> DateOrder.MONTH_FIRST to false
        else -> DateOrder.DAY_FIRST to (undecided || (dayFirst && monthFirst))
    }
}

/** An amount without its sign, and the sign it was written with: null if it had none. */
internal data class SignedAmount(val paisa: Long, val negative: Boolean?)

private val CURRENCY_WORDS = Regex("""(?i)pkr|usd|eur|gbp|aed|sar|rs\.?|₨|\$|€|£|﷼""")
private val DR_CR = Regex("""(?i)(dr|cr)\.?$""")
private val SPACES = Regex("""[\s\u00A0\u2007\u202F'’]""")

/** The digits and marks of an amount, with its sign taken off. */
private fun bareAmount(text: String): Pair<String, Boolean?> {
    var value = text.replace('−', '-').replace(CURRENCY_WORDS, "").replace(SPACES, "")
    var negative: Boolean? = null
    DR_CR.find(value)?.let {
        negative = it.groupValues[1].equals("dr", ignoreCase = true)
        value = value.removeRange(it.range)
    }
    if (value.startsWith('(') && value.endsWith(')') && value.length > 2) {
        negative = true
        value = value.substring(1, value.length - 1)
    }
    when {
        value.startsWith('-') || value.endsWith('-') -> {
            negative = true
            value = value.removePrefix("-").removeSuffix("-")
        }
        value.startsWith('+') -> {
            negative = false
            value = value.removePrefix("+")
        }
    }
    return value to negative
}

private fun grouped(group: Char): String {
    val mark = Regex.escape(group.toString())
    // Thousands (1,234,567) or the South Asian way (12,34,567).
    return """(?:[0-9]{1,3}(?:$mark[0-9]{3})+|[0-9]{1,2}(?:$mark[0-9]{2})*$mark[0-9]{3}|[0-9]*)"""
}

private val POINT_AMOUNT = Regex(grouped(',') + """(?:\.[0-9]*)?""")
private val COMMA_AMOUNT = Regex(grouped('.') + """(?:,[0-9]*)?""")

/** Null if [text] is not an amount, has a fraction of a paisa, or is too large. Nothing is rounded. */
internal fun readAmount(text: String, mark: DecimalMark): SignedAmount? {
    val (value, negative) = bareAmount(text.trim())
    val pattern = if (mark == DecimalMark.POINT) POINT_AMOUNT else COMMA_AMOUNT
    if (value.none { it in '0'..'9' } || !pattern.matches(value)) return null
    val plain = if (mark == DecimalMark.POINT) {
        value.replace(",", "")
    } else {
        value.replace(".", "").replace(',', '.')
    }
    val paisa = BigDecimal(plain).movePointRight(2)
    if (paisa.stripTrailingZeros().scale() > 0 || paisa > BigDecimal.valueOf(MAX_AMOUNT_PAISA)) return null
    return SignedAmount(paisa.longValueExact(), negative)
}

/** The decimal mark of a column's amounts, and whether the file leaves it open. */
internal fun detectDecimalMark(values: Sequence<String>): Pair<DecimalMark, Boolean> {
    var point = 0
    var comma = 0
    // A single mark before three digits, as in 1,250: usually thousands, but not proof.
    var pointGroups = 0
    var commaGroups = 0
    for (text in values) {
        val value = bareAmount(text.trim()).first
        val lastPoint = value.lastIndexOf('.')
        val lastComma = value.lastIndexOf(',')
        when {
            lastPoint >= 0 && lastComma >= 0 -> if (lastPoint > lastComma) point++ else comma++
            lastPoint >= 0 -> when {
                value.indexOf('.') != lastPoint -> comma++
                value.length - lastPoint - 1 == 3 -> pointGroups++
                else -> point++
            }
            lastComma >= 0 -> when {
                value.indexOf(',') != lastComma -> point++
                value.length - lastComma - 1 == 3 -> commaGroups++
                else -> comma++
            }
        }
    }
    return when {
        point > 0 || comma > 0 ->
            (if (comma > point) DecimalMark.COMMA else DecimalMark.POINT) to (point > 0 && comma > 0)
        pointGroups > commaGroups -> DecimalMark.COMMA to true
        else -> DecimalMark.POINT to (commaGroups > 0)
    }
}

/** Whether a currency cell names [currency]. An empty cell takes the app's. */
internal fun isCurrency(cell: String, currency: Currency): Boolean {
    val code = cell.trim().uppercase().removeSuffix(".")
    if (code.isEmpty() || code == currency.name) return true
    return when (currency) {
        Currency.PKR -> code == "RS" || code == "₨"
        Currency.USD -> code == "$"
        Currency.EUR -> code == "€"
        Currency.GBP -> code == "£"
        Currency.AED, Currency.SAR -> false
    }
}
