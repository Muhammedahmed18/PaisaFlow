package com.paisaflow.app.ui.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.ThemePreference
import com.paisaflow.app.ui.components.LeadingIcon
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.MainTopBar
import com.paisaflow.app.ui.components.SectionHeading
import com.paisaflow.app.ui.components.SwitchListItem
import com.paisaflow.app.ui.components.ToggleRow
import com.paisaflow.app.ui.components.labelRes
import com.paisaflow.app.ui.components.rowColors
import com.paisaflow.app.ui.data.ExportViewModel
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenAccounts: () -> Unit,
    onOpenCategories: () -> Unit,
    exportViewModel: ExportViewModel,
    /** Called with the address of the file the user picked to import. */
    onImport: (String) -> Unit,
    onMessage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { MainTopBar(stringResource(R.string.destination_settings), scrollBehavior) },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle(R.string.settings_money)
            SettingsGroup {
                SettingsEntry(R.string.accounts_title, stringResource(R.string.accounts_summary), R.drawable.ic_wallet, 0, 3, onOpenAccounts)
                SettingsEntry(R.string.categories_title, stringResource(R.string.categories_summary), R.drawable.ic_category_shopping, 1, 3, onOpenCategories)
                CurrencySetting(viewModel, index = 2, count = 3)
            }

            SectionTitle(R.string.settings_csv)
            SettingsGroup { CsvSettings(exportViewModel, onImport, onMessage) }

            SectionTitle(R.string.settings_appearance)
            AppearanceSetting(viewModel)

            SectionTitle(R.string.settings_about)
            AboutApp()
        }
    }
}

/** Both use the system file picker, so the app needs no storage permission. */
@Composable
private fun CsvSettings(viewModel: ExportViewModel, onImport: (String) -> Unit, onMessage: (Int) -> Unit) {
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
        if (it != null) viewModel.exportTo(it.toString())
    }
    // Any type: file apps label CSV files in many ways. The content is checked after picking.
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) onImport(it.toString())
    }
    val message = viewModel.message
    LaunchedEffect(message) {
        if (message != null) {
            onMessage(message)
            viewModel.messageShown()
        }
    }
    SettingsEntry(R.string.csv_export_title, stringResource(R.string.csv_export_summary), R.drawable.ic_arrow_upward, 0, 2) {
        create.launch("paisaflow-${LocalDate.now()}.csv")
    }
    SettingsEntry(R.string.csv_import_title, stringResource(R.string.csv_import_summary), R.drawable.ic_arrow_downward, 1, 2) {
        open.launch(arrayOf("*/*"))
    }
}

@Composable
private fun SectionTitle(@StringRes title: Int) {
    SectionHeading(stringResource(title), Modifier.padding(top = 4.dp))
}

/** Rows that belong together, drawn as one segmented list. */
@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap), content = content)
}

/** One currency for the whole app, picked from a list. */
@Composable
private fun CurrencySetting(viewModel: SettingsViewModel, index: Int, count: Int) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var choosing by rememberSaveable { mutableStateOf(false) }
    val chosen = settings?.currency ?: LocalCurrency.current
    SettingsEntry(R.string.currency_title, stringResource(chosen.labelRes), R.drawable.ic_category_money, index, count) { choosing = true }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.currency_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                    Text(stringResource(R.string.currency_help), modifier = Modifier.padding(bottom = 8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                        Currency.entries.forEachIndexed { row, option ->
                            SegmentedListItem(
                                selected = option == chosen,
                                onClick = {
                                    viewModel.changeCurrency(option)
                                    choosing = false
                                },
                                shapes = ListItemDefaults.segmentedShapes(row, Currency.entries.size),
                                leadingContent = { RadioButton(selected = option == chosen, onClick = null) },
                                modifier = Modifier.semantics { role = Role.RadioButton },
                            ) { Text(stringResource(option.labelRes)) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** System, light or dark. A tick as well as the colour marks the selected one. */
@Composable
private fun AppearanceSetting(viewModel: SettingsViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    // Wallpaper colours are hidden on phones that cannot do them.
    val wallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val count = if (wallpaper) 3 else 2
    SettingsGroup {
        SegmentedListItem(
            shapes = ListItemDefaults.segmentedShapes(0, count),
            colors = rowColors(),
            supportingContent = {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ToggleRow { button ->
                        ThemePreference.entries.forEachIndexed { index, option ->
                            val selected = option == settings?.theme
                            ToggleButton(
                                checked = selected,
                                onCheckedChange = { viewModel.changeTheme(option) },
                                shapes = when (index) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    ThemePreference.entries.lastIndex ->
                                        ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = button
                                    .heightIn(min = 48.dp)
                                    .semantics { role = Role.RadioButton },
                            ) {
                                if (selected) {
                                    Icon(
                                        painterResource(R.drawable.ic_check),
                                        contentDescription = null,
                                        modifier = Modifier.padding(end = 4.dp).size(18.dp),
                                    )
                                }
                                Text(
                                    stringResource(
                                        when (option) {
                                            ThemePreference.SYSTEM -> R.string.theme_system
                                            ThemePreference.LIGHT -> R.string.theme_light
                                            ThemePreference.DARK -> R.string.theme_dark
                                        },
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Text(stringResource(R.string.theme_help))
                }
            },
        ) {
            Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.titleMedium)
        }
        SwitchListItem(
            title = stringResource(R.string.pure_black_title),
            help = stringResource(R.string.pure_black_help),
            checked = settings?.pureBlack == true,
            onChange = viewModel::changePureBlack,
            shapes = ListItemDefaults.segmentedShapes(1, count),
        )
        if (wallpaper) {
            SwitchListItem(
                title = stringResource(R.string.wallpaper_title),
                help = stringResource(R.string.wallpaper_help),
                checked = settings?.wallpaperColors == true,
                onChange = viewModel::changeWallpaperColors,
                shapes = ListItemDefaults.segmentedShapes(2, count),
            )
        }
        if (viewModel.saveFailed) {
            Text(
                stringResource(R.string.category_error_save),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun AboutApp() {
    val context = LocalContext.current
    val version = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    SettingsGroup {
        AboutItem(R.string.about_data, stringResource(R.string.about_data_value), 0)
        AboutItem(R.string.about_version, version, 1)
    }
}

/** Read as one item by a screen reader. */
@Composable
private fun AboutItem(@StringRes title: Int, value: String, index: Int) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index, 2),
        colors = rowColors(),
        modifier = Modifier.semantics(mergeDescendants = true) {},
        supportingContent = { Text(value) },
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun SettingsEntry(
    @StringRes title: Int,
    summary: String,
    @DrawableRes icon: Int,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = rowColors(),
        modifier = Modifier.heightIn(min = 72.dp),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { LeadingIcon(icon) },
        supportingContent = { Text(summary) },
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
    }
}
