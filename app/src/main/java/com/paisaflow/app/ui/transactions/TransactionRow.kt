package com.paisaflow.app.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.LedgerEntry
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.Transfer
import com.paisaflow.app.domain.model.categoryPath
import com.paisaflow.app.domain.money.formatMoney
import com.paisaflow.app.domain.money.formatSignedMoney
import com.paisaflow.app.ui.accounts.accountName
import com.paisaflow.app.ui.categories.CategoryTile
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.isLargeText

/** "Bank to Cash". */
@Composable
fun transferRoute(transfer: Transfer, accounts: Map<Long, Account>): String = stringResource(
    R.string.transfer_route,
    accountName(accounts[transfer.fromAccountId]),
    accountName(accounts[transfer.toAccountId]),
)

/** The tile that stands for a transfer where a transaction shows its category's. */
@Composable
fun TransferTile(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(40.dp)
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_transfer),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * One entry in a list, laid out the same with or without a note. The title is the note, or else
 * the category or the transfer's accounts. The line under it has what the title does not say, then
 * the account once there is more than one, then the time.
 */
@Composable
internal fun LedgerRow(
    entry: LedgerEntry,
    categories: Map<Long, Category>,
    accounts: Map<Long, Account>,
    shape: Shape,
    is24Hour: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val currency = LocalCurrency.current
    val category = (entry as? Transaction)?.let { categories[it.categoryId] }
    val name = when (entry) {
        is Transaction -> category?.let { categoryPath(it, categories) }.orEmpty()
        is Transfer -> transferRoute(entry, accounts)
    }
    val note = entry.note
    val account = (entry as? Transaction)
        ?.let { accounts[it.accountId].takeIf { accounts.size > 1 } }
        ?.let { accountName(it) }
    val details = listOfNotNull(name.takeIf { note != null }, account).joinToString(" · ")
    val time = entry.time?.let { formatTime(it, is24Hour) }
    val large = isLargeText()
    val amount = @Composable {
        Column(horizontalAlignment = if (large) Alignment.Start else Alignment.End) {
            Text(
                if (entry is Transaction) {
                    formatSignedMoney(entry.amountPaisa, entry.type, currency)
                } else {
                    formatMoney(entry.amountPaisa, currency)
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (entry is Transaction) {
                    amountColor(entry.type)
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            Text(
                stringResource(
                    when {
                        entry !is Transaction -> R.string.type_transfer
                        entry.type == TransactionType.EXPENSE -> R.string.type_expense
                        else -> R.string.type_income
                    },
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .combinedClickable(
                    onClick = onClick,
                    onLongClickLabel = stringResource(R.string.transaction_edit),
                    onLongClick = onLongClick,
                )
                .heightIn(min = 64.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (entry is Transfer) TransferTile() else category?.let { CategoryTile(it.icon, it.color) }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    note ?: name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = if (note != null) 1 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                )
                if (details.isNotEmpty() || time != null) Details(details, time)
                // With large text the amount goes under the title, which it would otherwise crush.
                if (large) amount()
            }
            if (!large) amount()
        }
    }
}

/** The time keeps its full width, so that long names are cut short before it is. */
@Composable
private fun Details(details: String, time: String?) {
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row {
        if (details.isNotEmpty()) {
            Text(
                details,
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (time != null) {
            Text(if (details.isEmpty()) time else " · $time", style = style, color = color, maxLines = 1)
        }
    }
}
