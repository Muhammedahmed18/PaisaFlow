package com.paisaflow.app.ui.transactions

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.LedgerEntry
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.categoryPath
import com.paisaflow.app.domain.model.listKey
import com.paisaflow.app.ui.accounts.accountName
import com.paisaflow.app.ui.components.MainTopBar
import com.paisaflow.app.ui.components.ToggleRow
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onAdd: () -> Unit,
    onOpen: (LedgerEntry) -> Unit,
    onEdit: (LedgerEntry) -> Unit,
    /** An account to filter by on arrival, from a tap on Home. */
    accountRequest: Long?,
    onAccountRequestTaken: () -> Unit,
    categoryRequest: Long?,
    onCategoryRequestTaken: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    var pickingDates by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(categoryRequest) {
        if (categoryRequest != null) {
            viewModel.showCategory(categoryRequest)
            onCategoryRequestTaken()
        }
    }
    LaunchedEffect(accountRequest) {
        if (accountRequest != null) {
            viewModel.clearFilters()
            viewModel.chooseAccount(accountRequest)
            onAccountRequestTaken()
        }
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    // Its own Scaffold, so that the Add button moves up while a confirmation shows under it.
    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            MainTopBar(
                stringResource(R.string.destination_history),
                scrollBehavior,
                subtitle = rangeText(state.choices),
            )
        },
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                itemsIndexed(day.entries, key = { _, it -> it.listKey }) { index, entry ->
                    LedgerRow(
                        entry,
                        state.categories,
                        state.accounts,
                        ListItemDefaults.segmentedShapes(index, day.entries.size),
                        is24Hour = is24Hour,
                        onClick = { onOpen(entry) },
                        onLongClick = { onEdit(entry) },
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
    TextField(
        value = query,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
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
    val types = buildList {
        add(Triple(choices.type == null && !choices.transfersOnly, R.string.history_all) { viewModel.chooseType(null) })
        add(Triple(choices.type == TransactionType.EXPENSE && !choices.transfersOnly, R.string.type_expense) { viewModel.chooseType(TransactionType.EXPENSE) })
        add(Triple(choices.type == TransactionType.INCOME && !choices.transfersOnly, R.string.type_income) { viewModel.chooseType(TransactionType.INCOME) })
        if (state.accounts.size > 1 || choices.transfersOnly) {
            add(Triple(choices.transfersOnly, R.string.type_transfer) { viewModel.chooseTransfers() })
        }
    }
    ToggleRow { button ->
        types.forEachIndexed { index, (selected, label, choose) ->
            ToggleButton(
                checked = selected,
                onCheckedChange = { choose() },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    types.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = button.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
            ) { Text(stringResource(label), maxLines = 1) }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val severalAccounts = state.accounts.size > 1
        if (severalAccounts || choices.accountId != null) {
            val account = state.accounts[choices.accountId]
            MenuChip(
                label = account?.let { accountName(it) } ?: stringResource(R.string.account),
                selected = account != null,
            ) { close ->
                MenuItem(stringResource(R.string.history_all_accounts), close) {
                    viewModel.chooseAccount(null)
                }
                state.accounts.values.forEach { option ->
                    MenuItem(accountName(option), close) { viewModel.chooseAccount(option.id) }
                }
            }
        }
        val chosen = state.categories[choices.categoryId]
        MenuChip(
            label = chosen?.let { categoryPath(it, state.categories) }
                ?: stringResource(R.string.transaction_category),
            selected = chosen != null,
        ) { close ->
            MenuItem(stringResource(R.string.history_all_categories), close) {
                viewModel.chooseCategory(null)
            }
            state.filterCategories.forEach { category ->
                MenuItem(categoryMenuText(category, state.categories, choices.type), close) {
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
private fun categoryMenuText(
    category: Category,
    categories: Map<Long, Category>,
    type: TransactionType?,
): String {
    val path = categoryPath(category, categories)
    val name = if (category.isArchived) stringResource(R.string.category_archived_named, path) else path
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
        DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
                items { open = false }
            }
        }
    }
}

@Composable
private fun MenuItem(text: String, close: () -> Unit, action: () -> Unit) {
    DropdownMenuItem(
        shape = MaterialTheme.shapes.medium,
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
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp).semantics { heading() },
    )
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
