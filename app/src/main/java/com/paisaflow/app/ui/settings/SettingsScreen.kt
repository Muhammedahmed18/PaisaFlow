package com.paisaflow.app.ui.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.LaunchedEffect
import com.paisaflow.app.ui.data.ExportViewModel
import java.time.LocalDate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.ThemePreference
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.labelRes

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
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.destination_settings),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            SectionTitle(R.string.settings_money)
            SettingsEntry(R.string.accounts_title, stringResource(R.string.accounts_summary), onOpenAccounts)
            SettingsEntry(R.string.categories_title, stringResource(R.string.categories_summary), onOpenCategories)
            CurrencySetting(viewModel)

            SectionTitle(R.string.settings_csv)
            CsvSettings(exportViewModel, onImport, onMessage)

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
    SettingsEntry(R.string.csv_export_title, stringResource(R.string.csv_export_summary)) {
        create.launch("paisaflow-${LocalDate.now()}.csv")
    }
    SettingsEntry(R.string.csv_import_title, stringResource(R.string.csv_import_summary)) {
        open.launch(arrayOf("*/*"))
    }
}

@Composable
private fun SectionTitle(@StringRes title: Int) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp).semantics { heading() },
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** One currency for the whole app, picked from a list. */
@Composable
private fun CurrencySetting(viewModel: SettingsViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var choosing by rememberSaveable { mutableStateOf(false) }
    val chosen = settings?.currency ?: LocalCurrency.current
    SettingsEntry(R.string.currency_title, stringResource(chosen.labelRes)) { choosing = true }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.currency_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                    Text(stringResource(R.string.currency_help), modifier = Modifier.padding(bottom = 8.dp))
                    Currency.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(selected = option == chosen, role = Role.RadioButton) {
                                    viewModel.changeCurrency(option)
                                    choosing = false
                                }
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(selected = option == chosen, onClick = null)
                            Text(stringResource(option.labelRes), style = MaterialTheme.typography.bodyLarge)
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

/** A label and its switch. The whole row can be tapped. */
@Composable
private fun SwitchRow(
    @StringRes title: Int,
    @StringRes help: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** System, light or dark. A tick as well as the colour marks the selected one. */
@Composable
private fun AppearanceSetting(viewModel: SettingsViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SettingsCard {
        Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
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
                    modifier = Modifier
                        .weight(1f)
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
        Text(
            stringResource(R.string.theme_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SwitchRow(
            R.string.pure_black_title,
            R.string.pure_black_help,
            checked = settings?.pureBlack == true,
            onChange = viewModel::changePureBlack,
        )
        // Hidden on phones that cannot do it.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SwitchRow(
                R.string.wallpaper_title,
                R.string.wallpaper_help,
                checked = settings?.wallpaperColors == true,
                onChange = viewModel::changeWallpaperColors,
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
    SettingsCard {
        AboutItem(R.string.about_data, stringResource(R.string.about_data_value))
        AboutItem(R.string.about_version, version)
    }
}

/** Read as one item by a screen reader. */
@Composable
private fun AboutItem(@StringRes title: Int, value: String) {
    Column(modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsEntry(@StringRes title: Int, summary: String, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
