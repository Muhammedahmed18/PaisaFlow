package com.paisaflow.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.money.AmountError
import com.paisaflow.app.ui.components.AmountInputTransformation
import com.paisaflow.app.ui.components.AmountOutputTransformation
import com.paisaflow.app.ui.components.labelRes

/** The first screen of a new install: what the app is, and what is already in the first account. */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    accountName: String,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .wrapContentWidth()
                .widthIn(max = 560.dp)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.onboarding_text),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.onboarding_currency),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.selectableGroup(),
            ) {
                Currency.entries.forEach { option ->
                    FilterChip(
                        selected = option == viewModel.currency,
                        onClick = { viewModel.changeCurrency(option) },
                        label = { Text(stringResource(option.labelRes)) },
                        leadingIcon = if (option == viewModel.currency) {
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
                        modifier = Modifier.semantics { role = Role.RadioButton },
                    )
                }
            }
            Text(
                stringResource(R.string.onboarding_question, accountName),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            OutlinedTextField(
                state = viewModel.opening,
                label = { Text(stringResource(R.string.account_opening)) },
                prefix = { Text(viewModel.currency.prefix) },
                placeholder = { Text("0") },
                supportingText = {
                    Text(
                        stringResource(
                            when (viewModel.openingError) {
                                null -> R.string.onboarding_help
                                AmountError.TOO_LARGE -> R.string.amount_error_large
                                else -> R.string.amount_error_invalid
                            },
                        ),
                    )
                },
                isError = viewModel.openingError != null,
                inputTransformation = AmountInputTransformation,
                outputTransformation = AmountOutputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                onKeyboardAction = { viewModel.finish() },
                modifier = Modifier.fillMaxWidth(),
            )
            if (viewModel.saveFailed) {
                Text(
                    stringResource(R.string.category_error_save),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = viewModel::finish,
                enabled = !viewModel.isBusy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(
                    stringResource(R.string.onboarding_start),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}
