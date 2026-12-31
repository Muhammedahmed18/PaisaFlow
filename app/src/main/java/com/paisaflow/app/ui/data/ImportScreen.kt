package com.paisaflow.app.ui.data

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.csv.CsvFileError
import com.paisaflow.app.domain.csv.CsvRowError
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.money.formatBalance
import com.paisaflow.app.ui.components.BackTopBar
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.PrimaryButton
import com.paisaflow.app.ui.components.SectionCard

/** How many names or bad rows are listed before the rest are only counted. */
internal const val SHOWN = 50

/** What the picked file would add, and the button that adds it. */
@Composable
fun ImportScreen(
    viewModel: ImportViewModel,
    onBack: () -> Unit,
    onImported: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = viewModel.state
    LaunchedEffect(state) { if (state == ImportState.Done) onImported() }

    Surface(modifier = modifier.fillMaxSize()) {
        Column {
            BackTopBar(stringResource(R.string.csv_import_title), onBack)
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                when (state) {
                    ImportState.Reading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                        CircularWavyProgressIndicator(Modifier.size(64.dp))
                    }
                    is ImportState.Failed -> Problem(fileError(state.error))
                    ImportState.Broken -> Problem(stringResource(R.string.csv_import_failed))
                    is ImportState.Columns -> Columns(state, viewModel)
                    is ImportState.Preview ->
                        if (state.summary.badRows.isEmpty() || state.skipBadRows) {
                            Preview(state, viewModel)
                        } else {
                            BadRows(state, viewModel)
                        }
                    ImportState.Done -> Unit
    }
            }
        }
    }
}

@Composable
internal fun Message(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 16.dp))
}

@Composable
private fun Problem(text: String) {
    SectionCard(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(20.dp))
    }
}

@Composable
private fun fileError(error: CsvFileError): String = when (error) {
    CsvFileError.Unreadable -> stringResource(R.string.csv_error_unreadable)
    CsvFileError.TooLarge -> stringResource(R.string.csv_error_too_large)
    CsvFileError.NotCsv -> stringResource(R.string.csv_error_not_csv)
    CsvFileError.Empty -> stringResource(R.string.csv_error_empty)
    is CsvFileError.WrongCurrency ->
        stringResource(R.string.csv_error_currency, error.found, LocalCurrency.current.name)
}

@Composable
private fun rowError(error: CsvRowError): String = stringResource(
    when (error) {
        CsvRowError.TYPE -> R.string.csv_row_type
        CsvRowError.DATE -> R.string.csv_row_date
        CsvRowError.FUTURE_DATE -> R.string.csv_row_future
        CsvRowError.TIME -> R.string.csv_row_time
        CsvRowError.AMOUNT -> R.string.csv_row_amount
        CsvRowError.ACCOUNT_MISSING -> R.string.csv_row_account
        CsvRowError.TO_ACCOUNT_MISSING -> R.string.csv_row_to_account
        CsvRowError.SAME_ACCOUNT -> R.string.csv_row_same_account
        CsvRowError.CATEGORY_MISSING -> R.string.csv_row_category
        CsvRowError.NAME_TOO_LONG -> R.string.csv_row_name_long
        CsvRowError.NOTE_TOO_LONG -> R.string.csv_row_note_long
        CsvRowError.LEFT_OUT -> R.string.csv_row_left_out
        CsvRowError.SECOND_OPENING -> R.string.csv_row_second_opening
        CsvRowError.SIGN -> R.string.csv_row_sign
        CsvRowError.TRANSFER_PAIR -> R.string.csv_row_transfer_pair
        CsvRowError.CURRENCY -> R.string.csv_row_currency
    },
)

