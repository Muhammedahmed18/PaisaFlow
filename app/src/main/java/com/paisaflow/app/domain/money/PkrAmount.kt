package com.paisaflow.app.domain.money

import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.MAX_TRANSACTION_PAISA
import com.paisaflow.app.domain.model.TransactionType
import java.math.BigDecimal

/** Largest amount a user can type: Rs 999,999,999.99, in paisa. */
const val MAX_AMOUNT_PAISA = MAX_TRANSACTION_PAISA

enum class AmountError { EMPTY, NOT_A_NUMBER, TOO_MANY_DECIMALS, NEGATIVE, ZERO, TOO_LARGE }

sealed interface AmountParseResult {
    data class Valid(val paisa: Long) : AmountParseResult
    data class Invalid(val error: AmountError) : AmountParseResult
}

// Digits, either plain or grouped in threes, with an optional decimal part. A comma anywhere else is
// refused: "12,50" must never be read as Rs 1,250.
private val AMOUNT = Regex("""(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]*)(?:\.[0-9]*)?""")

/**
 * Reads an amount of rupees typed by the user. Nothing is rounded: more than two decimals is an
 * error. Zero is accepted only with [allowZero], which the opening balance needs.
 */
fun parsePkr(input: String, allowZero: Boolean = false): AmountParseResult {
    val text = input.trim()
    if (text.isEmpty()) return invalid(AmountError.EMPTY)

    val negative = text.startsWith('-') || text.startsWith('−')
    val unsigned = if (negative) text.substring(1).trim() else text
    if (!AMOUNT.matches(unsigned) || unsigned.none { it in '0'..'9' }) {
        return invalid(AmountError.NOT_A_NUMBER)
    }
    if (negative) return invalid(AmountError.NEGATIVE)
    if (unsigned.substringAfter('.', "").length > 2) return invalid(AmountError.TOO_MANY_DECIMALS)

    val paisa = BigDecimal(unsigned.replace(",", "")).movePointRight(2)
    return when {
        paisa.signum() == 0 && !allowZero -> invalid(AmountError.ZERO)
        paisa > BigDecimal.valueOf(MAX_AMOUNT_PAISA) -> invalid(AmountError.TOO_LARGE)
        else -> AmountParseResult.Valid(paisa.longValueExact())
    }
}

private fun invalid(error: AmountError) = AmountParseResult.Invalid(error)

/** "Rs 1,234,567.50". Paisa are hidden when zero, and a negative amount starts with "− ". */
fun formatMoney(paisa: Long, currency: Currency): String {
    val (rupees, fraction) = split(paisa)
    val sign = if (paisa < 0) "− " else ""
    return "$sign${currency.prefix}${groupAmountInput(rupees)}$fraction"
}

/**
 * A balance without its sign. The screen says that it is below zero with the warning colour
 * instead, so it must use that colour wherever it shows this.
 */
fun formatBalance(paisa: Long, currency: Currency): String = formatMoney(Math.absExact(paisa), currency)

/** A transaction's amount with the sign its type gives it: "+ Rs 500" or "− Rs 500". */
fun formatSignedMoney(amountPaisa: Long, type: TransactionType, currency: Currency): String {
    require(amountPaisa >= 0) { "A transaction amount is never negative" }
    val sign = when (type) {
        TransactionType.INCOME -> "+"
        TransactionType.EXPENSE -> "−"
    }
    return "$sign ${formatMoney(amountPaisa, currency)}"
}

/** The text to put in an amount field when editing, which [parsePkr] reads back unchanged. */
fun formatPkrForInput(paisa: Long): String {
    require(paisa >= 0) { "Only amounts of zero or more can be edited" }
    val (rupees, fraction) = split(paisa)
    return rupees + fraction
}

/** Whole rupees, and ".05" style paisa or nothing. Both without a sign. */
private fun split(paisa: Long): Pair<String, String> {
    val (rupees, fraction) = BigDecimal.valueOf(paisa, 2).abs().toPlainString().split('.')
    return rupees to if (fraction == "00") "" else ".$fraction"
}
