package com.paisaflow.app.ui.categories

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.CategoryIcon
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.ui.components.ToggleRow

@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    onBack: () -> Unit,
    onNew: (TransactionType) -> Unit,
    onEdit: (Category) -> Unit,
    snackbar: SnackbarHostState,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CategoriesContent(
        state,
        viewModel::selectType,
        viewModel::restore,
        viewModel::reorder,
        onBack,
        onNew,
        onEdit,
        snackbar,
    )
}

@Composable
fun CategoriesContent(
    state: CategoriesUiState,
    onSelectType: (TransactionType) -> Unit,
    onRestore: (Long) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onBack: () -> Unit,
    onNew: (TransactionType) -> Unit,
    onEdit: (Category) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ScreenHeader(stringResource(R.string.categories_title), onBack, Modifier.padding(top = 8.dp))
            TypeSelector(state.type, onSelectType)
            val listState = rememberLazyListState()
            val haptics = LocalHapticFeedback.current
            val scope = rememberCoroutineScope()
            val save by rememberUpdatedState(onReorder)
            // A new list from the database, or a failed save, starts again from what is stored.
            val reorder = remember(state.active, state.actionFailed) {
                ReorderState(
                    initial = state.active,
                    listState = listState,
                    // The error note sits above the categories when there is one.
                    firstIndex = if (state.actionFailed) 1 else 0,
                    scope = scope,
                    haptics = haptics,
                    onReorder = { save(it) },
                )
            }
            AutoScroll(reorder)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize().reorderable(reorder)) {
                    if (state.loadFailed) {
                        item { Note(stringResource(R.string.categories_load_error), isError = true) }
                    } else if (!state.isLoading) {
                        if (state.actionFailed) {
                            item { Note(stringResource(R.string.category_error_save), isError = true) }
                        }
                        if (state.active.isEmpty()) {
                            item { Note(stringResource(R.string.categories_empty)) }
                        }
                        itemsIndexed(reorder.items, key = { _, it -> it.id }) { index, category ->
                            val moveUp = stringResource(R.string.category_move_up)
                            val moveDown = stringResource(R.string.category_move_down)
                            val actions = buildList {
                                if (index > 0) {
                                    add(CustomAccessibilityAction(moveUp) { reorder.step(category.id, -1) })
                                }
                                if (index < reorder.items.lastIndex) {
                                    add(CustomAccessibilityAction(moveDown) { reorder.step(category.id, 1) })
                                }
                            }
                            val held = reorder.isHeld(category.id)
                            CategoryRow(
                                category = category,
                                subcategories = state.subcategories[category.id].orEmpty(),
                                onEditSubcategory = onEdit,
                                shape = if (held) RoundedCornerShape(24.dp) else groupShape(index, reorder.items.size),
                                lifted = reorder.isDragging(category.id),
                                modifier = if (held) {
                                    Modifier.zIndex(1f).graphicsLayer { translationY = reorder.offsetOf(category.id) }
                                } else {
                                    // The others slide out of the way.
                                    Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
                                }.semantics { customActions = actions },
                            ) {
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
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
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
    ToggleRow { button ->
        listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEachIndexed { index, type ->
            ToggleButton(
                checked = type == selected,
                onCheckedChange = { onSelect(type) },
                shapes = if (index == 0) {
                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                },
                modifier = button.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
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
private fun CategoryRow(
    category: Category,
    shape: Shape,
    modifier: Modifier = Modifier,
    lifted: Boolean = false,
    subcategories: List<Category> = emptyList(),
    onEditSubcategory: (Category) -> Unit = {},
    action: @Composable () -> Unit,
) {
    val elevation by animateDpAsState(if (lifted) 6.dp else 0.dp, label = "elevation")
    val scale by animateFloatAsState(if (lifted) 1.03f else 1f, label = "scale")
    val color by animateColorAsState(
        if (lifted) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "color",
    )
    Surface(
        color = color,
        shape = shape,
        shadowElevation = elevation,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(start = 12.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryTile(category.icon, category.color)
            Column(modifier = Modifier.weight(1f).padding(vertical = if (subcategories.isEmpty()) 0.dp else 12.dp)) {
                Text(text = category.name, style = MaterialTheme.typography.bodyLarge)
                if (subcategories.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        subcategories.forEach { child ->
                            val label = stringResource(R.string.category_edit, child.name)
                            AssistChip(
                                onClick = { onEditSubcategory(child) },
                                label = { Text(child.name) },
                                leadingIcon = {
                                    Icon(
                                        painterResource(CategoryIcon.fromKey(child.icon).drawableRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                modifier = Modifier.semantics { contentDescription = label },
                            )
                        }
                    }
                }
            }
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
