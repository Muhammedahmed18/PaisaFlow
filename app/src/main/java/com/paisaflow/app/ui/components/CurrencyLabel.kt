package com.paisaflow.app.ui.components

import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Currency

val Currency.labelRes: Int
    get() = when (this) {
        Currency.PKR -> R.string.currency_pkr
        Currency.USD -> R.string.currency_usd
        Currency.EUR -> R.string.currency_eur
        Currency.GBP -> R.string.currency_gbp
        Currency.AED -> R.string.currency_aed
        Currency.SAR -> R.string.currency_sar
    }
