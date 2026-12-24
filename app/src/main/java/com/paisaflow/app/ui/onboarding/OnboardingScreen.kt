package com.paisaflow.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.money.AmountError
import com.paisaflow.app.domain.money.AmountParseResult
import com.paisaflow.app.domain.money.formatMoney
import com.paisaflow.app.domain.money.parsePkr
import com.paisaflow.app.ui.components.AmountInputTransformation
import com.paisaflow.app.ui.components.AmountOutputTransformation
import com.paisaflow.app.ui.components.KeyboardBackHandler
import com.paisaflow.app.ui.components.labelRes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The green behind the launcher icon, so that the white wallet reads in every theme. */
private val BrandGreen = Color(0xFF00695A)

/** The first screens of a new install: what the app is, the currency, and what is in the account. */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    accountName: String,
    modifier: Modifier = Modifier,
) {
    val step = viewModel.step
    BackHandler(enabled = step != OnboardingStep.WELCOME, onBack = viewModel::back)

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
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        when (shown) {
                            OnboardingStep.WELCOME -> Welcome()
                            OnboardingStep.CURRENCY -> CurrencyChoice(viewModel)
                            OnboardingStep.BALANCE -> Balance(viewModel, accountName)
                        }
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
                    onClick = {
                        if (step == OnboardingStep.BALANCE) viewModel.finish() else viewModel.next()
                    },
                    enabled = !viewModel.isBusy,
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
                                OnboardingStep.BALANCE -> R.string.onboarding_finish
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

/** A back button after the first step, and one bar for each step. */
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
        Row(
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OnboardingStep.entries.forEach { each ->
                val color by animateColorAsState(
                    if (each <= step) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    label = "progress",
                )
                Box(Modifier.weight(1f).height(6.dp).background(color, CircleShape))
            }
        }
    }
}

@Composable
private fun ColumnScope.Welcome() {
    Hero(Modifier.align(Alignment.CenterHorizontally))
    Heading(R.string.onboarding_title)
    Text(
        stringResource(R.string.onboarding_text),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Feature(0, R.drawable.ic_add, R.string.onboarding_record_title, R.string.onboarding_record_text)
    Feature(1, R.drawable.ic_insights, R.string.onboarding_see_title, R.string.onboarding_see_text)
    Feature(2, R.drawable.ic_wallet, R.string.onboarding_private_title, R.string.onboarding_private_text)
}

/** The wallet from the app icon. It springs in, and again when tapped. */
@Composable
private fun Hero(modifier: Modifier = Modifier) {
    val scale = remember { Animatable(0.6f) }
    val scope = rememberCoroutineScope()
    val bounce = spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
    LaunchedEffect(Unit) { scale.animateTo(1f, bounce) }
    Box(
        modifier = modifier
            .size(160.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .background(BrandGreen, RoundedCornerShape(48.dp))
            // Only for fun, so it is not offered to a screen reader.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                scope.launch {
                    scale.snapTo(0.85f)
                    scale.animateTo(1f, bounce)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(R.drawable.splash_icon_static),
            contentDescription = null,
            modifier = Modifier.size(200.dp),
        )
    }
}

/** One thing the app does. They arrive one after another. */
@Composable
private fun Feature(index: Int, @DrawableRes icon: Int, @StringRes title: Int, @StringRes text: Int) {
    var visible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(150L + index * 120L)
        visible = true
    }
    // The space is kept from the start, so nothing below jumps.
    Box {
        FeatureCard(icon, title, text, Modifier.graphicsLayer { alpha = 0f })
        AnimatedVisibility(visible, enter = fadeIn() + slideInVertically { it / 2 }) {
            FeatureCard(icon, title, text)
        }
    }
}

@Composable
private fun FeatureCard(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    @StringRes text: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Badge { Icon(painterResource(icon), contentDescription = null) }
            Column {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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

@Composable
private fun CurrencyChoice(viewModel: OnboardingViewModel) {
    Heading(R.string.onboarding_currency)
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
private fun Balance(viewModel: OnboardingViewModel, accountName: String) {
    KeyboardBackHandler()
    Heading(R.string.onboarding_question, accountName)
    // Follows what is typed.
    val typed = viewModel.opening.text.toString()
    val paisa = (parsePkr(typed, allowZero = true) as? AmountParseResult.Valid)?.paisa ?: 0L
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(accountName, style = MaterialTheme.typography.titleMedium)
            Text(
                formatMoney(paisa, viewModel.currency),
                style = MaterialTheme.typography.headlineLarge,
            )
        }
    }
    OutlinedTextField(
        state = viewModel.opening,
        label = { Text(stringResource(R.string.account_opening)) },
        prefix = { Text(viewModel.currency.prefix) },
        placeholder = { Text("0") },
        textStyle = MaterialTheme.typography.headlineSmall,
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
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}
