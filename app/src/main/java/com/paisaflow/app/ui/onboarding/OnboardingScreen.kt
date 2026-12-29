package com.paisaflow.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.ui.accounts.AccountsUiState
import com.paisaflow.app.ui.accounts.accountOverview
import com.paisaflow.app.ui.components.labelRes
import kotlinx.coroutines.delay

/**
 * The first screens of a new install: what the app is, the currency, an optional CSV import and the
 * accounts. [importPreview] and [accountEditor] draw the screens those open.
 */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    accounts: AccountsUiState,
    importPreview: @Composable (uri: String) -> Unit,
    accountEditor: @Composable (OnboardingEditor) -> Unit,
    modifier: Modifier = Modifier,
) {
    val step = viewModel.step
    val file = viewModel.importFile
    BackHandler(enabled = step != OnboardingStep.WELCOME && file == null, onBack = viewModel::back)
    if (file != null) {
        BackHandler(onBack = viewModel::closeImport)
        Surface(modifier = modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding()) { importPreview(file) }
        }
        return
    }
    // Any type: file apps label CSV files in many ways. The content is checked after picking.
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) viewModel.openImport(it.toString())
    }

    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.safeDrawingPadding().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth(),
            ) {
                TopBar(step, viewModel::back)
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        // Forward comes in from the right, back from the left.
                        val direction = if (targetState > initialState) 1 else -1
                        (slideInHorizontally { direction * it / 4 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -direction * it / 4 } + fadeOut())
                    },
                    modifier = Modifier.weight(1f),
                    label = "onboarding",
                ) { shown ->
                    when (shown) {
                        OnboardingStep.WELCOME -> Page { Welcome() }
                        OnboardingStep.CURRENCY -> Page { CurrencyPage(viewModel) }
                        OnboardingStep.IMPORT -> Page {
                            ImportPage(viewModel.hasImported) { open.launch(arrayOf("*/*")) }
                        }
                        OnboardingStep.ACCOUNTS -> AccountsPage(accounts, viewModel::openEditor)
                    }
                }
                if (viewModel.saveFailed) {
                    Text(
                        stringResource(R.string.category_error_save),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
                Button(
                    onClick = viewModel::next,
                    enabled = !viewModel.isBusy &&
                        (step != OnboardingStep.CURRENCY || viewModel.currency != null),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .heightIn(min = 56.dp),
                ) {
                    Text(
                        stringResource(
                            when (step) {
                                OnboardingStep.WELCOME -> R.string.onboarding_start
                                OnboardingStep.CURRENCY -> R.string.onboarding_next
                                OnboardingStep.IMPORT -> if (viewModel.hasImported) {
                                    R.string.onboarding_next
                                } else {
                                    R.string.onboarding_skip
                                }
                                OnboardingStep.ACCOUNTS -> R.string.onboarding_finish
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
    viewModel.editor?.let { accountEditor(it) }
}

/** A page whose content sits in the middle, and scrolls when it does not fit. */
@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            content = content,
        )
    }
}

/** A back button after the first step, and how far through the steps this is. */
@Composable
private fun TopBar(step: OnboardingStep, onBack: () -> Unit) {
    Row(
        modifier = Modifier.heightIn(min = 56.dp).padding(start = 8.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (step == OnboardingStep.WELCOME) {
            Spacer(Modifier.size(48.dp))
        } else {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
            }
        }
        val description = stringResource(
            R.string.onboarding_step,
            step.ordinal + 1,
            OnboardingStep.entries.size,
        )
        val progress by animateFloatAsState(
            (step.ordinal + 1f) / OnboardingStep.entries.size,
            animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
            label = "progress",
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .semantics { contentDescription = description },
        )
    }
}

@Composable
private fun Welcome() {
    Flow()
    Heading(R.string.onboarding_title)
    Body(R.string.onboarding_text)
}

/** Rising bars and a coin, in the theme's colours. Each springs up, one after another. */
@Composable
private fun Flow() {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().height(144.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        listOf(
            72.dp to colors.primaryContainer,
            108.dp to colors.secondary,
            144.dp to colors.primary,
            56.dp to colors.tertiary,
        ).forEachIndexed { index, (tall, color) ->
            val grown = remember { Animatable(0.4f) }
            LaunchedEffect(Unit) {
                delay(index * 100L)
                grown.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
            }
            Box(
                Modifier
                    .width(56.dp)
                    .height(tall)
                    .graphicsLayer {
                        scaleY = grown.value
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .background(color, CircleShape),
            )
        }
    }
}

@Composable
private fun Badge(selected: Boolean = false, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        // Stands out from the selected card, which is the badge's usual colour.
        color = if (selected) colors.primary else colors.primaryContainer,
        contentColor = if (selected) colors.onPrimary else colors.onPrimaryContainer,
        shape = CircleShape,
        modifier = Modifier.size(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun Heading(@StringRes text: Int, vararg args: Any) {
    Text(
        stringResource(text, *args),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().semantics { heading() },
    )
}

/** Finds the currency from the phone, and lets it be changed if that guessed wrong. */
@Composable
private fun ColumnScope.CurrencyPage(viewModel: OnboardingViewModel) {
    var changing by rememberSaveable { mutableStateOf(false) }
    val currency = viewModel.currency
    if (currency == null) {
        val finding = stringResource(R.string.onboarding_finding)
        CircularProgressIndicator(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(96.dp)
                .semantics { contentDescription = finding },
            strokeWidth = 8.dp,
        )
        Heading(R.string.onboarding_finding)
        Body(R.string.onboarding_finding_text)
        return
    }
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = CircleShape,
        modifier = Modifier.align(Alignment.CenterHorizontally).size(168.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(currency.prefix.trim(), style = MaterialTheme.typography.displayMedium)
            Text(currency.name, style = MaterialTheme.typography.labelLarge)
        }
    }
    Heading(currency.labelRes)
    Body(if (viewModel.foundFromPhone) R.string.onboarding_found else R.string.onboarding_not_found)
    if (changing) {
        CurrencyChoice(viewModel)
    } else {
        TextButton(onClick = { changing = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.onboarding_change_currency))
        }
    }
}

@Composable
private fun CurrencyChoice(viewModel: OnboardingViewModel) {
    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Currency.entries.forEach { option ->
            val selected = option == viewModel.currency
            val color by animateColorAsState(
                if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                label = "currency",
            )
            Surface(
                selected = selected,
                onClick = { viewModel.changeCurrency(option) },
                color = color,
                shape = RoundedCornerShape(if (selected) 28.dp else 16.dp),
                modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Badge(selected) {
                        Text(
                            option.prefix.trim(),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                        )
                    }
                    Text(
                        stringResource(option.labelRes),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun ImportPage(imported: Boolean, onChoose: () -> Unit) {
    Heading(R.string.onboarding_import)
    Body(if (imported) R.string.onboarding_imported else R.string.onboarding_import_text)
    OutlinedCard(onClick = onChoose, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Badge {
                Icon(painterResource(if (imported) R.drawable.ic_check else R.drawable.ic_add), null)
            }
            Text(
                stringResource(if (imported) R.string.onboarding_import_more else R.string.onboarding_choose_file),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun AccountsPage(state: AccountsUiState, onEdit: (Long?) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
    ) {
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp),
            ) {
                Heading(R.string.onboarding_question)
                Body(R.string.onboarding_help)
            }
        }
        if (state.loadFailed) {
            item { Body(R.string.accounts_load_error) }
        } else if (!state.isLoading) {
            accountOverview(state) { onEdit(it) }
            item {
                OutlinedButton(
                    onClick = { onEdit(null) },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.account_new), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun Body(@StringRes text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}
