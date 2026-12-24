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
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.money.formatSignedPkr
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Deletes from a list. A view model holds it, so that turning the phone does not stop it. */
class TransactionDeleter(
    private val transactions: TransactionRepository,
    private val scope: CoroutineScope,
) {
    /** What to tell the user about the last delete, until [messageShown] is called. */
    var message by mutableStateOf<Int?>(null)
        private set

    fun delete(id: Long) {
        scope.launch {
            message = try {
                if (transactions.delete(id)) R.string.transaction_deleted else null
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
    transaction: Transaction,
    category: Category?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.transaction_delete_title)) },
        text = {
            Text(
                stringResource(
                    R.string.transaction_delete_text,
                    formatSignedPkr(transaction.amountPaisa, transaction.type),
                    category?.name.orEmpty(),
                    formatDate(transaction.date),
                ),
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
