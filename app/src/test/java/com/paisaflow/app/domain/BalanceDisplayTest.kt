package com.paisaflow.app.domain

import com.paisaflow.app.domain.model.AccountIcon
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.money.formatBalance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BalanceDisplayTest {
    @Test
    fun aBalanceHasNoSignEitherWay() {
        assertEquals("Rs 11,550", formatBalance(-1_155_000, Currency.PKR))
        assertEquals("Rs 11,550", formatBalance(1_155_000, Currency.PKR))
        assertEquals("Rs 0.05", formatBalance(-5, Currency.PKR))
    }

    @Test
    fun anAccountNameSuggestsItsIcon() {
        assertEquals(AccountIcon.WALLET, AccountIcon.guess("JazzCash"))
        assertEquals(AccountIcon.WALLET, AccountIcon.guess("Easypaisa"))
        assertEquals(AccountIcon.BANK, AccountIcon.guess("Meezan"))
        assertEquals(AccountIcon.BANK, AccountIcon.guess("HBL current"))
        assertEquals(AccountIcon.CARD, AccountIcon.guess("Credit Card"))
        assertEquals(AccountIcon.SAVINGS, AccountIcon.guess("Bank savings"))
        assertEquals(AccountIcon.CASH, AccountIcon.guess("Cash"))
        assertNull(AccountIcon.guess("Ammi"))
        assertNull(AccountIcon.guess("Public fund"))
    }
}
