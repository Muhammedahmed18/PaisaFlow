package com.paisaflow.app.ui.transactions

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.money.formatSignedPkr
import com.paisaflow.app.ui.categories.CategoryTile
import com.paisaflow.app.ui.categories.groupShape
import java.time.LocalDate

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    var pickingDates by rememberSaveable { mutableStateOf(false) }

    // Its own Scaffold, so that the Add button moves up while a confirmation shows under it.
    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                // The button does not pass its text on to screen readers, so the icon names it.
                icon = {
                    Icon(painterResource(R.drawable.ic_add), stringResource(R.string.transaction_add))
                },
                text = { Text(stringResource(R.string.add)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            // Room at the end so that the Add button never hides the last row.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.destination_history),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        rangeText(state.choices),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!state.isLedgerEmpty) {
                        SearchField(viewModel.query, viewModel::changeQuery)
                        Filters(state, viewModel, onCustomDates = { pickingDates = true })
                    }
                }
            }
            if (state.loadFailed) {
                item { Message(stringResource(R.string.transaction_load_error)) }
            } else if (state.isLedgerEmpty) {
                item { Message(stringResource(R.string.history_empty)) }
            } else if (!state.isLoading && state.days.isEmpty()) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Message(stringResource(R.string.history_no_results))
                        TextButton(onClick = viewModel::clearFilters) {
                            Text(stringResource(R.string.history_clear))
                        }
                    }
                }
            }
            state.days.forEach { day ->
                item(key = "day-${day.date}") { DayHeading(day.date, state.today) }
                itemsIndexed(day.transactions, key = { _, it -> it.id }) { index, transaction ->
                    TransactionRow(
                        transaction,
                        state.categories[transaction.categoryId],
                        groupShape(index, day.transactions.size),
                        is24Hour,
                        onClick = { onOpen(transaction.id) },
                    )
                }
            }
        }
    }

    if (pickingDates) {
        DateRangeDialog(
            initial = state.choices.range?.let { it.start to it.lastDay } ?: (state.today to state.today),
            latest = state.today,
            onPick = viewModel::chooseDates,
            onDismiss = { pickingDates = false },
        )
    }
}

/** The dates the list covers, which is always in view. */
@Composable
private fun rangeText(choices: HistoryChoices): String {
    val range = choices.range ?: return stringResource(R.string.history_all_dates)
    return if (range.start == range.lastDay) {
        formatDate(range.start)
    } else {
        stringResource(R.string.history_date_range, formatDate(range.start), formatDate(range.lastDay))
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text(stringResource(R.string.history_search)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = if (query.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = { onChange("") }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.history_search_clear))
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Filters(state: HistoryUiState, viewModel: HistoryViewModel, onCustomDates: () -> Unit) {
    val choices = state.choices
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            null to R.string.history_all,
            TransactionType.EXPENSE to R.string.type_expense,
            TransactionType.INCOME to R.string.type_income,
        ).forEach { (type, label) ->
            FilterChip(
                selected = choices.type == type,
                onClick = { viewModel.chooseType(type) },
                label = { Text(stringResource(label)) },
            )
        }
        val chosen = state.categories[choices.categoryId]
        MenuChip(
            label = chosen?.name ?: stringResource(R.string.transaction_category),
            selected = chosen != null,
        ) { close ->
            MenuItem(stringResource(R.string.history_all_categories), close) {
                viewModel.chooseCategory(null)
            }
            state.filterCategories.forEach { category ->
                MenuItem(categoryMenuText(category, choices.type), close) {
                    viewModel.chooseCategory(category.id)
                }
            }
        }
        val presets = listOf(
            DatePreset.ALL to stringResource(R.string.history_all_dates),
            DatePreset.THIS_MONTH to stringResource(R.string.history_this_month),
            DatePreset.LAST_MONTH to stringResource(R.string.history_last_month),
        )
        MenuChip(
            label = when (choices.preset) {
                DatePreset.ALL -> stringResource(R.string.history_dates)
                DatePreset.CUSTOM -> stringResource(R.string.history_custom_dates)
                else -> presets.first { it.first == choices.preset }.second
            },
            selected = choices.preset != DatePreset.ALL,
        ) { close ->
            presets.forEach { (preset, text) ->
                MenuItem(text, close) { viewModel.choosePreset(preset) }
            }
            MenuItem(stringResource(R.string.history_custom_dates), close, onCustomDates)
        }
    }
}

