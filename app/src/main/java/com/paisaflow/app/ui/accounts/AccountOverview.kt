package com.paisaflow.app.ui.accounts

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.calculation.percentOf
import com.paisaflow.app.ui.components.isLargeText
import com.paisaflow.app.ui.components.rowColors

/** The narrowest a part of the bar gets, as a share of the whole, so that it can still be seen. */
private const val SMALLEST_PART = 0.04f

/**
 * What is available and how the money is spread, then the accounts, with those kept in Savings
 * under their own heading. Used by the Accounts screen and the welcome screen.
 */
fun LazyListScope.accountOverview(state: AccountsUiState, onEdit: (Long) -> Unit) {
    // Money an account does not have cannot be a share of anything.
    val held = state.active.fold(0L) { sum, it -> Math.addExact(sum, it.balancePaisa.coerceAtLeast(0)) }
    item(key = "split") { MoneySplitCard(state, held) }
    val (savings, spending) = state.active.partition { it.account.excludeFromTotals }
    listOf(
        Triple(R.string.accounts_title, spending, state.totalPaisa),
        Triple(R.string.account_excluded, savings, state.savingsPaisa),
    ).forEach { (title, rows, total) ->
        if (rows.isEmpty()) return@forEach
        item(key = title) { GroupHeader(stringResource(title), total) }
        itemsIndexed(rows, key = { _, it -> it.account.id }) { index, item ->
            AccountRow(
                item,
                ListItemDefaults.segmentedShapes(index, rows.size),
                share = if (held > 0) percentOf(item.balancePaisa.coerceAtLeast(0), held) else null,
                onClick = { onEdit(item.account.id) },
            )
        }
    }
}

@Composable
private fun MoneySplitCard(state: AccountsUiState, held: Long) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(stringResource(R.string.accounts_available), style = MaterialTheme.typography.labelLarge)
                BalanceText(state.totalPaisa, MaterialTheme.typography.displayMediumEmphasized.copy(fontWeight = FontWeight.Bold))
            }
            SplitBar(state.active.filter { it.balancePaisa > 0 }, held)
            FlowRow(
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.accounts_kept), style = MaterialTheme.typography.bodyMedium)
                BalanceText(state.savingsPaisa, MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** One part for each account with money in it, in its colour and as wide as its share. */
@Composable
private fun SplitBar(accounts: List<AccountBalance>, held: Long) {
    val description = stringResource(R.string.accounts_split)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp)
            .animateContentSize()
            .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (accounts.isEmpty()) {
            Part(MaterialTheme.colorScheme.outlineVariant, Modifier.weight(1f))
        }
        accounts.forEach {
            val share = it.balancePaisa.toFloat() / held
            Part(Color(it.account.color), Modifier.weight(share.coerceAtLeast(SMALLEST_PART)))
        }
    }
}

@Composable
private fun Part(color: Color, modifier: Modifier) {
    Box(modifier = modifier.height(16.dp).background(color, CircleShape))
}

@Composable
private fun GroupHeader(title: String, totalPaisa: Long) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        BalanceText(totalPaisa, MaterialTheme.typography.titleSmall)
    }
}

/** [share] is the percentage of all the money that is in this account, if it is to be shown. */
@Composable
internal fun AccountRow(
    item: AccountBalance,
    shapes: ListItemShapes,
    share: Int? = null,
    onClick: (() -> Unit)? = null,
    action: @Composable () -> Unit = {},
) {
    val large = isLargeText()
    val balance = @Composable {
        BalanceText(item.balancePaisa, MaterialTheme.typography.titleMedium)
    }
    val modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap).heightIn(min = 64.dp)
    val tile = @Composable { AccountTile(item.account) }
    // With large text the balance goes under the name, which it would otherwise crush.
    val trailing = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!large) balance()
            action()
        }
    }
    val supporting: (@Composable () -> Unit)? = if (share != null || large) {
        {
            Column {
                if (share != null) Text(stringResource(R.string.accounts_share, share))
                if (large) balance()
            }
        }
    } else {
        null
    }
    val name = @Composable { Text(item.account.name, style = MaterialTheme.typography.titleMedium) }
    if (onClick == null) {
        SegmentedListItem(
            shapes = shapes,
            modifier = modifier,
            colors = rowColors(),
            verticalAlignment = Alignment.CenterVertically,
            leadingContent = tile,
            trailingContent = trailing,
            supportingContent = supporting,
            content = name,
        )
    } else {
        val edit = stringResource(R.string.category_edit, item.account.name)
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            modifier = modifier.semantics { onClick(label = edit, action = null) },
            colors = rowColors(),
            verticalAlignment = Alignment.CenterVertically,
            leadingContent = tile,
            trailingContent = trailing,
            supportingContent = supporting,
            content = name,
        )
    }
}
