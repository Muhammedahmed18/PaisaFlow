package com.paisaflow.app.ui.transactions

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.AccountIcon
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.money.AmountError
import com.paisaflow.app.ui.accounts.accountName
import com.paisaflow.app.ui.accounts.drawableRes
import com.paisaflow.app.ui.components.AmountInputTransformation
import com.paisaflow.app.ui.components.AmountOutputTransformation
import com.paisaflow.app.ui.components.FormSheet
import com.paisaflow.app.ui.components.LocalCurrency
import java.time.LocalTime

@Composable
fun TransactionEditorScreen(
    viewModel: TransactionEditorViewModel,
    /** Gets the confirmation to show, or null when nothing was saved. */
    onClose: (message: Int?) -> Unit,
    onAddCategory: (TransactionType) -> Unit,
    onAddAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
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
            val message = if (isTransfer) R.string.transfer_saved else R.string.transaction_saved
            onClose(message.takeIf { viewModel.isSaved })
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
                FieldHeading(R.string.transaction_category)
                CategoryChips(viewModel, onAddCategory)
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
        Button(
            onClick = viewModel::save,
            enabled = !viewModel.isBusy && !viewModel.isFinished,
            modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(
                stringResource(
                    when {
                        isTransfer -> R.string.transaction_save_transfer
                        isExpense -> R.string.transaction_save_expense
                        else -> R.string.transaction_save_income
                    },
                ),
                style = MaterialTheme.typography.titleMedium,
            )
        }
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
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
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
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { role = Role.RadioButton },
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
private fun FieldHeading(@StringRes text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun AccountChips(accounts: List<Account>, selectedId: Long?, onSelect: (Long) -> Unit) {
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        accounts.forEach { account ->
            val selected = account.id == selectedId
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
