package com.paisaflow.app.ui.transactions

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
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
import com.paisaflow.app.ui.components.BackTopBar
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.PrimaryButton
import com.paisaflow.app.ui.components.rowColors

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
        Column {
            val shown = state as? DetailsUiState.Shown
            val isTransfer = shown?.entry is Transfer
            BackTopBar(
                stringResource(if (isTransfer) R.string.transfer_details else R.string.transaction_details),
                onBack,
            )
            if (state == DetailsUiState.LoadFailed) Problem(stringResource(R.string.transaction_load_error))
            if (shown == null) return@Column
            val entry = shown.entry
            val transaction = entry as? Transaction
            val category = transaction?.let { shown.categories[it.categoryId] }
            val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.extraLargeIncreased,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isTransfer) {
                    TransferTile(Modifier.padding(top = 24.dp))
                } else {
                    category?.let { CategoryTile(it.icon, it.color, Modifier.padding(top = 24.dp)) }
                }
                Text(
                    text = transaction?.let { formatSignedMoney(it.amountPaisa, it.type, currency) }
                        ?: formatMoney(entry.amountPaisa, currency),
                    style = MaterialTheme.typography.displayMediumEmphasized,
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
                    modifier = Modifier.padding(bottom = 24.dp),
                )
                    }
                }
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
                Column(
                    modifier = Modifier.padding(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    rows.forEachIndexed { index, (label, value) ->
                        SegmentedListItem(
                            shapes = ListItemDefaults.segmentedShapes(index, rows.size),
                            colors = rowColors(),
                            overlineContent = { Text(stringResource(label)) },
                        ) {
                            Text(value)
                        }
                    }
                }
            }
            if (deleteFailed) Problem(stringResource(R.string.category_error_save))
            PrimaryButton(
                text = stringResource(R.string.transaction_edit_action),
                onClick = onEdit,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).fillMaxWidth(),
            )
            TextButton(
                onClick = { confirmDelete = true },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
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
