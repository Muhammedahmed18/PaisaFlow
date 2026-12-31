package com.paisaflow.app.ui.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.AccountIcon
import com.paisaflow.app.domain.money.AmountError
import com.paisaflow.app.domain.money.formatBalance
import com.paisaflow.app.domain.money.formatMoney
import com.paisaflow.app.ui.categories.ColorPicker
import com.paisaflow.app.ui.categories.IconChoice
import com.paisaflow.app.ui.categories.IconPicker
import com.paisaflow.app.ui.components.AmountInputTransformation
import com.paisaflow.app.ui.components.AmountOutputTransformation
import com.paisaflow.app.ui.components.AppDialog
import com.paisaflow.app.ui.components.FormSheet
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.PrimaryButton
import com.paisaflow.app.ui.components.SwitchListItem

@Composable
fun AccountEditorScreen(
    viewModel: AccountEditorViewModel,
    onClose: (AccountChange?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currency = LocalCurrency.current
    var confirmRemove by rememberSaveable { mutableStateOf(false) }

    FormSheet(
        title = stringResource(
            if (viewModel.accountId == null) R.string.account_new else R.string.account_edit_title,
        ),
        hasUnsavedInput = { viewModel.hasUnsavedInput },
        isFinished = viewModel.isFinished,
        onClose = { onClose(viewModel.change) },
        modifier = modifier,
    ) {
        if (!viewModel.isReady) {
            if (viewModel.error != null) {
                Text(stringResource(R.string.category_error_save), color = MaterialTheme.colorScheme.error)
            }
            return@FormSheet
        }
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = viewModel.name,
                onValueChange = viewModel::changeName,
                label = { Text(stringResource(R.string.category_name)) },
                singleLine = true,
                isError = viewModel.error.isAboutName,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            if (viewModel.error.isAboutName) ErrorText(viewModel)
            OutlinedTextField(
                state = viewModel.balance,
                label = { Text(stringResource(R.string.account_balance)) },
                prefix = { Text(currency.prefix) },
                placeholder = { Text("0") },
                supportingText = {
                    Text(
                        when (viewModel.balanceError) {
                            null -> if (viewModel.savedBalancePaisa < 0) {
                                stringResource(
                                    R.string.account_balance_below_zero,
                                    formatBalance(viewModel.savedBalancePaisa, currency),
                                )
                            } else {
                                stringResource(R.string.account_balance_help)
                            }
                            AmountError.TOO_LARGE -> stringResource(R.string.amount_error_large)
                            else -> stringResource(R.string.amount_error_invalid)
                        },
                    )
                },
                isError = viewModel.balanceError != null,
                inputTransformation = AmountInputTransformation,
                outputTransformation = AmountOutputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            // The whole row is the switch, so that the label can be tapped too.
            SwitchListItem(
                title = stringResource(R.string.account_exclude),
                help = stringResource(R.string.account_exclude_help),
                checked = viewModel.excludeFromTotals,
                onChange = viewModel::changeExclude,
                shapes = ListItemDefaults.segmentedShapes(0, 1),
            )
            SectionTitle(stringResource(R.string.category_colour))
            ColorPicker(viewModel.color, viewModel::changeColor)
            SectionTitle(stringResource(R.string.category_icon))
            IconPicker(
                AccountIcon.entries.map { IconChoice(it.key, it.drawableRes, it.labelRes) },
                viewModel.icon,
                viewModel.color,
                viewModel::changeIcon,
            )
        }
        // Errors from removing or saving, shown where they stay in view.
        if (viewModel.error != null && !viewModel.error.isAboutName) ErrorText(viewModel)
        Row(
            modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (viewModel.accountId != null) {
                OutlinedButton(
                    onClick = { confirmRemove = true },
                    shapes = ButtonDefaults.shapes(),
                    enabled = !viewModel.isBusy,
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
                            if (viewModel.isInUse) R.string.category_archive_confirm else R.string.category_delete_confirm,
                        ),
                    )
                }
            }
            PrimaryButton(
                text = stringResource(R.string.save),
                onClick = { viewModel.save() },
                enabled = !viewModel.isBusy && !viewModel.isFinished,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (viewModel.confirmBalance) {
        AppDialog(
            icon = R.drawable.ic_edit,
            title = stringResource(R.string.account_balance_change_title),
            confirm = stringResource(R.string.account_balance_change_confirm),
            onConfirm = { viewModel.save(balanceConfirmed = true) },
            onDismiss = viewModel::dismissConfirm,
        ) { Text(stringResource(R.string.account_balance_change_text)) }
    }

    if (confirmRemove) {
        val inUse = viewModel.isInUse
        val deleteText = if (viewModel.openingBalancePaisa == 0L || viewModel.excludeFromTotals) {
            stringResource(R.string.account_delete_text)
        } else {
            stringResource(R.string.account_delete_text_opening, formatMoney(viewModel.openingBalancePaisa, currency))
        }
        AppDialog(
            icon = R.drawable.ic_delete,
            title = stringResource(
                if (inUse) R.string.category_archive_title else R.string.category_delete_title,
                viewModel.savedName,
            ),
            confirm = stringResource(
                if (inUse) R.string.category_archive_confirm else R.string.category_delete_confirm,
            ),
            destructive = !inUse,
            onConfirm = {
                confirmRemove = false
                viewModel.remove()
            },
            onDismiss = { confirmRemove = false },
        ) { Text(if (inUse) stringResource(R.string.account_archive_text) else deleteText) }
    }
}

private val AccountError?.isAboutName: Boolean
    get() = this == AccountError.BlankName || this == AccountError.DuplicateName ||
        this is AccountError.ArchivedName

@Composable
private fun ErrorText(viewModel: AccountEditorViewModel) {
    val currency = LocalCurrency.current
    val error = viewModel.error ?: return
    Text(
        when (error) {
            AccountError.BlankName -> stringResource(R.string.category_error_blank)
            AccountError.DuplicateName -> stringResource(R.string.account_error_duplicate)
            is AccountError.ArchivedName -> stringResource(R.string.account_error_archived)
            AccountError.LastAccount -> stringResource(R.string.account_error_last)
            is AccountError.NotEmpty -> stringResource(
                if (error.balancePaisa < 0) {
                    R.string.account_error_overdrawn
                } else {
                    R.string.account_error_not_empty
                },
                formatBalance(error.balancePaisa, currency),
            )
            AccountError.Failed -> stringResource(R.string.category_error_save)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
    )
    if (error is AccountError.ArchivedName) {
        TextButton(onClick = { viewModel.restoreArchived(error.id) }) {
            Text(stringResource(R.string.category_restore_instead))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() },
    )
}
