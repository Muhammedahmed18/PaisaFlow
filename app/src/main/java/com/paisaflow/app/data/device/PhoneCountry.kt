package com.paisaflow.app.data.device

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale

/**
 * The country the phone is in, as two letters, or an empty string. The SIM and the network say more
 * than the language setting, which is often left on "English (US)". None of these needs a
 * permission or the internet.
 */
fun phoneCountry(context: Context): String {
    val phone = context.getSystemService(TelephonyManager::class.java)
    return listOfNotNull(phone?.simCountryIso, phone?.networkCountryIso, Locale.getDefault().country)
        .firstOrNull { it.isNotBlank() }
        .orEmpty()
}
