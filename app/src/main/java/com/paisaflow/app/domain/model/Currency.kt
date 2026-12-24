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
