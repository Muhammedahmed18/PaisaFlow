package com.paisaflow.app.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.ui.components.FormSheet

@Composable
fun CategoryEditorScreen(
    viewModel: CategoryEditorViewModel,
    onClose: (CategoryChange?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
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
            SectionTitle(stringResource(R.string.category_colour))
            ColorPicker(viewModel.color, viewModel::changeColor)
            SectionTitle(stringResource(R.string.category_icon))
            IconPicker(
                CategoryIcon.entries.map { IconChoice(it.key, it.drawableRes, it.labelRes) },
                viewModel.icon,
                viewModel.color,
                viewModel::changeIcon,
            )
            if (viewModel.categoryId != null) {
                TextButton(onClick = { confirmRemove = true }, enabled = !viewModel.isBusy) {
                    Text(
                        stringResource(
                            if (viewModel.isInUse) R.string.category_archive else R.string.category_delete,
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        Button(
            onClick = viewModel::save,
            enabled = !viewModel.isBusy && !viewModel.isFinished,
            modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium)
        }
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
                    ),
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

@Composable
internal fun ColorPicker(selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CategoryColor.entries.forEach { color ->
            val label = stringResource(color.labelRes)
            val isSelected = color.argb == selected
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
}

internal data class IconChoice(val key: String, val drawable: Int, val label: Int)

@Composable
internal fun IconPicker(choices: List<IconChoice>, selected: String, color: Int, onSelect: (String) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        choices.forEach { icon ->
            val label = stringResource(icon.label)
            val isSelected = icon.key == selected
            Box(
                modifier = Modifier
                    .size(48.dp)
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
