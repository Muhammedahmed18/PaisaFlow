package com.paisaflow.app

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {

    @get:Rule(order = 0)
    val skipOnboarding = SkipOnboarding()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun tab(labelRes: Int) =
        compose.onNode(hasText(compose.activity.getString(labelRes)) and hasClickAction())

    @Test
    fun startsOnHomeAndSwitchesBetweenDestinations() {
        tab(R.string.destination_home).assertIsSelected()

        listOf(
            R.string.destination_history,
            R.string.destination_insights,
            R.string.destination_settings,
            R.string.destination_home,
        ).forEach { labelRes ->
            tab(labelRes).performClick()
            tab(labelRes).assertIsSelected()
        }
    }
}