@Composable
private fun ColumnScope.BadRows(state: ImportState.Preview, viewModel: ImportViewModel) {
    val rows = state.summary.badRows
    LazyColumn(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Message(pluralStringResource(R.plurals.csv_bad_rows, rows.size, rows.size))
        }
        items(minOf(rows.size, SHOWN)) { index ->
            val row = rows[index]
            ImportCard(stringResource(R.string.csv_row_number, row.number)) {
                Text(rowError(row.error), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (rows.size > SHOWN) {
            item { Message(stringResource(R.string.csv_more, rows.size - SHOWN)) }
        }
    }
    if (state.mapped) ChangeColumns(viewModel)
    PrimaryButton(
        text = pluralStringResource(R.plurals.csv_skip_rows, rows.size, rows.size),
        onClick = { viewModel.changeSkipBadRows(true) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
    )
}

@Composable
private fun ChangeColumns(viewModel: ImportViewModel) {
    TextButton(onClick = viewModel::editColumns, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.csv_change_columns))
    }
}

@Composable
private fun ColumnScope.Preview(state: ImportState.Preview, viewModel: ImportViewModel) {
    val summary = state.summary
    val currency = LocalCurrency.current
    LazyColumn(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (summary.fromTrackWallet) {
            item {
                ImportCard(stringResource(R.string.csv_trackwallet_title)) {
                    Text(
                        stringResource(R.string.csv_trackwallet_text),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        if (summary.badRows.isNotEmpty()) {
            item {
                val count = summary.badRows.size
                ImportCard(pluralStringResource(R.plurals.csv_skipped, count, count)) {
                    TextButton(onClick = { viewModel.changeSkipBadRows(false) }, enabled = !state.saving) {
                        Text(stringResource(R.string.csv_show_rows))
                    }
                }
            }
        }
        if (summary.shortened > 0) {
            item {
                Message(pluralStringResource(R.plurals.csv_shortened, summary.shortened, summary.shortened))
            }
        }
        item {
            ImportCard(stringResource(R.string.csv_to_add)) {
                Line(stringResource(R.string.type_expense), summary.expenses.toString())
                Line(stringResource(R.string.type_income), summary.income.toString())
                Line(stringResource(R.string.csv_transfers), summary.transfers.toString())
            }
        }
        if (summary.duplicates > 0) {
            item {
                ImportCard(
                    pluralStringResource(R.plurals.csv_duplicates, summary.duplicates, summary.duplicates),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = state.addDuplicates,
                                enabled = !state.saving,
                                role = Role.Switch,
                                onValueChange = viewModel::changeAddDuplicates,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.csv_add_duplicates), Modifier.weight(1f))
                        Switch(checked = state.addDuplicates, onCheckedChange = null)
                    }
                }
            }
        }
        if (summary.newAccounts.isNotEmpty()) {
            item { Names(R.string.csv_new_accounts, summary.newAccounts) }
        }
        if (summary.newCategories.isNotEmpty()) {
            item {
                val expense = stringResource(R.string.type_expense)
                val income = stringResource(R.string.type_income)
                Names(
                    R.string.csv_new_categories,
                    summary.newCategories.map {
                        val name = it.parent?.let { parent -> "$parent · ${it.name}" } ?: it.name
                        "$name (${if (it.type == TransactionType.EXPENSE) expense else income})"
                    },
                )
            }
        }
        if (summary.restoredAccounts.isNotEmpty()) {
            item { Names(R.string.csv_restored_accounts, summary.restoredAccounts) }
        }
        if (summary.changedOpenings.isNotEmpty()) {
            item { Names(R.string.csv_changed_openings, summary.changedOpenings) }
        }
        if (summary.keptOpenings.isNotEmpty()) {
            item { Names(R.string.csv_kept_openings, summary.keptOpenings) }
        }
        item {
            ImportCard(stringResource(R.string.csv_balances)) {
                summary.balances.forEach {
                    Line(it.account, formatBalance(it.balancePaisa, currency), it.balancePaisa < 0)
                }
            }
        }
    }
    if (state.mapped) ChangeColumns(viewModel)
    PrimaryButton(
        text = stringResource(
            when {
                state.saving -> R.string.csv_importing
                summary.hasChanges -> R.string.csv_import_confirm
                else -> R.string.csv_nothing_new
            },
        ),
        onClick = viewModel::confirm,
        enabled = summary.hasChanges && !state.saving,
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
    )
}

@Composable
internal fun ImportCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMediumEmphasized,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

/** A label and its value, read together by a screen reader. */
@Composable
private fun Line(label: String, value: String, warning: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(label, Modifier.weight(1f))
        Text(value, color = if (warning) MaterialTheme.colorScheme.error else Color.Unspecified)
    }
}

@Composable
private fun Names(title: Int, names: List<String>) {
    ImportCard(stringResource(title)) {
        names.take(SHOWN).forEach { Text(it) }
        if (names.size > SHOWN) Text(stringResource(R.string.csv_more, names.size - SHOWN))
    }
}
