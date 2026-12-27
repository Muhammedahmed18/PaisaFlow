package com.paisaflow.app.ui.insights

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisaflow.app.R
import com.paisaflow.app.domain.calculation.percentOf
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.money.formatMoney
import com.paisaflow.app.domain.period.DateRange
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.MainTopBar
import com.paisaflow.app.ui.components.ToggleRow
import com.paisaflow.app.ui.transactions.DateRangeDialog
import com.paisaflow.app.ui.transactions.amountColor
import com.paisaflow.app.ui.transactions.formatDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    viewModel: InsightsViewModel,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDate()
        onPauseOrDispose {}
    }
    var pickingDates by rememberSaveable { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            MainTopBar(
                stringResource(R.string.destination_insights),
                scrollBehavior,
                subtitle = rangeText(state.range),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "periods") {
                PeriodToggle(
                    chosen = state.period,
                    onThisMonth = viewModel::chooseThisMonth,
                    onLastMonth = viewModel::chooseLastMonth,
                    onCustom = { pickingDates = true },
                )
            }
            if (state.loadFailed) {
                item { Text(stringResource(R.string.transaction_load_error)) }
            } else if (!state.isLoading) {
                if (state.totals.incomePaisa == 0L && state.totals.expensePaisa == 0L) {
                    item(key = "empty") { EmptyState(state.isLedgerEmpty, onAdd) }
                } else {
                    item(key = "summary") { SummaryCard(state) }
                    item(key = "categories") { CategoryCard(state) }
                }
                if (state.someLeftOut) {
                    item(key = "left-out") {
                        Text(
                            stringResource(R.string.insights_left_out),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (pickingDates) {
        // The calendar offers no future day, so a month still running ends today.
        val first = minOf(state.range.start, state.today)
        val last = minOf(state.range.lastDay, state.today)
        DateRangeDialog(
            initial = first to last,
            latest = state.today,
            onPick = viewModel::chooseDates,
            onDismiss = { pickingDates = false },
        )
    }
}

/** "1 to 31 December 2026" for a whole month, otherwise the two dates. */
@Composable
private fun rangeText(range: DateRange): String = when {
    range == DateRange.of(YearMonth.from(range.start)) -> stringResource(
        R.string.insights_range_one_month,
        range.start.dayOfMonth,
        DateTimeFormatter.ofPattern("d MMMM yyyy").format(range.lastDay),
    )
    range.start == range.lastDay -> formatDate(range.start)
    else -> stringResource(R.string.history_date_range, formatDate(range.start), formatDate(range.lastDay))
}

/** A tick as well as the colour marks the chosen period. */
@Composable
private fun PeriodToggle(
    chosen: InsightsPeriod,
    onThisMonth: () -> Unit,
    onLastMonth: () -> Unit,
    onCustom: () -> Unit,
) {
    ToggleRow { button ->
        InsightsPeriod.entries.forEach { period ->
            val selected = period == chosen
            ToggleButton(
                checked = selected,
                onCheckedChange = {
                    when (period) {
                        InsightsPeriod.THIS_MONTH -> onThisMonth()
                        InsightsPeriod.LAST_MONTH -> onLastMonth()
                        // Also when already chosen, to change the dates.
                        InsightsPeriod.CUSTOM -> onCustom()
                    }
                },
                shapes = when (period) {
                    InsightsPeriod.THIS_MONTH -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    InsightsPeriod.LAST_MONTH -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    InsightsPeriod.CUSTOM -> ButtonGroupDefaults.connectedTrailingButtonShapes()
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
                Text(stringResource(period.label), textAlign = TextAlign.Center)
            }
        }
    }
}

private val InsightsPeriod.label: Int
    @StringRes get() = when (this) {
        InsightsPeriod.THIS_MONTH -> R.string.history_this_month
        InsightsPeriod.LAST_MONTH -> R.string.history_last_month
        InsightsPeriod.CUSTOM -> R.string.insights_custom
    }

@Composable
private fun Card(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

/** Income against expenses, each bar measured against the larger of the two. */
@Composable
private fun SummaryCard(state: InsightsUiState) {
    val currency = LocalCurrency.current
    val totals = state.totals
    val largest = maxOf(totals.incomePaisa, totals.expensePaisa)
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Card(stringResource(R.string.insights_income_expenses)) {
        AmountBar(
            label = stringResource(R.string.home_income),
            paisa = totals.incomePaisa,
            of = largest,
            color = amountColor(TransactionType.INCOME),
            height = 16.dp,
            modifier = Modifier.semantics(mergeDescendants = true) {},
        )
        AmountBar(
            label = stringResource(R.string.home_expenses),
            paisa = totals.expensePaisa,
            of = largest,
            color = if (dark) Color(0xFFFFB4A6) else Color(0xFFA83A2B),
            height = 16.dp,
            modifier = Modifier.semantics(mergeDescendants = true) {},
        )
        val net = totals.netPaisa
        val sentence = when {
            net > 0 -> stringResource(
                when (state.period) {
                    InsightsPeriod.THIS_MONTH -> R.string.insights_kept_this_month
                    InsightsPeriod.LAST_MONTH -> R.string.insights_kept_last_month
                    InsightsPeriod.CUSTOM -> R.string.insights_kept_period
                },
                formatMoney(net, currency),
            )
            net < 0 -> stringResource(R.string.insights_overspent, formatMoney(-net, currency))
            else -> stringResource(R.string.insights_even)
        }
        Text(
            sentence,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Every category spent on, each bar its share of all expenses. */
@Composable
private fun CategoryCard(state: InsightsUiState) {
    val currency = LocalCurrency.current
    val spent = state.totals.expensePaisa
    Card(stringResource(R.string.insights_where)) {
        if (state.spending.isEmpty()) {
            Text(
                stringResource(R.string.insights_no_expenses),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Card
        }
        Text(
            stringResource(R.string.insights_share_of, formatMoney(spent, currency)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.spending.forEach { share ->
            var open by rememberSaveable(share.category.id) { mutableStateOf(false) }
            val percent = percentOf(share.paisa, spent)
            val amount = formatMoney(share.paisa, currency)
            // The bar shows the share only by its length, so the spoken text says it.
            val spoken = if (percent == 0) {
                stringResource(R.string.insights_row_spoken_small, share.category.name, amount)
            } else {
                stringResource(R.string.insights_row_spoken, share.category.name, amount, percent)
            }
            val split = share.parts.isNotEmpty()
            val toggle = stringResource(if (open) R.string.insights_hide_split else R.string.insights_show_split)
            AmountBar(
                label = if (split) share.category.name + if (open) "  ▴" else "  ▾" else share.category.name,
                paisa = share.paisa,
                of = spent,
                color = MaterialTheme.colorScheme.primary,
                height = 10.dp,
                modifier = if (split) {
                    Modifier
                        .clickable(onClickLabel = toggle) { open = !open }
                        .clearAndSetSemantics {
                            contentDescription = spoken
                            onClick(toggle) {
                                open = !open
                                true
                            }
                        }
                } else {
                    Modifier.clearAndSetSemantics { contentDescription = spoken }
                },
            )
            if (split && open) {
                Column(
                    modifier = Modifier.padding(start = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    share.parts.forEach { part ->
                        AmountBar(
                            // The category's own entries are those with no subcategory.
                            label = if (part.category.id == share.category.id) {
                                stringResource(R.string.insights_no_subcategory)
                            } else {
                                part.category.name
                            },
                            paisa = part.paisa,
                            of = share.paisa,
                            color = MaterialTheme.colorScheme.tertiary,
                            height = 6.dp,
                            modifier = Modifier.semantics(mergeDescendants = true) {},
                        )
                    }
                }
            }
        }
    }
}

/** A name and an amount above a bar as long as [paisa] is of [of]. */
@Composable
private fun AmountBar(
    label: String,
    paisa: Long,
    of: Long,
    color: Color,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val currency = LocalCurrency.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // A long amount moves under its name rather than squeezing it.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 8.dp))
            Text(formatMoney(paisa, currency), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            // A float only for drawing; the figures themselves are whole paisa.
            progress = { if (paisa > 0) paisa.toFloat() / of else 0f },
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            // A share of spending is not a task with an end to reach.
            drawStopIndicator = {},
            // The text above already gives the figure.
            modifier = Modifier.fillMaxWidth().height(height).clearAndSetSemantics {},
        )
    }
}

@Composable
private fun EmptyState(isLedgerEmpty: Boolean, onAdd: () -> Unit) {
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
                Icon(painterResource(R.drawable.ic_insights), contentDescription = null, modifier = Modifier.size(40.dp))
            }
        }
        Text(stringResource(R.string.insights_empty_title), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(
                if (isLedgerEmpty) R.string.insights_empty_ledger else R.string.insights_empty_period,
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
        Button(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.transaction_add))
        }
    }
}
