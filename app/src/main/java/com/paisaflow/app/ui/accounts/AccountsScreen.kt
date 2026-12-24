package com.paisaflow.app.ui.accounts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisaflow.app.R
import com.paisaflow.app.domain.money.formatBalance
import com.paisaflow.app.ui.categories.ScreenHeader
import com.paisaflow.app.ui.categories.groupShape
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.isLargeText

@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    onBack: () -> Unit,
    onNew: () -> Unit,
    onEdit: (Long) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val currency = LocalCurrency.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(stringResource(R.string.accounts_title), onBack, Modifier.padding(top = 8.dp))
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    if (state.loadFailed) {
                        item { Note(stringResource(R.string.accounts_load_error)) }
                    } else if (!state.isLoading) {
                        if (state.actionFailed) {
                            item { Note(stringResource(R.string.category_error_save)) }
                        }
                        item {
                            val total = formatBalance(state.totalPaisa, currency)
                            Note(
                                stringResource(R.string.accounts_total, total),
                                warning = state.totalPaisa < 0,
                            )
                        }
                        itemsIndexed(state.active, key = { _, it -> it.account.id }) { index, item ->
                            AccountRow(
                                item,
                                groupShape(index, state.active.size),
                                onClick = { onEdit(item.account.id) },
                            )
                        }
                        item { Note(stringResource(R.string.accounts_archived_note)) }
                        if (state.archived.isNotEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.categories_archived),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 8.dp).semantics { heading() },
                                )
                            }
                            itemsIndexed(state.archived, key = { _, it -> it.account.id }) { index, item ->
                                AccountRow(item, groupShape(index, state.archived.size)) {
                                    val label =
                                        stringResource(R.string.category_restore_named, item.account.name)
                                    TextButton(
                                        onClick = { viewModel.restore(item.account.id) },
                                        modifier = Modifier.semantics { contentDescription = label },
                                    ) {
                                        Text(stringResource(R.string.category_restore))
                                    }
                                }
                            }
                        }
                    }
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
            Button(
                onClick = onNew,
                modifier = Modifier.padding(bottom = 16.dp).fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.account_new), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun AccountRow(
    item: AccountBalance,
    shape: Shape,
    onClick: (() -> Unit)? = null,
    action: @Composable () -> Unit = {},
) {
    val large = isLargeText()
    val balance = @Composable {
        BalanceText(item.balancePaisa, MaterialTheme.typography.titleMedium)
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .then(
                    if (onClick == null) {
                        Modifier
                    } else {
                        Modifier.clickable(
                            onClickLabel = stringResource(R.string.category_edit, item.account.name),
                            onClick = onClick,
                        )
                    },
                )
                .heightIn(min = 64.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AccountTile(item.account)
            Column(modifier = Modifier.weight(1f)) {
                Text(item.account.name, style = MaterialTheme.typography.titleMedium)
                if (item.account.excludeFromTotals) {
                    Text(
                        stringResource(R.string.account_excluded),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // With large text the balance goes under the name, which it would otherwise crush.
                if (large) balance()
            }
            if (!large) balance()
            action()
        }
    }
}

@Composable
private fun Note(text: String, warning: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}
