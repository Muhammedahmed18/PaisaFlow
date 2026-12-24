package com.paisaflow.app.domain.model

/** How the app looks and writes money. The defaults are the app's own colours and rupees. */
data class AppSettings(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val wallpaperColors: Boolean = false,
    val pureBlack: Boolean = false,
    val currency: Currency = Currency.PKR,
)
