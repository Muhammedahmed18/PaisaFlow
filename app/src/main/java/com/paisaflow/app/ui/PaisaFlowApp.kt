package com.paisaflow.app.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.paisaflow.app.ui.navigation.TopLevelDestination
import com.paisaflow.app.ui.navigation.switchTopLevel
import com.paisaflow.app.ui.screens.PlaceholderScreen

@Composable
fun PaisaFlowApp() {
    val start = TopLevelDestination.Home
    val backStack = rememberNavBackStack(start)
    val current = backStack.last()

    Scaffold(
        bottomBar = {
            NavigationBar {
                TopLevelDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = destination == current,
                        onClick = { backStack.switchTopLevel(destination, start) },
                        // The visible label names the item, so the icon is decorative.
                        icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                        label = { Text(stringResource(destination.labelRes)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            entryProvider = { key ->
                NavEntry(key) {
                    val destination = key as TopLevelDestination
                    PlaceholderScreen(title = stringResource(destination.labelRes))
                }
            },
        )
    }
}
