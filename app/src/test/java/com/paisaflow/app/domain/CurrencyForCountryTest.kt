package com.paisaflow.app.domain

import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.currencyForCountry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrencyForCountryTest {
    @Test
    fun knownCountriesHaveTheirCurrency() {
        assertEquals(Currency.PKR, currencyForCountry("pk"))
        assertEquals(Currency.EUR, currencyForCountry("DE"))
        assertNull(currencyForCountry("JP"))
        assertNull(currencyForCountry(""))
    }
}
