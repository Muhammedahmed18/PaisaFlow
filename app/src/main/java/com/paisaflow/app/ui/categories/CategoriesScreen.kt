package com.paisaflow.app.ui.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.TransactionType

@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    onBack: () -> Unit,
    onNew: (TransactionType) -> Unit,
    onEdit: (Category) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CategoriesContent(state, viewModel::selectType, viewModel::restore, onBack, onNew, onEdit)
}

@Composable
fun CategoriesContent(
    state: CategoriesUiState,
    onSelectType: (TransactionType) -> Unit,
    onRestore: (Long) -> Unit,
    onBack: () -> Unit,
    onNew: (TransactionType) -> Unit,
    onEdit: (Category) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ScreenHeader(stringResource(R.string.categories_title), onBack, Modifier.padding(top = 8.dp))
            TypeSelector(state.type, onSelectType)
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (state.loadFailed) {
                    item { Note(stringResource(R.string.categories_load_error), isError = true) }
                } else if (!state.isLoading) {
                    if (state.actionFailed) {
                        item { Note(stringResource(R.string.category_error_save), isError = true) }
                    }
                    if (state.active.isEmpty()) {
                        item { Note(stringResource(R.string.categories_empty)) }
                    }
                    itemsIndexed(state.active, key = { _, it -> it.id }) { index, category ->
                        CategoryRow(category, groupShape(index, state.active.size)) {
                            val label = stringResource(R.string.category_edit, category.name)
                            IconButton(onClick = { onEdit(category) }) {
                                Icon(painterResource(R.drawable.ic_edit), label)
                            }
                        }
                    }
                    item { Note(stringResource(R.string.categories_archived_note)) }
                    if (state.archived.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.categories_archived),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 8.dp).semantics { heading() },
                            )
                        }
                        itemsIndexed(state.archived, key = { _, it -> it.id }) { index, category ->
                            CategoryRow(category, groupShape(index, state.archived.size)) {
                                val label = stringResource(R.string.category_restore_named, category.name)
                                TextButton(
                                    onClick = { onRestore(category.id) },
                                    modifier = Modifier.semantics { contentDescription = label },
                                ) {
                                    Text(stringResource(R.string.category_restore))
                                }
                            }
                        }
                    }
                }
            }
            Button(
                onClick = { onNew(state.type) },
                modifier = Modifier.padding(bottom = 16.dp).fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.category_new), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Expense or income, as a connected pair of toggle buttons. */
@Composable
private fun TypeSelector(selected: TransactionType, onSelect: (TransactionType) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEachIndexed { index, type ->
            ToggleButton(
                checked = type == selected,
                onCheckedChange = { onSelect(type) },
                shapes = if (index == 0) {
                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { role = Role.RadioButton },
            ) {
                // A tick as well as the colour marks the selected side.
                if (type == selected) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp).size(18.dp),
                    )
                }
                Text(
                    stringResource(
                        if (type == TransactionType.EXPENSE) R.string.type_expense else R.string.type_income,
                    ),
                )
            }
        }
    }
}

/** Rounds the outer corners of the first and last rows, so the rows read as one card. */
internal fun groupShape(index: Int, count: Int): Shape {
    val top = if (index == 0) 24.dp else 4.dp
    val bottom = if (index == count - 1) 24.dp else 4.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
private fun CategoryRow(category: Category, shape: Shape, action: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(start = 12.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryTile(category.icon, category.color)
            Text(
                text = category.name,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            action()
        }
    }
}

@Composable
private fun Note(text: String, isError: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.padding(vertical = 8.dp),
    )
}
