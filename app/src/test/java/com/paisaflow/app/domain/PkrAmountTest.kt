package com.paisaflow.app.domain

import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.MAX_TRANSACTION_PAISA
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.money.AmountError
import com.paisaflow.app.domain.money.AmountParseResult
import com.paisaflow.app.domain.money.MAX_AMOUNT_PAISA
import com.paisaflow.app.domain.money.formatMoney
import com.paisaflow.app.domain.money.formatPkrForInput
import com.paisaflow.app.domain.money.formatSignedMoney
import com.paisaflow.app.domain.money.parsePkr
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class PkrAmountTest {
    private fun assertPaisa(expected: Long, input: String) =
        assertEquals(input, AmountParseResult.Valid(expected), parsePkr(input))

    private fun assertError(expected: AmountError, input: String) =
        assertEquals(input, AmountParseResult.Invalid(expected), parsePkr(input))

    @Test
    fun readsRupeesAsPaisa() {
        assertPaisa(100, "1")
        assertPaisa(150, "1.5")
        assertPaisa(1, "0.01")
        assertPaisa(50, ".5")
        assertPaisa(500, "5.")
        assertPaisa(700, " 007 ")
        assertPaisa(123_456_750, "1,234,567.50")
        // Values that binary floating point gets wrong.
        assertPaisa(29, "0.29")
        assertPaisa(115, "1.15")
    }

    @Test
    fun refusesTextThatIsNotAnAmount() {
        assertError(AmountError.EMPTY, "")
        assertError(AmountError.EMPTY, "   ")
        for (input in listOf("abc", ".", ",", "1.2.3", "1 000", "1e5", "Rs 5", "+5", "--5", "١٢")) {
            assertError(AmountError.NOT_A_NUMBER, input)
        }
    }

    @Test
    fun refusesMisplacedCommas() {
        for (input in listOf("12,50", "1,00,000", "1,0000", ",500", "500,", "1.000,5")) {
            assertError(AmountError.NOT_A_NUMBER, input)
        }
    }

    @Test
    fun refusesRatherThanRounds() {
        assertError(AmountError.TOO_MANY_DECIMALS, "1.005")
        assertError(AmountError.TOO_MANY_DECIMALS, "1.500")
    }

    @Test
    fun refusesZeroAndNegativeAmounts() {
        assertError(AmountError.ZERO, "0")
        assertError(AmountError.ZERO, "0.00")
        assertError(AmountError.NEGATIVE, "-5")
        assertError(AmountError.NEGATIVE, "−5")
        assertError(AmountError.NEGATIVE, "-0")
    }

    @Test
    fun allowsZeroForTheOpeningBalanceOnly() {
        assertEquals(AmountParseResult.Valid(0), parsePkr("0", allowZero = true))
        assertEquals(
            AmountParseResult.Invalid(AmountError.NEGATIVE),
            parsePkr("-1", allowZero = true),
        )
    }

    @Test
    fun capsTheLargestAmount() {
        assertEquals(MAX_TRANSACTION_PAISA, MAX_AMOUNT_PAISA)
        assertPaisa(MAX_AMOUNT_PAISA, "999,999,999.99")
        assertError(AmountError.TOO_LARGE, "1000000000")
        assertError(AmountError.TOO_LARGE, "9".repeat(40))
    }

    @Test
    fun formatsWithPaisaOnlyWhenPresent() {
        assertEquals("Rs 0", formatMoney(0, Currency.PKR))
        assertEquals("Rs 0.05", formatMoney(5, Currency.PKR))
        assertEquals("Rs 999", formatMoney(99_900, Currency.PKR))
        assertEquals("Rs 1,000", formatMoney(100_000, Currency.PKR))
        assertEquals("Rs 1,234,567.50", formatMoney(123_456_750, Currency.PKR))
        assertEquals("− Rs 500", formatMoney(-50_000, Currency.PKR))
        assertEquals("− Rs 0.01", formatMoney(-1, Currency.PKR))
        assertEquals("− Rs 92,233,720,368,547,758.08", formatMoney(Long.MIN_VALUE, Currency.PKR))
    }

    @Test
    fun formattingIgnoresThePhoneLanguage() {
        val original = Locale.getDefault()
        try {
            for (tag in listOf("de-DE", "ar-EG", "ur-PK")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals("Rs 1,234.50", formatMoney(123_450, Currency.PKR))
            }
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun signsAmountsByType() {
        assertEquals("+ Rs 850", formatSignedMoney(85_000, TransactionType.INCOME, Currency.PKR))
        assertEquals("− Rs 850", formatSignedMoney(85_000, TransactionType.EXPENSE, Currency.PKR))
    }

    @Test
    fun editTextReadsBackUnchanged() {
        assertEquals("1234567.50", formatPkrForInput(123_456_750))
        for (paisa in listOf(1L, 10, 99, 100, 101, 100_000, MAX_AMOUNT_PAISA)) {
            assertPaisa(paisa, formatPkrForInput(paisa))
        }
    }

    @Test
    fun formatsWithTheChosenCurrency() {
        assertEquals("$1,234.50", formatMoney(123_450, Currency.USD))
        assertEquals("− AED 5", formatMoney(-500, Currency.AED))
        assertEquals("+ €7", formatSignedMoney(700, TransactionType.INCOME, Currency.EUR))
    }
}
