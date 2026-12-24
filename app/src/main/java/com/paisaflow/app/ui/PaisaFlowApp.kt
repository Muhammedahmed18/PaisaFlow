package com.paisaflow.app.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.paisaflow.app.AppContainer
import com.paisaflow.app.PaisaFlowApplication
import com.paisaflow.app.ui.categories.CategoriesScreen
import com.paisaflow.app.ui.categories.CategoriesViewModel
import com.paisaflow.app.ui.categories.CategoryEditorScreen
import com.paisaflow.app.ui.categories.CategoryEditorViewModel
import com.paisaflow.app.ui.navigation.CategoriesKey
import com.paisaflow.app.ui.navigation.CategoryEditorKey
import com.paisaflow.app.ui.navigation.TopLevelDestination
import com.paisaflow.app.ui.navigation.switchTopLevel
import com.paisaflow.app.ui.screens.PlaceholderScreen
import com.paisaflow.app.ui.settings.SettingsScreen

@Composable
fun PaisaFlowApp(
    container: AppContainer =
        (LocalContext.current.applicationContext as PaisaFlowApplication).container,
) {
    val start = TopLevelDestination.Home
    val backStack = rememberNavBackStack(start)
    val current = backStack.last()

    // Ignores a second tap that lands while the screen is already changing.
    fun open(from: NavKey, to: NavKey) {
        if (backStack.last() == from) backStack.add(to)
    }

    fun close(key: NavKey) {
        if (backStack.last() == key) backStack.removeLastOrNull()
    }

    Scaffold(
        bottomBar = {
            if (current is TopLevelDestination) {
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
            }
        },
    ) { innerPadding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = { key ->
                NavEntry(key) {
                    when (key) {
                        TopLevelDestination.Settings -> SettingsScreen(
                            onOpenCategories = { open(key, CategoriesKey) },
                        )
                        is TopLevelDestination -> PlaceholderScreen(title = stringResource(key.labelRes))
                        CategoriesKey -> CategoriesScreen(
                            viewModel = viewModel {
                                CategoriesViewModel(container.categories, createSavedStateHandle())
                            },
                            onBack = { close(key) },
                            onNew = { type -> open(key, CategoryEditorKey(null, type)) },
                            onEdit = { open(key, CategoryEditorKey(it.id, it.type)) },
                        )
                        is CategoryEditorKey -> CategoryEditorScreen(
                            viewModel = viewModel {
                                CategoryEditorViewModel(
                                    container.categories,
                                    createSavedStateHandle(),
                                    key.id,
                                    key.type,
                                )
                            },
                            onClose = { close(key) },
                        )
                        else -> error("Unknown destination: $key")
                    }
                }
            },
        )
    }
}
