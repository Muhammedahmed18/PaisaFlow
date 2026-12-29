package com.paisaflow.app.ui.onboarding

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
import org.junit.Assert.assertNull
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

    private var country = "PK"

    private fun viewModel(saved: SavedStateHandle = SavedStateHandle()) =
        OnboardingViewModel(preferences, accounts, saved, { country }, detectMillis = 0)

    private fun until(done: () -> Boolean) = runBlocking { withTimeout(10_000) { while (!done()) delay(10) } }

    private fun OnboardingViewModel.settled(): OnboardingState {
        until { state != OnboardingState.Checking }
        return state
    }

    private fun OnboardingViewModel.nextTo(wanted: OnboardingStep) {
        until { !isBusy && (step != OnboardingStep.CURRENCY || currency != null) }
        next()
        until { step == wanted && !isBusy }
    }

    private fun openings() = runBlocking { accounts.observeAll().first().map { it.openingBalancePaisa } }

    private fun completed() = runBlocking { preferences.onboardingCompleted.first() }

    private fun savedCurrency() = runBlocking { preferences.settings.first().currency }

    @Test
    fun theCurrencyIsFoundFromThePhoneAndSaved() {
        country = "ae"
        val viewModel = viewModel()
        assertEquals(OnboardingState.Welcome, viewModel.settled())
        assertNull(viewModel.currency)

        viewModel.nextTo(OnboardingStep.CURRENCY)
        viewModel.nextTo(OnboardingStep.IMPORT)

        assertEquals(Currency.AED, savedCurrency())
        assertEquals(true, viewModel.foundFromPhone)
    }

    @Test
    fun anUnknownCountryStartsWithRupeesAndAPickedCurrencyIsKept() {
        country = ""
        val viewModel = viewModel()
        viewModel.settled()
        viewModel.nextTo(OnboardingStep.CURRENCY)
        until { viewModel.currency != null }
        assertEquals(Currency.PKR, viewModel.currency)
        assertEquals(false, viewModel.foundFromPhone)

        viewModel.changeCurrency(Currency.USD)
        viewModel.nextTo(OnboardingStep.IMPORT)

        assertEquals(Currency.USD, savedCurrency())
    }

    @Test
    fun finishingTheLastPageMarksItDone() {
        val viewModel = viewModel()
        viewModel.settled()
        viewModel.nextTo(OnboardingStep.CURRENCY)
        viewModel.nextTo(OnboardingStep.IMPORT)
        viewModel.nextTo(OnboardingStep.ACCOUNTS)
        viewModel.next()
        until { viewModel.state == OnboardingState.Done }

        assertEquals(true, completed())
        assertEquals(OnboardingState.Done, viewModel().settled())
    }

    @Test
    fun itComesBackAfterAnImportUntilItIsFinished() {
        val saved = SavedStateHandle()
        val viewModel = viewModel(saved)
        viewModel.settled()
        viewModel.nextTo(OnboardingStep.CURRENCY)
        viewModel.nextTo(OnboardingStep.IMPORT)
        viewModel.openImport("content://file.csv")
        runBlocking { accounts.add("Bank", "bank", 1, 500) }
        viewModel.imported()

        val restored = viewModel(saved)

        assertEquals(OnboardingState.Welcome, restored.settled())
        assertEquals(OnboardingStep.ACCOUNTS, restored.step)
        assertEquals(true, restored.hasImported)
        assertNull(restored.importFile)
    }

    @Test
    fun eachAccountEditorGetsItsOwnSession() {
        val viewModel = viewModel()
        viewModel.openEditor(null)
        val first = viewModel.editor
        viewModel.closeEditor()
        viewModel.openEditor(1)

        assertEquals(OnboardingEditor(null, 1), first)
        assertEquals(OnboardingEditor(1, 2), viewModel.editor)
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
}
