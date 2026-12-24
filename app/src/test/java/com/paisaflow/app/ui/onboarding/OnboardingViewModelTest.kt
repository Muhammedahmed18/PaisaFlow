package com.paisaflow.app.ui.onboarding

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import com.paisaflow.app.data.TestClock
import com.paisaflow.app.data.inMemoryDatabase
import com.paisaflow.app.data.preferences.PreferencesRepository
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.data.setFirstOpening
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class OnboardingViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val today = LocalDate.of(2026, 12, 24)
    private val database = inMemoryDatabase()
    private val accounts = AccountRepository(database, TestClock())
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val preferences by lazy {
        PreferencesRepository(
            PreferenceDataStoreFactory.create(scope = scope) {
                File(folder.root, "settings.preferences_pb")
            },
        )
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        scope.cancel()
        database.close()
    }

    private fun viewModel() = OnboardingViewModel(preferences, accounts, SavedStateHandle())

    private fun OnboardingViewModel.settled(): OnboardingState = runBlocking {
        withTimeout(5_000) { while (state == OnboardingState.Checking) delay(10) }
        state
    }

    private fun OnboardingViewModel.finishAndWait() = runBlocking {
        finish()
        withTimeout(5_000) { while (state != OnboardingState.Done) delay(10) }
    }

    private fun openings() = runBlocking { accounts.observeAll().first().map { it.openingBalancePaisa } }

    private fun completed() = runBlocking { preferences.onboardingCompleted.first() }

    @Test
    fun pagesGoForwardAndBackAndAreRemembered() {
        val saved = SavedStateHandle()
        val model = OnboardingViewModel(preferences, accounts, saved)
        model.settled()

        model.back()
        assertEquals(OnboardingStep.WELCOME, model.step)
        model.next()
        model.next()
        model.next()
        assertEquals(OnboardingStep.BALANCE, model.step)
        model.back()

        assertEquals(OnboardingStep.CURRENCY, OnboardingViewModel(preferences, accounts, saved).step)
    }

    @Test
    fun newInstallAsksAndSavesTheOpeningBalance() {
        val viewModel = viewModel()
        assertEquals(OnboardingState.Welcome("Cash"), viewModel.settled())

        viewModel.changeCurrency(Currency.USD)
        viewModel.opening.setTextAndPlaceCursorAtEnd("25000.50")
        viewModel.finishAndWait()

        assertEquals(listOf(2_500_050L), openings())
        assertEquals(Currency.USD, runBlocking { preferences.settings.first().currency })
        assertEquals(true, completed())
        assertEquals(OnboardingState.Done, viewModel().settled())
    }

    @Test
    fun anEmptyAmountStartsFromZero() {
        val viewModel = viewModel()
        viewModel.settled()

        viewModel.finishAndWait()

        assertEquals(listOf(0L), openings())
        assertEquals(true, completed())
    }

    @Test
    fun anAmountThatIsNotOneStaysOnTheScreen() {
        val viewModel = viewModel()
        viewModel.settled()

        viewModel.opening.setTextAndPlaceCursorAtEnd(".")
        viewModel.finish()

        assertNotNull(viewModel.openingError)
        assertEquals(false, completed())
    }

    @Test
    fun existingEntriesSkipItAndChangeNothing() {
        runBlocking {
            val food = CategoryRepository(database, TestClock()).add("Food", EXPENSE, "food", 1)
            TransactionRepository(database, TestClock()) { today }
                .add(TransactionDraft(500, EXPENSE, food, today))
        }

        assertEquals(OnboardingState.Done, viewModel().settled())
        assertEquals(listOf(0L), openings())
        assertEquals(true, completed())
    }

    @Test
    fun anExistingOpeningBalanceSkipsIt() {
        runBlocking { accounts.setFirstOpening(900) }

        assertEquals(OnboardingState.Done, viewModel().settled())
        assertEquals(listOf(900L), openings())
    }

    @Test
    fun aSecondAccountSkipsIt() {
        runBlocking { accounts.add("Bank", "bank", 1) }

        assertEquals(OnboardingState.Done, viewModel().settled())
        assertEquals(listOf(0L, 0L), openings())
    }

    @Test
    fun aBalanceSetWhileTheScreenWasOpenIsNotOverwritten() {
        val viewModel = viewModel()
        viewModel.settled()
        runBlocking { accounts.setFirstOpening(700) }

        viewModel.opening.setTextAndPlaceCursorAtEnd("5")
        viewModel.finishAndWait()

        assertEquals(listOf(700L), openings())
    }
}
