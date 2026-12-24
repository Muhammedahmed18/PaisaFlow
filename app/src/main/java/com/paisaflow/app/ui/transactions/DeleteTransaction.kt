package com.paisaflow.app.ui.transactions

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.paisaflow.app.R
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.LedgerEntry
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.Transfer
import com.paisaflow.app.domain.money.formatMoney
import com.paisaflow.app.domain.money.formatSignedMoney
import com.paisaflow.app.ui.components.LocalCurrency
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Deletes from a list. A view model holds it, so that turning the phone does not stop it. */
class TransactionDeleter(
    private val transactions: TransactionRepository,
    private val transfers: TransferRepository,
    private val scope: CoroutineScope,
) {
    /** What to tell the user about the last delete, until [messageShown] is called. */
    var message by mutableStateOf<Int?>(null)
        private set

    fun delete(entry: LedgerEntry) {
        scope.launch {
            message = try {
                when (entry) {
                    is Transaction ->
                        R.string.transaction_deleted.takeIf { transactions.delete(entry.id) }
                    is Transfer -> R.string.transfer_deleted.takeIf { transfers.delete(entry.id) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                R.string.category_error_save
            }
        }
    }

    fun messageShown() {
        message = null
    }
}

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
                        categories[entry.categoryId]?.name.orEmpty(),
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
