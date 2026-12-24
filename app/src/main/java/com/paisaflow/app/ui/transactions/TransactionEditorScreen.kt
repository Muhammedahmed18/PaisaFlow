package com.paisaflow.app.ui.transactions

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.money.AmountError
import com.paisaflow.app.ui.components.AmountInputTransformation
import com.paisaflow.app.ui.components.AmountOutputTransformation
import java.time.LocalTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorScreen(
    viewModel: TransactionEditorViewModel,
    onClose: (saved: Boolean) -> Unit,
    onAddCategory: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    // Set once the form may go: it was saved, or the user chose to discard it.
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun mustAsk() = !closing && !viewModel.isFinished && viewModel.hasUnsavedInput

    // Swiping down and tapping outside go through here, so typed input is never lost unasked.
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { target ->
            val refused = target == SheetValue.Hidden && mustAsk()
            if (refused) confirmDiscard = true
            !refused
        },
    )

    /** Slides the sheet away, then leaves. */
    fun leave() {
        closing = true
        scope.launch { sheetState.hide() }.invokeOnCompletion { onClose(viewModel.isSaved) }
    }

    fun requestClose() {
        if (mustAsk()) confirmDiscard = true else leave()
    }

    LaunchedEffect(viewModel.isFinished) { if (viewModel.isFinished) leave() }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val isExpense = viewModel.type == TransactionType.EXPENSE
    val title = stringResource(
        if (viewModel.transactionId == null) R.string.transaction_add else R.string.transaction_edit,
    )

    ModalBottomSheet(
        onDismissRequest = {
            // The back button gets here even when the sheet refused to hide.
            if (mustAsk()) {
                confirmDiscard = true
                scope.launch { sheetState.show() }
            } else {
                onClose(viewModel.isSaved)
            }
        },
        sheetState = sheetState,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier.heightIn(min = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = ::requestClose) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
            }
            if (!viewModel.isReady) {
                if (viewModel.failed) Problem(stringResource(R.string.transaction_load_error))
                return@Column
            }
            Column(
                // As tall as the form needs, and scrolling when the keyboard leaves less room.
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TypeToggle(viewModel.type, viewModel::changeType)
                AmountEntry(
                    viewModel.amount,
                    viewModel.amountError,
                    focusAtStart = viewModel.transactionId == null,
                )
                Text(
                    stringResource(R.string.transaction_category),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.semantics { heading() },
                )
                CategoryChips(viewModel, onAddCategory)
                if (viewModel.categoryMissing) {
                    Problem(stringResource(R.string.transaction_error_category))
                }
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PickerCard(
                        label = stringResource(R.string.transaction_date),
                        value = formatDate(viewModel.date),
                        onClick = { pickDate = true },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    PickerCard(
                        label = stringResource(R.string.transaction_time),
                        value = viewModel.time?.let { formatTime(it, is24Hour) }
                            ?: stringResource(R.string.transaction_time_none),
                        onClick = { pickTime = true },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                OutlinedTextField(
                    value = viewModel.note,
                    onValueChange = viewModel::changeNote,
                    label = { Text(stringResource(R.string.transaction_note)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
            }
            if (viewModel.failed) Problem(stringResource(R.string.category_error_save))
            Button(
                onClick = viewModel::save,
                enabled = !viewModel.isBusy && !viewModel.isFinished,
                modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(
                    stringResource(
                        if (isExpense) R.string.transaction_save_expense else R.string.transaction_save_income,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDiscard = false
                        leave()
                    },
                ) { Text(stringResource(R.string.discard), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(stringResource(R.string.keep_editing))
                }
            },
        )
    }
    if (pickDate) {
        PickDateDialog(
            initial = viewModel.date,
            latest = viewModel.latestDate,
            onPick = viewModel::changeDate,
            onDismiss = { pickDate = false },
        )
    }
    if (pickTime) {
        PickTimeDialog(
            initial = viewModel.time ?: LocalTime.NOON,
            is24Hour = is24Hour,
            onPick = viewModel::changeTime,
            onDismiss = { pickTime = false },
        )
    }
}

/** Expense or income. A tick as well as the colour marks the selected side. */
@Composable
private fun TypeToggle(selected: TransactionType, onSelect: (TransactionType) -> Unit) {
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

@Composable
private fun AmountEntry(state: TextFieldState, error: AmountError?, focusAtStart: Boolean) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (focusAtStart && state.text.isEmpty()) focus.requestFocus() }
    val label = stringResource(R.string.transaction_amount)
    // Smaller as the number grows, so that the whole amount stays in view.
    val size = when {
        state.text.length <= 7 -> 52.sp
        state.text.length <= 10 -> 40.sp
        else -> 32.sp
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val style = MaterialTheme.typography.displayMedium.copy(
            fontSize = size,
            lineHeight = size * 1.2f,
            fontWeight = FontWeight.Bold,
            color = if (error == null) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.error
            },
        )
        BasicTextField(
            state = state,
            inputTransformation = AmountInputTransformation,
            outputTransformation = AmountOutputTransformation,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = style,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            // "Rs" sits outside the text, so that the cursor can never be in front of it.
            decorator = { field ->
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Rs ", style = style)
                    Box(modifier = Modifier.width(IntrinsicSize.Min).widthIn(min = 4.dp)) { field() }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus)
                .semantics { contentDescription = label },
        )
        if (error != null) {
            Problem(
                stringResource(
                    when (error) {
                        AmountError.ZERO -> R.string.amount_error_zero
                        AmountError.TOO_LARGE -> R.string.amount_error_large
                        else -> R.string.amount_error_empty
                    },
                ),
            )
        }
    }
}

@Composable
private fun CategoryChips(
    viewModel: TransactionEditorViewModel,
    onAddCategory: (TransactionType) -> Unit,
) {
    val choices = viewModel.choices
    if (choices.isEmpty()) {
        TextButton(onClick = { onAddCategory(viewModel.type) }) {
            Text(stringResource(R.string.category_new))
        }
        return
    }
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        choices.forEach { category ->
            val selected = category.id == viewModel.categoryId
            FilterChip(
                selected = selected,
                onClick = { viewModel.changeCategory(category.id) },
                label = {
                    Text(
                        if (category.isArchived) {
                            stringResource(R.string.category_archived_named, category.name)
                        } else {
                            category.name
                        },
                    )
                },
                leadingIcon = if (selected) {
                    {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun PickerCard(label: String, value: String, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier,
    ) {
        Box(modifier = Modifier.clickable(role = Role.Button, onClick = onClick).padding(12.dp)) {
            Column {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(value, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
internal fun Problem(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}
