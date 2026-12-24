package com.paisaflow.app.domain.money

/*
 * The rules of an amount field. The field holds plain digits ("1234567.5") and shows them with
 * commas ("1,234,567.5"), so the user never types a comma. Every amount field must use these.
 */

// As many rupee digits as MAX_AMOUNT_PAISA has, and two for paisa.
private val TYPED = Regex("""[0-9]{0,9}(?:\.[0-9]{0,2})?""")
private val PASTED_GROUPS = Regex("""[0-9]{1,3}(?:,[0-9]{3})+(?:\.[0-9]*)?""")

/**
 * What the field should hold after an edit leaves [text] in it, or null to refuse the edit and keep
 * the old text. A typed comma is refused. Pasted text may carry commas only in the right places, so
 * that "12,50" is never taken as 1250.
 */
fun acceptAmountInput(text: String): String? {
    val digits = if (PASTED_GROUPS.matches(text)) text.replace(",", "") else text
    if (!TYPED.matches(digits.dropExtraZeros())) return null
    return digits.dropExtraZeros()
}

/** "007" is 7, while "0" and "0.5" stay as they are. */
private fun String.dropExtraZeros(): String {
    var start = 0
    while (start < length - 1 && this[start] == '0' && this[start + 1] != '.') start++
    return substring(start)
}

/**
 * Where commas go in [digits]: a comma is shown before the character at each of these positions.
 * The field inserts them for display only, which lets it keep the cursor in the right place.
 */
fun amountCommaPositions(digits: String): List<Int> {
    val wholeLength = digits.indexOf('.').let { if (it < 0) digits.length else it }
    return (1 until wholeLength).filter { (wholeLength - it) % 3 == 0 }
}

/** [digits] as the field shows it. */
fun groupAmountInput(digits: String): String {
    val grouped = StringBuilder(digits)
    // From the end, so that earlier positions do not move.
    amountCommaPositions(digits).asReversed().forEach { grouped.insert(it, ',') }
    return grouped.toString()
}
