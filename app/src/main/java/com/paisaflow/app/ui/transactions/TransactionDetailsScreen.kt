package com.paisaflow.app.ui.transactions

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.Transfer
import com.paisaflow.app.domain.model.categoryPath
import com.paisaflow.app.domain.money.formatMoney
import com.paisaflow.app.domain.money.formatSignedMoney
import com.paisaflow.app.ui.accounts.accountName
import com.paisaflow.app.ui.categories.CategoryTile
import com.paisaflow.app.ui.categories.ScreenHeader
import com.paisaflow.app.ui.components.LocalCurrency

@Composable
fun TransactionDetailsScreen(
    viewModel: TransactionDetailsViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel.isDeleted, state) {
        if (viewModel.isDeleted) onDeleted() else if (state == DetailsUiState.Gone) onBack()
    }
    TransactionDetailsContent(state, viewModel.deleteFailed, onBack, onEdit, viewModel::delete)
}

@Composable
fun TransactionDetailsContent(
    state: DetailsUiState,
    deleteFailed: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currency = LocalCurrency.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            val shown = state as? DetailsUiState.Shown
            val isTransfer = shown?.entry is Transfer
            ScreenHeader(
                stringResource(if (isTransfer) R.string.transfer_details else R.string.transaction_details),
                onBack,
                Modifier.padding(top = 8.dp),
            )
            if (state == DetailsUiState.LoadFailed) Problem(stringResource(R.string.transaction_load_error))
            if (shown == null) return@Column
            val entry = shown.entry
            val transaction = entry as? Transaction
            val category = transaction?.let { shown.categories[it.categoryId] }
            val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (isTransfer) {
                    TransferTile(Modifier.padding(top = 8.dp))
                } else {
                    category?.let { CategoryTile(it.icon, it.color, Modifier.padding(top = 8.dp)) }
                }
                Text(
                    text = transaction?.let { formatSignedMoney(it.amountPaisa, it.type, currency) }
                        ?: formatMoney(entry.amountPaisa, currency),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = transaction?.let { amountColor(it.type) } ?: MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(
                        when (transaction?.type) {
                            TransactionType.EXPENSE -> R.string.type_expense
                            TransactionType.INCOME -> R.string.type_income
                            null -> R.string.type_transfer
                        },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
                val categoryName = category?.let {
                    val path = categoryPath(it, shown.categories)
                    if (it.isArchived) stringResource(R.string.category_archived_named, path) else path
                }.orEmpty()
                val names = when (entry) {
                    is Transaction -> listOf(
                        R.string.transaction_category to categoryName,
                        R.string.account to accountName(shown.accounts[entry.accountId]),
                    )
                    is Transfer -> listOf(
                        R.string.transfer_from to accountName(shown.accounts[entry.fromAccountId]),
                        R.string.transfer_to to accountName(shown.accounts[entry.toAccountId]),
                    )
                }
                val rows = names + listOfNotNull(
                    R.string.transaction_date to formatDate(entry.date),
                    entry.time?.let { R.string.transaction_time_label to formatTime(it, is24Hour) },
                    entry.note?.let { R.string.transaction_note_label to it },
                )
                rows.forEachIndexed { index, (label, value) ->
                    val top = if (index == 0) 24.dp else 4.dp
                    val bottom = if (index == rows.lastIndex) 24.dp else 4.dp
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(top, top, bottom, bottom),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                stringResource(label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(value, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            if (deleteFailed) Problem(stringResource(R.string.category_error_save))
            Button(
                onClick = onEdit,
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.transaction_edit_action), style = MaterialTheme.typography.titleMedium)
            }
            TextButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.transaction_delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmDelete && state is DetailsUiState.Shown) {
        DeleteTransactionDialog(
            entry = state.entry,
            categories = state.categories,
            accounts = state.accounts,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
