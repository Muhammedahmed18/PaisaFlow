package com.paisaflow.app.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.ui.NavDisplay
import com.paisaflow.app.AppContainer
import com.paisaflow.app.PaisaFlowApplication
import com.paisaflow.app.R
import com.paisaflow.app.data.files.CsvFiles
import com.paisaflow.app.domain.model.LedgerEntry
import com.paisaflow.app.domain.model.Transfer
import com.paisaflow.app.ui.accounts.AccountChange
import com.paisaflow.app.ui.accounts.AccountEditorScreen
import com.paisaflow.app.ui.accounts.AccountEditorViewModel
import com.paisaflow.app.ui.accounts.AccountsScreen
import com.paisaflow.app.ui.accounts.AccountsViewModel
import com.paisaflow.app.ui.categories.CategoriesScreen
import com.paisaflow.app.ui.categories.CategoriesViewModel
import com.paisaflow.app.ui.categories.CategoryChange
import com.paisaflow.app.ui.categories.CategoryEditorScreen
import com.paisaflow.app.ui.categories.CategoryEditorViewModel
import com.paisaflow.app.ui.data.ExportViewModel
import com.paisaflow.app.ui.data.ImportScreen
import com.paisaflow.app.ui.data.ImportViewModel
import com.paisaflow.app.ui.home.HomeScreen
import com.paisaflow.app.ui.home.HomeViewModel
import com.paisaflow.app.ui.insights.InsightsScreen
import com.paisaflow.app.ui.insights.InsightsViewModel
import com.paisaflow.app.ui.navigation.AccountEditorKey
import com.paisaflow.app.ui.navigation.AccountsKey
import com.paisaflow.app.ui.navigation.BottomSheetSceneStrategy
import com.paisaflow.app.ui.navigation.CategoriesKey
import com.paisaflow.app.ui.navigation.CategoryEditorKey
import com.paisaflow.app.ui.navigation.CsvImportKey
import com.paisaflow.app.ui.navigation.TopLevelDestination
import com.paisaflow.app.ui.navigation.TransactionDetailsKey
import com.paisaflow.app.ui.navigation.TransactionEditorKey
import com.paisaflow.app.ui.navigation.bottomSheetEntry
import com.paisaflow.app.ui.navigation.switchTopLevel
import com.paisaflow.app.ui.settings.SettingsScreen
import com.paisaflow.app.ui.settings.SettingsViewModel
import com.paisaflow.app.ui.transactions.HistoryScreen
import com.paisaflow.app.ui.transactions.HistoryViewModel
import com.paisaflow.app.ui.transactions.TransactionDetailsScreen
import com.paisaflow.app.ui.transactions.TransactionDetailsViewModel
import com.paisaflow.app.ui.transactions.TransactionEditorScreen
import com.paisaflow.app.ui.transactions.TransactionEditorViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun PaisaFlowApp(
    container: AppContainer =
        (LocalContext.current.applicationContext as PaisaFlowApplication).container,
) {
    val resolver = LocalContext.current.applicationContext.contentResolver
    val files = remember(resolver) { CsvFiles(resolver) }
    val start = TopLevelDestination.Home
    val backStack = rememberNavBackStack(start)
    // The screen on display, which stays there while a form is open in a sheet over it.
    val current = backStack.last { !it.isSheet() }

    val sheets = remember { BottomSheetSceneStrategy<NavKey>() }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // The account tapped on Home, which History then filters by.
    var accountRequest by rememberSaveable { mutableStateOf<Long?>(null) }
    // The category tapped on Categories, likewise.
    var categoryRequest by rememberSaveable { mutableStateOf<Long?>(null) }
    val resources = LocalResources.current

    fun confirm(message: Int) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(resources.getString(message))
        }
    }

    // Ignores a second tap that lands while the screen is already changing.
    fun open(from: NavKey, to: NavKey) {
        if (backStack.last() == from) backStack.add(to)
    }

    fun close(key: NavKey) {
        if (backStack.last() == key) backStack.removeLastOrNull()
    }

    Scaffold(
        // Screens with a button at the bottom show their own, to keep it clear.
        snackbarHost = {
            val hasOwn = current == TopLevelDestination.Home ||
                current == TopLevelDestination.History || current == CategoriesKey ||
                current == AccountsKey
            if (!hasOwn) SnackbarHost(snackbar)
        },
        bottomBar = {
            if (current is TopLevelDestination) {
                val background = MaterialTheme.colorScheme.background
                ShortNavigationBar(
                    containerColor = if (background == Color.Black) {
                        background
                    } else {
                        ShortNavigationBarDefaults.containerColor
                    },
                ) {
                    TopLevelDestination.entries.forEach { destination ->
                        ShortNavigationBarItem(
                            selected = destination == current,
                            onClick = { backStack.switchTopLevel(destination, start) },
                            // The visible label names the item, so the icon is decorative.
                            icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                            label = {
                                // Shrinks rather than breaking a word in two with large text.
                                Text(
                                    stringResource(destination.labelRes),
                                    maxLines = 1,
                                    softWrap = false,
                                    autoSize = TextAutoSize.StepBased(
                                        minFontSize = 9.sp,
                                        maxFontSize = MaterialTheme.typography.labelMedium.fontSize,
                                    ),
                                )
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavDisplay(
            backStack = backStack,
            sceneStrategies = listOf(sheets, SinglePaneSceneStrategy()),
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
                NavEntry(
                    key,
                    metadata = if (key.isSheet()) bottomSheetEntry else emptyMap(),
                ) {
                    when (key) {
                        TopLevelDestination.Home -> HomeScreen(
                            viewModel = viewModel {
                                HomeViewModel(
                                    container.transactions,
                                    container.categories,
                                    container.accounts,
                                    container.transfers,
                                    container::today,
                                )
                            },
                            onAdd = { open(key, TransactionEditorKey(null)) },
                            onOpen = { open(key, detailsKey(it)) },
                            onEdit = { open(key, editorKey(it)) },
                            onOpenAccount = {
                                accountRequest = it
                                backStack.switchTopLevel(TopLevelDestination.History, start)
                            },
                            snackbar = snackbar,
                        )
                        TopLevelDestination.Settings -> SettingsScreen(
                            viewModel = viewModel { SettingsViewModel(container.preferences) },
                            onOpenAccounts = { open(key, AccountsKey) },
                            onOpenCategories = { open(key, CategoriesKey) },
                            exportViewModel = viewModel {
                                ExportViewModel(
                                    export = {
                                        val currency = container.preferences.settings.first().currency
                                        container.csv.export(currency)
                                    },
                                    write = { uri, text -> files.write(uri.toUri(), text) },
                                )
                            },
                            onImport = { open(key, CsvImportKey(it)) },
                            onMessage = ::confirm,
                        )
                        TopLevelDestination.History -> HistoryScreen(
                            viewModel = viewModel {
                                HistoryViewModel(
                                    container.transactions,
                                    container.categories,
                                    container.accounts,
                                    container.transfers,
                                    createSavedStateHandle(),
                                    container::today,
                                )
                            },
                            onAdd = { open(key, TransactionEditorKey(null)) },
                            onOpen = { open(key, detailsKey(it)) },
                            onEdit = { open(key, editorKey(it)) },
                            accountRequest = accountRequest,
                            onAccountRequestTaken = { accountRequest = null },
                            categoryRequest = categoryRequest,
                            onCategoryRequestTaken = { categoryRequest = null },
                            snackbar = snackbar,
                        )
                        TopLevelDestination.Insights -> InsightsScreen(
                            viewModel = viewModel {
                                InsightsViewModel(
                                    container.transactions,
                                    container.categories,
                                    container.accounts,
                                    createSavedStateHandle(),
                                    container::today,
                                )
                            },
                            onAdd = { open(key, TransactionEditorKey(null)) },
                        )
                        is CsvImportKey -> ImportScreen(
                            viewModel = viewModel {
                                ImportViewModel(
                                    container.csv,
                                    currency = { container.preferences.settings.first().currency },
                                    read = { files.read(key.uri.toUri()) },
                                )
                            },
                            onBack = { close(key) },
                            onImported = {
                                confirm(R.string.csv_imported)
                                close(key)
                            },
                        )
                        CategoriesKey -> CategoriesScreen(
                            viewModel = viewModel {
                                CategoriesViewModel(
                                    container.categories,
                                    container.transactions,
                                    container.accounts,
                                    container::today,
                                    createSavedStateHandle(),
                                )
                            },
                            onBack = { close(key) },
                            onNew = { type -> open(key, CategoryEditorKey(null, type)) },
                            onEdit = { open(key, CategoryEditorKey(it.id, it.type)) },
                            onShow = {
                                categoryRequest = it.id
                                backStack.switchTopLevel(TopLevelDestination.History, start)
                            },
                            snackbar = snackbar,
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
                            onClose = { change ->
                                if (change != null) confirm(change.message)
                                close(key)
                            },
                        )
                        AccountsKey -> AccountsScreen(
                            viewModel = viewModel {
                                AccountsViewModel(
                                    container.accounts,
                                    container.transactions,
                                    container.transfers,
                                )
                            },
                            onBack = { close(key) },
                            onNew = { open(key, AccountEditorKey(null)) },
                            onEdit = { open(key, AccountEditorKey(it)) },
                            snackbar = snackbar,
                        )
                        is AccountEditorKey -> AccountEditorScreen(
                            viewModel = viewModel {
                                AccountEditorViewModel(container.accounts, createSavedStateHandle(), key.id)
                            },
                            onClose = { change ->
                                if (change != null) confirm(change.message)
                                close(key)
                            },
                        )
                        is TransactionEditorKey -> TransactionEditorScreen(
                            viewModel = viewModel {
                                TransactionEditorViewModel(
                                    container.transactions,
                                    container.categories,
                                    container.accounts,
                                    container.transfers,
                                    createSavedStateHandle(),
                                    key.id,
                                    container::today,
                                    key.isTransfer,
                                )
                            },
                            onClose = { message, deleted ->
                                if (message != null) confirm(message)
                                close(key)
                                // The details of a deleted entry have nothing left to show.
                                if (deleted && key.id != null) {
                                    backStack.remove(TransactionDetailsKey(key.id, key.isTransfer))
                                }
                            },
                            onAddCategory = { open(key, CategoryEditorKey(null, it)) },
                            onAddAccount = { open(key, AccountEditorKey(null)) },
                        )
                        is TransactionDetailsKey -> TransactionDetailsScreen(
                            viewModel = viewModel {
                                TransactionDetailsViewModel(
                                    container.transactions,
                                    container.categories,
                                    container.accounts,
                                    container.transfers,
                                    key.id,
                                    key.isTransfer,
                                )
                            },
                            onBack = { close(key) },
                            onEdit = { open(key, TransactionEditorKey(key.id, key.isTransfer)) },
                            onDeleted = {
                                confirm(
                                    if (key.isTransfer) {
                                        R.string.transfer_deleted
                                    } else {
                                        R.string.transaction_deleted
                                    },
                                )
                                close(key)
                            },
                        )
                        else -> error("Unknown destination: $key")
                    }
                }
            },
        )
    }
}

private fun NavKey.isSheet() = this is TransactionEditorKey || this is CategoryEditorKey || this is AccountEditorKey

private fun editorKey(entry: LedgerEntry) = TransactionEditorKey(entry.id, entry is Transfer)

private fun detailsKey(entry: LedgerEntry) = TransactionDetailsKey(entry.id, entry is Transfer)

private val AccountChange.message: Int
    get() = when (this) {
        AccountChange.Added -> R.string.account_added
        AccountChange.Deleted -> R.string.account_deleted
        AccountChange.Archived -> R.string.account_archived
    }

private val CategoryChange.message: Int
    get() = when (this) {
        CategoryChange.Added -> R.string.category_added
        CategoryChange.Deleted -> R.string.category_deleted
        CategoryChange.Archived -> R.string.category_archived
    }
