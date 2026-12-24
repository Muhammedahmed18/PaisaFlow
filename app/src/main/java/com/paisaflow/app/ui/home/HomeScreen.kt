package com.paisaflow.app.ui.home

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.LedgerEntry
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.listKey
import com.paisaflow.app.domain.money.formatMoney
import com.paisaflow.app.ui.accounts.AccountBalance
import com.paisaflow.app.ui.accounts.AccountTile
import com.paisaflow.app.ui.accounts.accountName
import com.paisaflow.app.ui.categories.groupShape
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.transactions.DeleteTransactionDialog
import com.paisaflow.app.ui.transactions.LedgerRow
import com.paisaflow.app.ui.transactions.amountColor
import com.paisaflow.app.ui.transactions.formatDayHeading
import com.paisaflow.app.ui.transactions.formatTime
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val LARGE_TEXT = 1.3f

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onAdd: () -> Unit,
    onOpen: (LedgerEntry) -> Unit,
    onOpenAccount: (Long) -> Unit,
    snackbar: SnackbarHostState,
    onMessage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDate()
        onPauseOrDispose {}
    }
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)

    // The row held down, while the user is asked whether to delete it.
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val message = viewModel.deleter.message
    LaunchedEffect(message) {
        if (message != null) {
            onMessage(message)
            viewModel.deleter.messageShown()
        }
    }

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
            item(key = "header") { Header(state.today) }
            if (state.loadFailed) {
                item { Text(stringResource(R.string.transaction_load_error)) }
            } else if (!state.isLoading) {
                item(key = "balance") { BalanceCard(state) }
                item(key = "accounts") { AccountCards(state.accountCards, onOpenAccount) }
                item(key = "month") { MonthCards(state) }
                if (state.recent.isEmpty()) {
                    item(key = "empty") { EmptyState() }
                } else {
                    item(key = "recent") {
                        Text(
                            stringResource(R.string.home_recent),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .padding(top = 16.dp)
                                .semantics { heading() },
                        )
                    }
                    // Each day is named once, above its rows, so a row holds only its note or time.
                    state.recent.groupBy { it.date }.forEach { (date, onDay) ->
                        item(key = "day-$date") { DayLabel(date, state.today) }
                        itemsIndexed(onDay, key = { _, it -> it.listKey }) { index, entry ->
                            LedgerRow(
                                entry,
                                state.categories,
                                state.accounts,
                                groupShape(index, onDay.size),
                                detail = entry.note ?: entry.time?.let { formatTime(it, is24Hour) },
                                onClick = { onOpen(entry) },
                                onLongClick = { deleting = entry.listKey },
                            )
                        }
                    }
                }
            }
        }
    }

    state.recent.find { it.listKey == deleting }?.let { entry ->
        DeleteTransactionDialog(
            entry = entry,
            categories = state.categories,
            accounts = state.accounts,
            onConfirm = {
                deleting = null
                viewModel.deleter.delete(entry)
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun Header(today: LocalDate) {
    Column(modifier = Modifier.padding(bottom = 12.dp)) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            DateTimeFormatter.ofPattern("MMMM yyyy").format(today),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BalanceCard(state: HomeUiState) {
    val currency = LocalCurrency.current
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(32.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Read as one item: what the figure is, the figure and what it covers.
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {}.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(R.string.home_balance), style = MaterialTheme.typography.labelLarge)
            Amount(formatMoney(state.balancePaisa, currency), largest = 44.sp)
            val covers = when {
                state.accountCards.any { it.account.excludeFromTotals } -> R.string.home_balance_some_accounts
                state.accountCards.size > 1 -> R.string.home_balance_accounts
                state.openingBalancePaisa == 0L -> R.string.home_balance_all_time
                state.recent.isEmpty() -> R.string.home_balance_opening_only
                else -> R.string.home_balance_with_opening
            }
            Text(stringResource(covers), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** One card for each account, scrolling sideways. A tap shows that account's history. */
@Composable
private fun AccountCards(cards: List<AccountBalance>, onOpen: (Long) -> Unit) {
    val currency = LocalCurrency.current
    Column(modifier = Modifier.padding(top = 12.dp)) {
        Text(
            stringResource(R.string.home_accounts),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(cards, key = { it.account.id }) { card ->
                Surface(
                    onClick = { onOpen(card.account.id) },
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.widthIn(min = 140.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AccountTile(card.account)
                        Text(
                            accountName(card.account),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            formatMoney(card.balancePaisa, currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (card.account.excludeFromTotals) {
                            Text(
                                stringResource(R.string.account_not_in_balance),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCards(state: HomeUiState) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val income = @Composable { modifier: Modifier ->
        SummaryCard(
            label = stringResource(R.string.home_income),
            icon = R.drawable.ic_arrow_downward,
            paisa = state.month.incomePaisa,
            color = amountColor(TransactionType.INCOME),
            modifier = modifier,
        )
    }
    val expenses = @Composable { modifier: Modifier ->
        SummaryCard(
            label = stringResource(R.string.home_expenses),
            icon = R.drawable.ic_arrow_upward,
            paisa = state.month.expensePaisa,
            color = if (dark) Color(0xFFFFB4A6) else Color(0xFFA83A2B),
            modifier = modifier,
        )
    }
    // With large text, side by side is too narrow for the figures.
    if (LocalDensity.current.fontScale >= LARGE_TEXT) {
        Column(
            modifier = Modifier.padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            income(Modifier.fillMaxWidth())
            expenses(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            income(Modifier.weight(1f))
            expenses(Modifier.weight(1f))
        }
    }
}

@Composable
private fun SummaryCard(
    label: String,
    @DrawableRes icon: Int,
    paisa: Long,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val currency = LocalCurrency.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {}.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Amount(formatMoney(paisa, currency), largest = 22.sp, color = color)
        }
    }
}

/** A large figure on one line, made smaller when it would not fit. */
@Composable
private fun Amount(text: String, largest: TextUnit, color: Color = Color.Unspecified) {
    Text(
        text,
        color = color,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = largest),
    )
}

@Composable
private fun DayLabel(date: LocalDate, today: LocalDate) {
    Text(
        when (date) {
            today -> stringResource(R.string.home_recent_today)
            today.minusDays(1) -> stringResource(R.string.home_recent_yesterday)
            else -> formatDayHeading(date, today)
        },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, bottom = 6.dp).semantics { heading() },
    )
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(36.dp),
            modifier = Modifier.size(96.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_wallet), contentDescription = null, modifier = Modifier.size(40.dp))
            }
        }
        Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(R.string.home_empty_text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
    }
}
