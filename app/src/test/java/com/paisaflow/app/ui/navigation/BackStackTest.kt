package com.paisaflow.app.ui.navigation

import com.paisaflow.app.ui.navigation.TopLevelDestination.History
import com.paisaflow.app.ui.navigation.TopLevelDestination.Home
import com.paisaflow.app.ui.navigation.TopLevelDestination.Insights
import org.junit.Assert.assertEquals
import org.junit.Test

class BackStackTest {

    @Test
    fun switchingTabKeepsHomeUnderneath() {
        val stack = mutableListOf(Home)

        stack.switchTopLevel(History, start = Home)

        assertEquals(listOf(Home, History), stack)
    }

    @Test
    fun switchingBetweenOtherTabsDoesNotGrowTheStack() {
        val stack = mutableListOf(Home, History)

        stack.switchTopLevel(Insights, start = Home)

        assertEquals(listOf(Home, Insights), stack)
    }

    @Test
    fun choosingHomeClearsTheStack() {
        val stack = mutableListOf(Home, Insights)

        stack.switchTopLevel(Home, start = Home)

        assertEquals(listOf(Home), stack)
    }
}
