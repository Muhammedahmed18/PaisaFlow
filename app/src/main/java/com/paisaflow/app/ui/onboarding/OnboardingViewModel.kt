package com.paisaflow.app.ui.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.preferences.PreferencesRepository
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.currencyForCountry
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface OnboardingState {
    /** Still finding out whether the welcome screen is needed. */
    data object Checking : OnboardingState

    data object Welcome : OnboardingState

    data object Done : OnboardingState
}

/** The welcome screen's pages, in order. */
enum class OnboardingStep { WELCOME, CURRENCY, IMPORT, ACCOUNTS }

/** An account editor open over the accounts page. A null [accountId] adds an account. */
data class OnboardingEditor(val accountId: Long?, val session: Int)

private const val STEP_KEY = "onboarding_step"
private const val CURRENCY_KEY = "onboarding_currency"
private const val COUNTRY_FOUND_KEY = "onboarding_country_found"
private const val FILE_KEY = "onboarding_file"
private const val IMPORTED_KEY = "onboarding_imported"
private const val EDITING_KEY = "onboarding_editing"
private const val SESSION_KEY = "onboarding_session"
private const val NEW_ACCOUNT = -1L

/** Long enough to read what is happening; finding the country itself takes no time. */
private const val DETECT_MILLIS = 1_200L

/**
 * Decides whether to show the first-launch screens, and moves through them. They are offered only
 * while nothing about money has been recorded, or until they are finished once they have begun.
 */
class OnboardingViewModel(
    private val preferences: PreferencesRepository,
    private val accounts: AccountRepository,
    private val savedState: SavedStateHandle,
    private val country: () -> String,
    /** Tests pass zero, as their dispatcher does not move time on. */
    private val detectMillis: Long = DETECT_MILLIS,
) : ViewModel() {

    var state by mutableStateOf<OnboardingState>(OnboardingState.Checking)
        private set

    var step by mutableStateOf(
        OnboardingStep.entries.find { it.name == savedState.get<String>(STEP_KEY) }
            ?: OnboardingStep.WELCOME,
    )
        private set

    /** Null until it has been found from the phone or picked. */
    var currency by mutableStateOf(
        Currency.entries.find { it.name == savedState.get<String>(CURRENCY_KEY) },
    )
        private set

    /** False if the phone's country says nothing, so that the screen does not claim it did. */
    var foundFromPhone by mutableStateOf(savedState[COUNTRY_FOUND_KEY] ?: false)
        private set

    /** The CSV file being previewed. */
    var importFile by mutableStateOf<String?>(savedState[FILE_KEY])
        private set
    var hasImported by mutableStateOf(savedState[IMPORTED_KEY] ?: false)
        private set

    var editor by mutableStateOf(
        savedState.get<Long>(EDITING_KEY)?.let {
            OnboardingEditor(it.takeIf { id -> id != NEW_ACCOUNT }, savedState[SESSION_KEY] ?: 0)
        },
    )
        private set

    var saveFailed by mutableStateOf(false)
        private set
    var isBusy by mutableStateOf(false)
        private set

    private var detecting = false

    init {
        viewModelScope.launch {
            state = try {
                when {
                    preferences.onboardingCompleted.first() -> OnboardingState.Done
                    preferences.onboardingStarted.first() || isUntouched() -> OnboardingState.Welcome
                    else -> {
                        markCompleted()
                        OnboardingState.Done
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The app's own screens report data that cannot be read. Nothing is marked done.
                OnboardingState.Done
            }
        }
        if (step == OnboardingStep.CURRENCY) detectCurrency()
    }

    fun next() {
        when (step) {
            OnboardingStep.WELCOME -> {
                goTo(OnboardingStep.CURRENCY)
                detectCurrency()
            }
            // Saved now, because importing and the accounts page both need it.
            OnboardingStep.CURRENCY -> currency?.let { chosen ->
                save {
                    preferences.setOnboardingStarted()
                    preferences.setCurrency(chosen)
                    step = OnboardingStep.IMPORT
                    savedState[STEP_KEY] = step.name
                }
            }
            OnboardingStep.IMPORT -> goTo(OnboardingStep.ACCOUNTS)
            OnboardingStep.ACCOUNTS -> save {
                preferences.setOnboardingCompleted(true)
                state = OnboardingState.Done
            }
        }
    }

    fun back() {
        OnboardingStep.entries.getOrNull(step.ordinal - 1)?.let(::goTo)
    }

    private fun goTo(target: OnboardingStep) {
        if (isBusy) return
        saveFailed = false
        step = target
        savedState[STEP_KEY] = target.name
    }

    private fun detectCurrency() {
        if (currency != null || detecting) return
        detecting = true
        viewModelScope.launch {
            delay(detectMillis)
            val found = currencyForCountry(country())
            foundFromPhone = found != null
            savedState[COUNTRY_FOUND_KEY] = foundFromPhone
            // Unless one was picked while this was waiting.
            if (currency == null) changeCurrency(found ?: Currency.PKR)
        }
    }

    fun changeCurrency(value: Currency) {
        currency = value
        savedState[CURRENCY_KEY] = value.name
    }

    fun openImport(uri: String) {
        importFile = uri
        savedState[FILE_KEY] = uri
    }

    fun closeImport() {
        importFile = null
        savedState[FILE_KEY] = null
    }

    fun imported() {
        closeImport()
        hasImported = true
        savedState[IMPORTED_KEY] = true
        goTo(OnboardingStep.ACCOUNTS)
    }

    fun openEditor(accountId: Long?) {
        if (editor != null) return
        val session = (savedState[SESSION_KEY] ?: 0) + 1
        savedState[SESSION_KEY] = session
        savedState[EDITING_KEY] = accountId ?: NEW_ACCOUNT
        editor = OnboardingEditor(accountId, session)
    }

    fun closeEditor() {
        editor = null
        savedState.remove<Long>(EDITING_KEY)
    }

    private fun save(block: suspend () -> Unit) {
        if (state != OnboardingState.Welcome || isBusy) return
        isBusy = true
        saveFailed = false
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                saveFailed = true
            } finally {
                isBusy = false
            }
        }
    }

    /** The only account, with no opening balance and no entries. */
    private suspend fun isUntouched(): Boolean =
        accounts.observeAll().first().singleOrNull()
            ?.let { it.openingBalancePaisa == 0L && !accounts.isInUse(it.id) } == true

    /** A failure here only means the check runs again next time, so it does not stop the user. */
    private suspend fun markCompleted() {
        try {
            preferences.setOnboardingCompleted(true)
        } catch (e: IOException) {
            // Nothing to do: see above.
        }
    }
}
