package com.paisaflow.app.ui.transactions

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.AccountIcon
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.CategoryIcon
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.money.AmountError
import com.paisaflow.app.ui.accounts.accountName
import com.paisaflow.app.ui.accounts.drawableRes
import com.paisaflow.app.ui.categories.drawableRes
import com.paisaflow.app.ui.components.AmountInputTransformation
import com.paisaflow.app.ui.components.AmountOutputTransformation
import com.paisaflow.app.ui.components.ChipRow
import com.paisaflow.app.ui.components.FormSheet
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.PrimaryButton
import com.paisaflow.app.ui.components.ToggleRow
import com.paisaflow.app.ui.components.rowColors
import java.time.LocalTime

@Composable
fun TransactionEditorScreen(
    viewModel: TransactionEditorViewModel,
    /** Gets the confirmation to show, or null when nothing was saved, and whether it was deleted. */
    onClose: (message: Int?, deleted: Boolean) -> Unit,
    onAddCategory: (TransactionType) -> Unit,
    onAddAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    var seeAll by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val isExpense = viewModel.type == TransactionType.EXPENSE
    val isNew = viewModel.transactionId == null
    val isTransfer = viewModel.isTransfer
    val title = stringResource(
        when {
            isTransfer -> if (isNew) R.string.transfer_add else R.string.transfer_edit
            isNew -> R.string.transaction_add
            else -> R.string.transaction_edit
        },
    )

    FormSheet(
        title = title,
        hasUnsavedInput = { viewModel.hasUnsavedInput },
        isFinished = viewModel.isFinished,
        onClose = {
            val saved = if (isTransfer) R.string.transfer_saved else R.string.transaction_saved
            val deleted = if (isTransfer) R.string.transfer_deleted else R.string.transaction_deleted
            val message = when {
                viewModel.isDeleted -> deleted
                viewModel.isSaved -> saved
                else -> null
            }
            onClose(message, viewModel.isDeleted)
        },
        modifier = modifier,
    ) {
        if (!viewModel.isReady) {
            if (viewModel.failed) Problem(stringResource(R.string.transaction_load_error))
            return@FormSheet
        }
        // As tall as the form needs, and scrolling when the keyboard leaves less room.
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // A saved entry stays what it is: a transfer has no category, and the other way round.
            if (isNew || !isTransfer) TypeToggle(viewModel, offerTransfer = isNew)
            AmountEntry(
                viewModel.amount,
                viewModel.amountError,
                focusAtStart = viewModel.transactionId == null,
            )
            if (!isTransfer) {
                FieldHeading(R.string.account)
                AccountChips(viewModel.accountChoices, viewModel.accountId, viewModel::changeAccount)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) { FieldHeading(R.string.transaction_category) }
                    if (viewModel.choices.isNotEmpty()) {
                        TextButton(onClick = { seeAll = true }) { Text(stringResource(R.string.see_all)) }
                    }
                }
                CategoryChips(viewModel, onAddCategory)
                if (viewModel.subChoices.isNotEmpty()) {
                    FieldHeading(R.string.subcategory_optional)
                    SubcategoryChips(viewModel)
                }
                if (viewModel.categoryMissing) {
                    Problem(stringResource(R.string.transaction_error_category))
                }
            } else {
                FieldHeading(R.string.transfer_from)
                AccountChips(viewModel.accountChoices, viewModel.accountId, viewModel::changeAccount)
                if (viewModel.accountChoices.size < 2) {
                    Text(stringResource(R.string.transfer_needs_two))
                    TextButton(onClick = onAddAccount) { Text(stringResource(R.string.account_new)) }
                } else {
                    FieldHeading(R.string.transfer_to)
                    AccountChips(viewModel.accountChoices, viewModel.toAccountId, viewModel::changeToAccount)
                }
            }
            if (viewModel.accountsMissing) Problem(stringResource(R.string.transaction_error_account))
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
        Row(
            modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val enabled = !viewModel.isBusy && !viewModel.isFinished
            if (!isNew) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    enabled = enabled,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_delete),
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp).size(20.dp),
                    )
                    Text(stringResource(R.string.category_delete_confirm))
                }
            }
            PrimaryButton(
                text = stringResource(
                    when {
                        isTransfer -> R.string.transaction_save_transfer
                        isExpense -> R.string.transaction_save_expense
                        else -> R.string.transaction_save_income
                    },
                ),
                onClick = viewModel::save,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (seeAll) {
        CategoryGridSheet(
            categories = viewModel.mainChoices,
            selectedId = viewModel.mainCategoryId,
            onSelect = {
                viewModel.changeCategory(it)
                seeAll = false
            },
            onAdd = {
                seeAll = false
                onAddCategory(viewModel.type)
            },
            onDismiss = { seeAll = false },
        )
    }
    val entry = viewModel.savedEntry
    if (confirmDelete && entry != null) {
        DeleteTransactionDialog(
            entry = entry,
            categories = viewModel.categoriesById,
            accounts = viewModel.accountsById,
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false },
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

/** Expense, income or transfer. A tick as well as the colour marks the selected one. */
@Composable
private fun TypeToggle(viewModel: TransactionEditorViewModel, offerTransfer: Boolean) {
    // Null stands for a transfer.
    val options = listOf(TransactionType.EXPENSE, TransactionType.INCOME) +
        if (offerTransfer) listOf(null) else emptyList()
    ToggleRow { button ->
        options.forEachIndexed { index, type ->
            val selected = if (type == null) {
                viewModel.isTransfer
            } else {
                !viewModel.isTransfer && viewModel.type == type
            }
            ToggleButton(
                checked = selected,
                onCheckedChange = {
                    if (type == null) viewModel.chooseTransfer() else viewModel.changeType(type)
                },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = button.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
            ) {
                if (selected) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier.padding(end = 4.dp).size(18.dp),
                    )
                }
                Text(
                    stringResource(
                        when (type) {
                            TransactionType.EXPENSE -> R.string.type_expense
                            TransactionType.INCOME -> R.string.type_income
                            null -> R.string.type_transfer
                        },
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AmountEntry(state: TextFieldState, error: AmountError?, focusAtStart: Boolean) {
    val currency = LocalCurrency.current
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
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.extraLargeIncreased)
            .padding(vertical = 16.dp),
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
                    Text(currency.prefix, style = style)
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
    val choices = viewModel.mainChoices
    if (choices.isEmpty()) {
        TextButton(onClick = { onAddCategory(viewModel.type) }) {
            Text(stringResource(R.string.category_new))
        }
        return
    }
    ChipRow(choices, viewModel.mainCategoryId, { it.id }, Modifier.selectableGroup()) { category, selected ->
        CategoryChip(category, selected) { viewModel.changeCategory(category.id) }
    }
}

@Composable
private fun SubcategoryChips(viewModel: TransactionEditorViewModel) {
    ChipRow(viewModel.subChoices, viewModel.categoryId, { it.id }) { category, selected ->
        CategoryChip(category, selected) { viewModel.toggleSubcategory(category) }
    }
}

@Composable
private fun CategoryChip(category: Category, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                if (category.isArchived) {
                    stringResource(R.string.category_archived_named, category.name)
                } else {
                    category.name
                },
            )
        },
        leadingIcon = {
            Icon(
                painterResource(
                    if (selected) R.drawable.ic_check else CategoryIcon.fromKey(category.icon).drawableRes,
                ),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        },
    )
}

/** Every category at once, half the screen at most until it is pulled up. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryGridSheet(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(80.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.selectableGroup(),
        ) {
            items(categories, key = { it.id }) { category ->
                val selected = category.id == selectedId
                // A tap on the name picks it too. The button alone speaks to screen readers.
                GridChoice(
                    name = category.name,
                    modifier = Modifier.pointerInput(category.id, onSelect) {
                        detectTapGestures { onSelect(category.id) }
                    },
                    labelModifier = Modifier.clearAndSetSemantics {},
                    selected = selected,
                ) {
                    FilledIconToggleButton(
                        checked = selected,
                        onCheckedChange = { onSelect(category.id) },
                        shapes = IconButtonDefaults.toggleableShapes(),
                        colors = IconButtonDefaults.filledIconToggleButtonColors(
                            containerColor = Color(category.color),
                            contentColor = Color.White,
                            checkedContainerColor = Color(category.color),
                            checkedContentColor = Color.White,
                        ),
                        modifier = Modifier.size(64.dp),
                    ) {
                        Icon(
                            painterResource(CategoryIcon.fromKey(category.icon).drawableRes),
                            contentDescription = category.name,
                        )
                    }
                }
            }
            item {
                GridChoice(
                    name = stringResource(R.string.category_new),
                    modifier = Modifier.clickable(role = Role.Button, onClick = onAdd),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridChoice(
    name: String,
    modifier: Modifier,
    labelModifier: Modifier = Modifier,
    selected: Boolean = false,
    tile: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tile()
        Text(
            name,
            modifier = labelModifier,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else null,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FieldHeading(@StringRes text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun AccountChips(accounts: List<Account>, selectedId: Long?, onSelect: (Long) -> Unit) {
    ChipRow(accounts, selectedId, { it.id }, Modifier.selectableGroup()) { account, selected ->
        FilterChip(
            selected = selected,
            onClick = { onSelect(account.id) },
            label = { Text(accountName(account)) },
            leadingIcon = {
                Icon(
                    painterResource(
                        if (selected) R.drawable.ic_check else AccountIcon.fromKey(account.icon).drawableRes,
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
        )
    }
}

@Composable
private fun PickerCard(label: String, value: String, onClick: () -> Unit, modifier: Modifier) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(0, 1),
        colors = rowColors(),
        modifier = modifier,
        overlineContent = { Text(label) },
    ) {
        Text(value)
    }
}

@Composable
internal fun Problem(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}
