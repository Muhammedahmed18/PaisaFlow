package com.paisaflow.app.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.CategoryColor
import com.paisaflow.app.domain.model.CategoryIcon
import com.paisaflow.app.domain.model.MAX_CATEGORY_NAME_LENGTH
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.ui.components.ChipRow
import com.paisaflow.app.ui.components.FormSheet

@Composable
fun CategoryEditorScreen(
    viewModel: CategoryEditorViewModel,
    onClose: (CategoryChange?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    var addingSubcategory by rememberSaveable { mutableStateOf(false) }
    val title = when {
        viewModel.categoryId != null -> R.string.category_edit_title
        viewModel.type == TransactionType.EXPENSE -> R.string.category_new_expense
        else -> R.string.category_new_income
    }

    FormSheet(
        title = stringResource(title),
        hasUnsavedInput = { viewModel.hasUnsavedInput },
        isFinished = viewModel.isFinished,
        onClose = { onClose(viewModel.change) },
        modifier = modifier,
    ) {
        if (!viewModel.isReady) {
            if (viewModel.error != null) {
                Text(
                    stringResource(R.string.category_error_save),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            return@FormSheet
        }
        Column(
            // As tall as the form needs, and scrolling when the keyboard leaves less room.
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NameField(viewModel)
            // One with new subcategories waiting is a main category.
            if (viewModel.parents.isNotEmpty() && viewModel.newSubcategories.isEmpty()) {
                SectionTitle(stringResource(R.string.category_parent))
                // Null stands for a main category.
                ChipRow(listOf(null) + viewModel.parents, viewModel.parentId, { it?.id }) { parent, selected ->
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.changeParent(parent?.id) },
                        label = { Text(parent?.name ?: stringResource(R.string.category_parent_none)) },
                    )
                }
            }
            if (viewModel.parentId == null) Subcategories(viewModel) { addingSubcategory = true }
            // A subcategory takes the colour of the category it is under.
            val parent = viewModel.parents.find { it.id == viewModel.parentId }
            val color = parent?.color ?: viewModel.color
            if (parent == null) {
                SectionTitle(stringResource(R.string.category_colour))
                ColorPicker(viewModel.color, viewModel::changeColor)
            }
            SectionTitle(stringResource(R.string.category_icon))
            IconPicker(
                CategoryIcon.entries.map { IconChoice(it.key, it.drawableRes, it.labelRes) },
                viewModel.icon,
                color,
                viewModel::changeIcon,
            )
        }
        Row(
            modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Beside Save, where the transaction form has it, so that it is never scrolled away.
            if (viewModel.categoryId != null) {
                OutlinedButton(
                    onClick = { confirmRemove = true },
                    enabled = !viewModel.isBusy && !viewModel.isFinished,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_delete),
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp).size(20.dp),
                    )
                    Text(
                        stringResource(
                            if (viewModel.isInUse) {
                                R.string.category_archive_confirm
                            } else {
                                R.string.category_delete_confirm
                            },
                        ),
                    )
                }
            }
            Button(
                onClick = viewModel::save,
                enabled = !viewModel.isBusy && !viewModel.isFinished,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    if (addingSubcategory) {
        SubcategoryDialog(viewModel::addSubcategory) { addingSubcategory = false }
    }

    if (confirmRemove) {
        val inUse = viewModel.isInUse
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = {
                Text(
                    stringResource(
                        if (inUse) R.string.category_archive_title else R.string.category_delete_title,
                        viewModel.savedName,
                    ),
                )
            },
            text = {
                Text(
                    stringResource(
                        if (inUse) R.string.category_archive_text else R.string.category_delete_text,
                    ) + if (viewModel.hasSubcategories) {
                        " " + stringResource(R.string.category_remove_subcategories)
                    } else {
                        ""
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemove = false
                        viewModel.remove()
                    },
                ) {
                    Text(
                        stringResource(
                            if (inUse) R.string.category_archive_confirm else R.string.category_delete_confirm,
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** What is under this category, and a way to type in more. */
@Composable
private fun Subcategories(viewModel: CategoryEditorViewModel, onAdd: () -> Unit) {
    SectionTitle(stringResource(R.string.category_subcategories))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        viewModel.subcategories.forEach { child ->
            // Only a label here; a subcategory is edited from the Categories screen.
            SuggestionChip(
                onClick = {},
                enabled = false,
                label = { Text(child.name) },
                colors = SuggestionChipDefaults.suggestionChipColors(
                    disabledLabelColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        }
        viewModel.newSubcategories.forEach { name ->
            val remove = stringResource(R.string.category_subcategory_remove, name)
            InputChip(
                selected = false,
                onClick = { viewModel.removeNewSubcategory(name) },
                label = { Text(name) },
                trailingIcon = {
                    Icon(
                        painterResource(R.drawable.ic_close),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier.semantics { contentDescription = remove },
            )
        }
        AssistChip(
            onClick = onAdd,
            label = { Text(stringResource(R.string.category_subcategory_add)) },
            leadingIcon = {
                Icon(
                    painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
        )
    }
}

@Composable
private fun SubcategoryDialog(onAdd: (String) -> EditorError?, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<EditorError?>(null) }
    val focus = remember { FocusRequester() }
    fun add() {
        error = onAdd(name)
        if (error == null) onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.category_subcategory_new)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(MAX_CATEGORY_NAME_LENGTH)
                    error = null
                },
                label = { Text(stringResource(R.string.category_name)) },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let {
                    {
                        Text(
                            stringResource(
                                if (it == EditorError.BlankName) {
                                    R.string.category_error_blank
                                } else {
                                    R.string.category_error_duplicate
                                },
                            ),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { add() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton(onClick = ::add) { Text(stringResource(R.string.add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun NameField(viewModel: CategoryEditorViewModel) {
    val error = viewModel.error
    OutlinedTextField(
        value = viewModel.name,
        onValueChange = viewModel::changeName,
        label = { Text(stringResource(R.string.category_name)) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let {
            {
                Text(
                    stringResource(
                        when (it) {
                            EditorError.BlankName -> R.string.category_error_blank
                            EditorError.DuplicateName -> R.string.category_error_duplicate
                            is EditorError.ArchivedName -> R.string.category_error_archived
                            EditorError.Failed -> R.string.category_error_save
                        },
                    ),
                )
            }
        },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { viewModel.save() }),
        modifier = Modifier.fillMaxWidth(),
    )
    if (error is EditorError.ArchivedName) {
        TextButton(onClick = { viewModel.restoreArchived(error.id) }) {
            Text(stringResource(R.string.category_restore_instead))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() },
    )
}

/** One row to swipe, so that the form stays short. */
@Composable
internal fun ColorPicker(selected: Int, onSelect: (Int) -> Unit) {
    ChipRow(CategoryColor.entries, selected, { it.argb }, Modifier.selectableGroup()) { color, isSelected ->
        val label = stringResource(color.labelRes)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color(color.argb))
                .selectable(isSelected, role = Role.RadioButton) { onSelect(color.argb) }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = Color.White)
            }
        }
    }
}

internal data class IconChoice(val key: String, val drawable: Int, val label: Int)

private const val ICON_ROWS = 3
private val ICON_SIZE = 48.dp
private val ICON_GAP = 8.dp

/** A few rows that swipe sideways: however many icons there are, the form stays the same height. */
@Composable
internal fun IconPicker(choices: List<IconChoice>, selected: String, color: Int, onSelect: (String) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val rows = if (choices.size > 2 * ICON_ROWS * 2) ICON_ROWS else 2
    // Opens with the chosen icon in view.
    val state = rememberLazyGridState(choices.indexOfFirst { it.key == selected }.coerceAtLeast(0))
    LazyHorizontalGrid(
        rows = GridCells.Fixed(rows),
        state = state,
        modifier = Modifier
            .fillMaxWidth()
            .height(ICON_SIZE * rows + ICON_GAP * (rows - 1))
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ICON_GAP),
        verticalArrangement = Arrangement.spacedBy(ICON_GAP),
    ) {
        items(choices, key = { it.key }) { icon ->
            val label = stringResource(icon.label)
            val isSelected = icon.key == selected
            Box(
                modifier = Modifier
                    .size(ICON_SIZE)
                    .clip(shape)
                    .background(
                        if (isSelected) Color(color) else MaterialTheme.colorScheme.surfaceContainer,
                    )
                    .border(
                        width = if (isSelected) 2.dp else 0.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                        shape = shape,
                    )
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(icon.key) }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(icon.drawable),
                    contentDescription = null,
                    tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