/** With both types in the list, "Other" alone would not say which one is meant. */
@Composable
private fun categoryMenuText(category: Category, type: TransactionType?): String {
    val name = if (category.isArchived) {
        stringResource(R.string.category_archived_named, category.name)
    } else {
        category.name
    }
    if (type != null) return name
    val typeName = stringResource(
        if (category.type == TransactionType.EXPENSE) R.string.type_expense else R.string.type_income,
    )
    return stringResource(R.string.history_category_typed, name, typeName)
}

@Composable
private fun MenuChip(label: String, selected: Boolean, items: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected,
            onClick = { open = true },
            label = { Text(label) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_arrow_drop_down), contentDescription = null) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items { open = false }
        }
    }
}

@Composable
private fun MenuItem(text: String, close: () -> Unit, action: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = {
            close()
            action()
        },
    )
}

@Composable
private fun DayHeading(date: LocalDate, today: LocalDate) {
    val text = formatDayHeading(date, today)
    Text(
        text = when (date) {
            today -> stringResource(R.string.history_today, text)
            today.minusDays(1) -> stringResource(R.string.history_yesterday, text)
            else -> text
        },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp).semantics { heading() },
    )
}

@Composable
private fun TransactionRow(
    transaction: Transaction,
    category: Category?,
    shape: Shape,
    is24Hour: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .clickable(onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            category?.let { CategoryTile(it.icon, it.color) }
            Column(modifier = Modifier.weight(1f)) {
                Text(category?.name.orEmpty(), style = MaterialTheme.typography.titleMedium)
                val detail = transaction.note ?: transaction.time?.let { formatTime(it, is24Hour) }
                if (detail != null) {
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatSignedPkr(transaction.amountPaisa, transaction.type),
                    style = MaterialTheme.typography.titleMedium,
                    color = amountColor(transaction.type),
                )
                Text(
                    stringResource(
                        if (transaction.type == TransactionType.EXPENSE) {
                            R.string.type_expense
                        } else {
                            R.string.type_income
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 32.dp),
    )
}

/** First and last day of a custom range, each picked from a calendar. */
@Composable
private fun DateRangeDialog(
    initial: Pair<LocalDate, LocalDate>,
    latest: LocalDate,
    onPick: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    var from by rememberSaveable { mutableLongStateOf(initial.first.toEpochDay()) }
    var to by rememberSaveable { mutableLongStateOf(initial.second.toEpochDay()) }
    var picking by rememberSaveable { mutableIntStateOf(0) }
    val first = LocalDate.ofEpochDay(from)
    val last = LocalDate.ofEpochDay(to)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.history_custom_dates)) },
        text = {
            Column {
                TextButton(onClick = { picking = 1 }) {
                    Text(stringResource(R.string.history_from, formatDate(first)))
                }
                TextButton(onClick = { picking = 2 }) {
                    Text(stringResource(R.string.history_to, formatDate(last)))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onPick(first, last)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
    if (picking != 0) {
        PickDateDialog(
            initial = if (picking == 1) first else last,
            latest = latest,
            onPick = {
                // Moving one end past the other brings that one along.
                if (picking == 1) {
                    from = it.toEpochDay()
                    to = maxOf(to, from)
                } else {
                    to = it.toEpochDay()
                    from = minOf(from, to)
                }
            },
            onDismiss = { picking = 0 },
        )
    }
}
