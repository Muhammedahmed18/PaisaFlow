package com.paisaflow.app.ui.categories

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.paisaflow.app.domain.money.formatMoney
import com.paisaflow.app.ui.components.BackTopBar
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.PrimaryButton
import com.paisaflow.app.ui.components.ToggleRow
import com.paisaflow.app.ui.components.rowColors
import java.time.format.DateTimeFormatter

@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    onBack: () -> Unit,
    onNew: (TransactionType) -> Unit,
    onEdit: (Category) -> Unit,
    onShow: (Category) -> Unit,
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
        onShow,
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
    onShow: (Category) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    // The list, for dragging into order, restoring and editing subcategories.
    var editing by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = editing) { editing = false }
    Surface(modifier = modifier.fillMaxSize()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BackTopBar(stringResource(R.string.categories_title), onBack)
            TypeSelector(state, onSelectType, Modifier.padding(horizontal = 16.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    state.month?.let { DateTimeFormatter.ofPattern("MMMM yyyy").format(it) }.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                )
                FilledTonalButton(onClick = { editing = !editing }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(if (editing) R.string.categories_done else R.string.categories_reorder))
                }
            }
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
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                if (!editing && !state.loadFailed && !state.isLoading) {
                    CategoryTiles(
                        state = state,
                        onShow = onShow,
                        onEdit = onEdit,
                        onNew = { onNew(state.type) },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else LazyColumn(state = listState, modifier = Modifier.fillMaxSize().reorderable(reorder)) {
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
                                shapes = if (held) {
                                    ListItemDefaults.segmentedShapes(0, 1)
                                } else {
                                    ListItemDefaults.segmentedShapes(index, reorder.items.size)
                                },
                                lifted = reorder.isDragging(category.id),
                                modifier = if (held) {
                                    Modifier.zIndex(1f).graphicsLayer { translationY = reorder.offsetOf(category.id) }
                                } else {
                                    // The others slide out of the way.
                                    Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
                                }.semantics { customActions = actions },
                            ) {
                                val label = stringResource(R.string.category_edit, category.name)
                                FilledTonalIconButton(onClick = { onEdit(category) }, shapes = IconButtonDefaults.shapes()) {
                                    Icon(painterResource(R.drawable.ic_edit), label)
                                }
                            }
                        }
                        item { Note(stringResource(R.string.categories_archived_note)) }
                        if (state.archived.isNotEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.categories_archived),
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 8.dp).semantics { heading() },
                                )
                            }
                            itemsIndexed(state.archived, key = { _, it -> it.id }) { index, category ->
                                CategoryRow(category, ListItemDefaults.segmentedShapes(index, state.archived.size)) {
                                    val label = stringResource(R.string.category_restore_named, category.name)
                                    FilledTonalButton(
                                        shapes = ButtonDefaults.shapes(),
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
            if (editing) PrimaryButton(
                text = stringResource(R.string.category_new),
                onClick = { onNew(state.type) },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp).fillMaxWidth(),
            )
        }
    }
}

/** Expense or income, as a connected pair of toggle buttons. */
@Composable
private fun TypeSelector(
    state: CategoriesUiState,
    onSelect: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = state.type
    val currency = LocalCurrency.current
    ToggleRow(modifier) { button ->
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
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(
                            if (type == TransactionType.EXPENSE) R.string.type_expense else R.string.type_income,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        formatMoney(
                            if (type == TransactionType.EXPENSE) state.expensePaisa else state.incomePaisa,
                            currency,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(
    category: Category,
    shapes: ListItemShapes,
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
    SegmentedListItem(
        shapes = shapes,
        colors = rowColors(color),
        elevation = ListItemDefaults.elevation(elevation = elevation),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .padding(bottom = ListItemDefaults.SegmentedGap)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        leadingContent = { CategoryTile(category.icon, category.color) },
        trailingContent = action,
        supportingContent = if (subcategories.isEmpty()) {
            null
        } else {
            {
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
        },
    ) {
        Text(text = category.name, style = MaterialTheme.typography.bodyLarge)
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
