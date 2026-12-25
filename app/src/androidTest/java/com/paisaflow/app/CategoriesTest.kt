package com.paisaflow.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CategoriesTest {

    @get:Rule(order = 0)
    val skipOnboarding = SkipOnboarding()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    /** The test keeps the app's data, so it cleans up the category it makes. */
    @Test
    fun addsAndDeletesACategory() {
        val name = "Test ${System.currentTimeMillis() % 100_000}"
        val edit = text(R.string.category_edit, name)

        compose.onNode(hasText(text(R.string.destination_settings)) and hasClickAction()).performClick()
        compose.onNodeWithText(text(R.string.categories_title)).performClick()
        compose.onNodeWithText(text(R.string.category_new)).performClick()
        compose.onNode(hasSetTextAction()).performTextInput(name)
        compose.onNodeWithText(text(R.string.save)).performClick()

        // The message can cover the new row, so wait for it to come and go.
        val added = hasText(text(R.string.category_added))
        compose.waitUntilAtLeastOneExists(added)
        compose.waitUntilDoesNotExist(added, 15_000)
        compose.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasContentDescription(edit))
        compose.onNodeWithContentDescription(edit).assertIsDisplayed().performClick()

        compose.waitUntilAtLeastOneExists(hasText(text(R.string.category_delete_confirm)))
        compose.onNodeWithText(text(R.string.category_delete_confirm)).performClick()
        // The question's own button, over the form's.
        compose.onAllNodesWithText(text(R.string.category_delete_confirm)).onLast().performClick()
        compose.waitUntilDoesNotExist(hasContentDescription(edit))
    }
}
