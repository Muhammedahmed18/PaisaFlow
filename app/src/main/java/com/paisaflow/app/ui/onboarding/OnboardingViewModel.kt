package com.paisaflow.app.ui.onboarding

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.preferences.PreferencesRepository
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.money.AmountError
import com.paisaflow.app.domain.money.AmountParseResult
import com.paisaflow.app.domain.money.parsePkr
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface OnboardingState {
    /** Still finding out whether the welcome screen is needed. */
    data object Checking : OnboardingState

    /** The welcome screen is on display, asking about the account [accountName]. */
    data class Welcome(val accountName: String) : OnboardingState

    data object Done : OnboardingState
}

/** The welcome screen's pages, in order. */
enum class OnboardingStep { WELCOME, CURRENCY, BALANCE }

private const val STEP_KEY = "onboarding_step"
private const val OPENING_KEY = "onboarding_opening"
private const val CURRENCY_KEY = "onboarding_currency"

/**
 * Decides whether to show the first-launch screen, and saves what is entered there. It is shown
 * only while nothing about money has been recorded, so that it can never change existing balances.
 */
class OnboardingViewModel(
    private val preferences: PreferencesRepository,
    private val accounts: AccountRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    var state by mutableStateOf<OnboardingState>(OnboardingState.Checking)
        private set

    var step by mutableStateOf(
        OnboardingStep.entries.find { it.name == savedState.get<String>(STEP_KEY) }
            ?: OnboardingStep.WELCOME,
    )
        private set

    /** Plain digits; the field adds the commas. Empty means zero. */
    val opening = TextFieldState(savedState[OPENING_KEY] ?: "")

    var currency by mutableStateOf(
        Currency.entries.find { it.name == savedState.get<String>(CURRENCY_KEY) } ?: Currency.PKR,
    )
        private set

    var openingError by mutableStateOf<AmountError?>(null)
        private set
    var saveFailed by mutableStateOf(false)
        private set
    var isBusy by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            snapshotFlow { opening.text.toString() }.drop(1).collect {
                savedState[OPENING_KEY] = it
                openingError = null
            }
        }
        viewModelScope.launch {
            state = try {
                if (preferences.onboardingCompleted.first()) {
                    OnboardingState.Done
                } else {
                    val untouched = untouchedAccount()
                    if (untouched == null) {
                        markCompleted()
                        OnboardingState.Done
                    } else {
                        OnboardingState.Welcome(untouched.name)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The app's own screens report data that cannot be read. Nothing is marked done.
                OnboardingState.Done
            }
        }
    }

    fun next() = goTo(step.ordinal + 1)

    fun back() = goTo(step.ordinal - 1)

    private fun goTo(index: Int) {
        if (isBusy) return
        step = OnboardingStep.entries.getOrNull(index) ?: return
        savedState[STEP_KEY] = step.name
    }

    fun changeCurrency(value: Currency) {
        currency = value
        savedState[CURRENCY_KEY] = value.name
    }

    fun finish() {
        if (state !is OnboardingState.Welcome || isBusy) return
        val typed = opening.text.toString()
        val parsed = parsePkr(typed.ifEmpty { "0" }, allowZero = true)
        openingError = (parsed as? AmountParseResult.Invalid)?.error
        if (parsed !is AmountParseResult.Valid) return
        isBusy = true
        saveFailed = false
        viewModelScope.launch {
            try {
                preferences.setCurrency(currency)
                // Checked again, so that nothing recorded in the meantime is changed.
                val account = untouchedAccount()
                if (account != null && parsed.paisa != 0L) {
                    accounts.edit(
                        account.id,
                        account.name,
                        account.icon,
                        account.color,
                        parsed.paisa,
                        account.excludeFromTotals,
                    )
                }
                markCompleted()
                state = OnboardingState.Done
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                saveFailed = true
            } finally {
                isBusy = false
            }
        }
    }

    /** The only account, if it has no opening balance and no entries; otherwise null. */
    private suspend fun untouchedAccount(): Account? =
        accounts.observeAll().first().singleOrNull()
            ?.takeIf { it.openingBalancePaisa == 0L && !accounts.isInUse(it.id) }

    /** A failure here only means the check runs again next time, so it does not stop the user. */
    private suspend fun markCompleted() {
        try {
            preferences.setOnboardingCompleted(true)
        } catch (e: IOException) {
            // Nothing to do: see above.
        }
    }
}
