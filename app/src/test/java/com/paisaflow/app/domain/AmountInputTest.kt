package com.paisaflow.app.domain

import com.paisaflow.app.domain.money.AmountParseResult
import com.paisaflow.app.domain.money.MAX_AMOUNT_PAISA
import com.paisaflow.app.domain.money.acceptAmountInput
import com.paisaflow.app.domain.money.amountCommaPositions
import com.paisaflow.app.domain.money.formatPkrForInput
import com.paisaflow.app.domain.money.groupAmountInput
import com.paisaflow.app.domain.money.parsePkr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountInputTest {
    @Test
    fun commasAppearAsDigitsAreTyped() {
        val shown = mutableListOf<String>()
        var field = ""
        for (key in "1234567.50") {
            field = acceptAmountInput(field + key)!!
            shown += groupAmountInput(field)
        }
        assertEquals(
            listOf(
                "1", "12", "123", "1,234", "12,345", "123,456", "1,234,567",
                "1,234,567.", "1,234,567.5", "1,234,567.50",
            ),
            shown,
        )
        assertEquals(AmountParseResult.Valid(123_456_750), parsePkr(field))
    }

    @Test
    fun commasGoInGroupsOfThreeBeforeThePoint() {
        assertEquals(listOf(1, 4), amountCommaPositions("1234567.89"))
        assertEquals(emptyList<Int>(), amountCommaPositions("123.45"))
        assertEquals(emptyList<Int>(), amountCommaPositions(""))
        assertEquals(".5", groupAmountInput(".5"))
    }

    @Test
    fun typedCommasAndOtherCharactersAreRefused() {
        for (text in listOf("1234,", "12,", ",", "-5", "5 ", "1.2.", "abc", "١")) {
            assertNull(text, acceptAmountInput(text))
        }
    }

    @Test
    fun pastedCommasMustBeInTheRightPlaces() {
        assertEquals("1234.50", acceptAmountInput("1,234.50"))
        assertNull(acceptAmountInput("12,50"))
        assertNull(acceptAmountInput("1,00,000"))
    }

    @Test
    fun theFieldStopsAtTheLargestAmount() {
        val largest = formatPkrForInput(MAX_AMOUNT_PAISA)
        assertEquals(largest, acceptAmountInput(largest))
        assertNull(acceptAmountInput("1000000000"))
        assertNull(acceptAmountInput("1.005"))
    }

    @Test
    fun leadingZerosAreDropped() {
        assertEquals("7", acceptAmountInput("007"))
        assertEquals("0", acceptAmountInput("00"))
        assertEquals("0.5", acceptAmountInput("00.5"))
        assertEquals("", acceptAmountInput(""))
    }
}
