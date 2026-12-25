package com.paisaflow.app.ui.transactions

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.LedgerEntry
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.Transfer
import com.paisaflow.app.domain.model.categoryPath
import com.paisaflow.app.domain.money.formatMoney
import com.paisaflow.app.domain.money.formatSignedMoney
import com.paisaflow.app.ui.components.LocalCurrency

/** Asks before a transaction is deleted, naming it so that the wrong one is noticed. */
@Composable
fun DeleteTransactionDialog(
    entry: LedgerEntry,
    categories: Map<Long, Category>,
    accounts: Map<Long, Account>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val currency = LocalCurrency.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (entry is Transfer) R.string.transfer_delete_title else R.string.transaction_delete_title,
                ),
            )
        },
        text = {
            Text(
                when (entry) {
                    is Transaction -> stringResource(
                        R.string.transaction_delete_text,
                        formatSignedMoney(entry.amountPaisa, entry.type, currency),
                        categories[entry.categoryId]?.let { categoryPath(it, categories) }.orEmpty(),
                        formatDate(entry.date),
                    )
                    is Transfer -> stringResource(
                        R.string.transfer_delete_text,
                        formatMoney(entry.amountPaisa, currency),
                        transferRoute(entry, accounts),
                        formatDate(entry.date),
                    )
                },
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.category_delete_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
