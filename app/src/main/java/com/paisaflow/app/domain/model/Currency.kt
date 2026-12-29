package com.paisaflow.app.domain.model

/**
 * The currencies the app can show amounts in. One is used for everything, and changing it converts
 * nothing. Each has two decimals, which is what amounts are stored with. [prefix] goes before a number.
 */
enum class Currency(val prefix: String) {
    PKR("Rs "),
    USD("$"),
    EUR("€"),
    GBP("£"),
    AED("AED "),
    SAR("SAR "),
}

private val EURO_COUNTRIES = setOf(
    "AT", "BE", "BG", "CY", "DE", "EE", "ES", "FI", "FR", "GR", "HR",
    "IE", "IT", "LT", "LU", "LV", "MT", "NL", "PT", "SI", "SK",
)

/** The currency of a two letter country code, or null if the app does not offer it. */
fun currencyForCountry(country: String): Currency? = when (val code = country.uppercase(java.util.Locale.ROOT)) {
    "PK" -> Currency.PKR
    "US" -> Currency.USD
    "GB" -> Currency.GBP
    "AE" -> Currency.AED
    "SA" -> Currency.SAR
    else -> Currency.EUR.takeIf { code in EURO_COUNTRIES }
}
