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
 * One entry in a list; [detail] is the line under the title. A transaction also names its account
 * there once the user has more than one.
 */
@Composable
internal fun LedgerRow(
    entry: LedgerEntry,
    categories: Map<Long, Category>,
    accounts: Map<Long, Account>,
    shape: Shape,
    detail: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val currency = LocalCurrency.current
    val category = (entry as? Transaction)?.let { categories[it.categoryId] }
    val title: String
    val subtitle: String?
    when (entry) {
        is Transaction -> {
            title = category?.name.orEmpty()
            val account = accounts[entry.accountId].takeIf { accounts.size > 1 }
            subtitle = listOfNotNull(account?.let { accountName(it) }, detail)
                .joinToString(" · ")
                .ifEmpty { null }
        }
        is Transfer -> {
            title = transferRoute(entry, accounts)
            subtitle = detail
        }
    }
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
                    onLongClickLabel = stringResource(R.string.transaction_delete),
                    onLongClick = onLongClick,
                )
                .heightIn(min = 64.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (entry is Transfer) TransferTile() else category?.let { CategoryTile(it.icon, it.color) }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // With large text the amount goes under the title, which it would otherwise crush.
                if (large) amount()
            }
            if (!large) amount()
        }
    }
}
