package com.paisaflow.app.ui.transactions

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.money.formatSignedPkr
import com.paisaflow.app.ui.categories.CategoryTile

/** One transaction in a list; [detail] is the line under the category's name. */
@Composable
internal fun TransactionRow(
    transaction: Transaction,
    category: Category?,
    shape: Shape,
    detail: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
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
            category?.let { CategoryTile(it.icon, it.color) }
            Column(modifier = Modifier.weight(1f)) {
                Text(category?.name.orEmpty(), style = MaterialTheme.typography.titleMedium)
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
