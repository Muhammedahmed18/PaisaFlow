package com.paisaflow.app.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import com.paisaflow.app.domain.model.Currency

/** The chosen currency, set once at the top of the app. */
val LocalCurrency = staticCompositionLocalOf { Currency.PKR }
