package com.paisaflow.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class TransactionsTest {

    @get:Rule(order = 0)
    val skipOnboarding = SkipOnboarding()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int) = compose.activity.getString(id)

    @Test
    fun homeOpensTheTransactionForm() {
        compose.onNodeWithContentDescription(text(R.string.transaction_add)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.transaction_save_expense)), 5_000)
    }

    @Test
    fun holdingARowOpensItForDeleting() {
        val note = "Hold ${System.currentTimeMillis() % 100_000}"
        compose.onNodeWithContentDescription(text(R.string.transaction_add)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Food"))
        compose.onNodeWithContentDescription(text(R.string.transaction_amount)).performTextInput("75")
        compose.onNodeWithText("Food").performClick()
        compose.onNode(hasSetTextAction() and hasText(text(R.string.transaction_note)))
            .performScrollTo()
            .performTextInput(note)
        compose.onNodeWithText(text(R.string.transaction_save_expense)).performClick()
        compose.waitUntilDoesNotExist(hasText(text(R.string.transaction_save_expense)), 5_000)
        compose.waitUntilAtLeastOneExists(hasText(note), 5_000)

        compose.onNodeWithText(note).performTouchInput { longClick() }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.transaction_edit)), 5_000)
        compose.onNodeWithText(text(R.string.category_delete_confirm)).performClick()
        // The question's own button, over the form's.
        compose.onAllNodesWithText(text(R.string.category_delete_confirm)).onLast().performClick()
        compose.waitUntilDoesNotExist(hasText(note), 5_000)
    }

    /** The test keeps the app's data, so it deletes the entry it makes. */
    @Test
    fun addsAndDeletesAnExpense() {
        val note = "Test ${System.currentTimeMillis() % 100_000}"

        compose.onNode(hasText(text(R.string.destination_history)) and hasClickAction()).performClick()
        compose.onNodeWithContentDescription(text(R.string.transaction_add)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Food"))
        compose.onNodeWithContentDescription(text(R.string.transaction_amount)).performTextInput("1250")
        compose.onNodeWithText("Food").performClick()
        compose.onNode(hasSetTextAction() and hasText(text(R.string.transaction_note)))
            .performScrollTo()
            .performTextInput(note)
        compose.onNodeWithText(text(R.string.transaction_save_expense)).performClick()

        // The note is also in the form, so wait for the form to close first.
        compose.waitUntilDoesNotExist(hasText(text(R.string.transaction_save_expense)), 5_000)
        compose.waitUntilAtLeastOneExists(hasText(note), 5_000)
        compose.onNodeWithText(note).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.transaction_delete)), 5_000)
        // The "saved" message covers the button for a few seconds.
        compose.waitUntilDoesNotExist(hasText(text(R.string.transaction_saved)), 15_000)
        compose.onNodeWithText(text(R.string.transaction_delete)).performClick()
        compose.onNodeWithText(text(R.string.category_delete_confirm)).performClick()
        compose.waitUntilDoesNotExist(hasText(note))
        compose.waitUntilAtLeastOneExists(hasContentDescription(text(R.string.transaction_add)))
    }
}
