package com.paisaflow.app.ui.data

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.csv.CsvTable
import com.paisaflow.app.domain.csv.DateOrder
import com.paisaflow.app.domain.csv.DecimalMark
import com.paisaflow.app.domain.csv.ImportField
import com.paisaflow.app.domain.csv.questionsFor

/** What the app took each column to be, for the user to correct. */
@Composable
internal fun ColumnScope.Columns(state: ImportState.Columns, viewModel: ImportViewModel) {
    val mapping = state.mapping
    val questions = remember(state.table, mapping) { questionsFor(state.table, mapping) }
    LazyColumn(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Message(stringResource(R.string.csv_columns_intro)) }
        if (questions.dateOrder) {
            item {
                Question(
                    stringResource(R.string.csv_date_order),
                    listOf(stringResource(R.string.csv_day), stringResource(R.string.csv_month)),
                    mapping.dateOrder.ordinal,
                ) { viewModel.changeMapping(mapping.copy(dateOrder = DateOrder.entries[it])) }
            }
        }
        if (questions.decimalMark) {
            item {
                Question(
                    stringResource(R.string.csv_decimal_mark),
                    listOf("1.25", "1,25"),
                    mapping.decimalMark.ordinal,
                ) { viewModel.changeMapping(mapping.copy(decimalMark = DecimalMark.entries[it])) }
            }
        }
        if (questions.direction) {
            item {
                Question(
                    stringResource(R.string.csv_plain_amount),
                    listOf(stringResource(R.string.type_expense), stringResource(R.string.type_income)),
                    if (mapping.unsignedIsIncome) 1 else 0,
                ) { viewModel.changeMapping(mapping.copy(unsignedIsIncome = it == 1)) }
            }
        }
        if (questions.account && state.accounts.isNotEmpty()) {
            item {
                Question(
                    stringResource(R.string.csv_default_account),
                    state.accounts,
                    state.accounts.indexOf(mapping.defaultAccount),
                ) { viewModel.changeMapping(mapping.copy(defaultAccount = state.accounts[it])) }
            }
        }
        ImportField.entries.forEach { field ->
            item(key = field) {
                FieldCard(state.table, field, mapping.columns[field]) { viewModel.changeColumn(field, it) }
            }
        }
    }
    Button(
        onClick = viewModel::confirmColumns,
        enabled = mapping.isComplete,
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 56.dp),
    ) {
        Text(stringResource(R.string.csv_continue))
    }
}

private val ImportField.label: Int
    get() = when (this) {
        ImportField.DATE -> R.string.csv_field_date
        ImportField.TIME -> R.string.csv_field_time
        ImportField.AMOUNT -> R.string.csv_field_amount
        ImportField.MONEY_OUT -> R.string.csv_field_money_out
        ImportField.MONEY_IN -> R.string.csv_field_money_in
        ImportField.TYPE -> R.string.csv_field_type
        ImportField.CATEGORY -> R.string.csv_field_category
        ImportField.SUBCATEGORY -> R.string.csv_field_subcategory
        ImportField.ACCOUNT -> R.string.csv_field_account
        ImportField.TO_ACCOUNT -> R.string.csv_field_to_account
        ImportField.NOTE -> R.string.csv_field_note
        ImportField.CURRENCY -> R.string.csv_field_currency
    }

@Composable
private fun columnName(table: CsvTable, column: Int): String =
    table.names.getOrNull(column) ?: stringResource(R.string.csv_column_number, column + 1)

/** The first few different values, so the user can tell the column is the right one. */
private fun examples(table: CsvTable, column: Int): String = table.lines.asSequence()
    .mapNotNull { line -> line.cells.getOrNull(column)?.takeIf { it.isNotEmpty() } }
    .distinct()
    .take(3)
    .joinToString("  ·  ") { if (it.length > 24) it.take(24) + "…" else it }

@Composable
private fun FieldCard(table: CsvTable, field: ImportField, column: Int?, onChoose: (Int?) -> Unit) {
    var open by rememberSaveable(field) { mutableStateOf(false) }
    val notUsed = stringResource(R.string.csv_not_used)
    Box {
        ImportCard(stringResource(field.label)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.DropdownList) { open = true },
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    column?.let { columnName(table, it) + "  ▾" } ?: "$notUsed  ▾",
                    color = if (column == null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                if (column != null) {
                    Text(
                        stringResource(R.string.csv_examples, examples(table, column)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(notUsed) },
                onClick = {
                    open = false
                    onChoose(null)
                },
            )
            table.names.indices.forEach { index ->
                DropdownMenuItem(
                    text = { Text(columnName(table, index)) },
                    onClick = {
                        open = false
                        onChoose(index)
                    },
                )
            }
        }
    }
}

@Composable
private fun Question(title: String, options: List<String>, chosen: Int, onChoose: (Int) -> Unit) {
    ImportCard(title) {
        Column(Modifier.selectableGroup()) {
            options.forEachIndexed { index, option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(selected = index == chosen, role = Role.RadioButton) { onChoose(index) },
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = index == chosen, onClick = null)
                    Text(option)
                }
            }
        }
    }
}
