package com.paisaflow.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import com.paisaflow.app.R
import kotlinx.serialization.Serializable

/** The bottom bar destinations, in display order. */
@Serializable
enum class TopLevelDestination(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
) : NavKey {
    Home(R.string.destination_home, R.drawable.ic_home),
    History(R.string.destination_history, R.drawable.ic_history),
    Insights(R.string.destination_insights, R.drawable.ic_insights),
    Settings(R.string.destination_settings, R.drawable.ic_settings),
}
