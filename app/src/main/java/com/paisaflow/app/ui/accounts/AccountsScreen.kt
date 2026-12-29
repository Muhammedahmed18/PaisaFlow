package com.paisaflow.app.ui.accounts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisaflow.app.R
import com.paisaflow.app.ui.components.BackTopBar

@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    onBack: () -> Unit,
    onNew: () -> Unit,
    onEdit: (Long) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier = modifier.fillMaxSize()) {
        Column {
            BackTopBar(stringResource(R.string.accounts_title), onBack)
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    if (state.loadFailed) {
                        item { Note(stringResource(R.string.accounts_load_error)) }
                    } else if (!state.isLoading) {
                        if (state.actionFailed) {
                            item { Note(stringResource(R.string.category_error_save)) }
                        }
                        accountOverview(state, onEdit)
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
                                AccountRow(item, ListItemDefaults.segmentedShapes(index, state.archived.size)) {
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
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.account_new), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}
