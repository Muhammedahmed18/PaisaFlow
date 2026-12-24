package com.paisaflow.app.ui.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.paisaflow.app.data.preferences.PreferencesRepository
import com.paisaflow.app.domain.model.AppSettings
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.ThemePreference
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SettingsViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + Job())

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        scope.cancel()
    }

    @Test
    fun aChosenThemeIsShownAndSaved() = runBlocking {
        val preferences = PreferencesRepository(
            PreferenceDataStoreFactory.create(scope = scope) {
                File(folder.root, "settings.preferences_pb")
            },
        )
        val viewModel = SettingsViewModel(preferences)

        for (theme in listOf(ThemePreference.DARK, ThemePreference.LIGHT, ThemePreference.SYSTEM)) {
            viewModel.changeTheme(theme)
            withTimeout(5_000) { viewModel.settings.first { it?.theme == theme } }
            assertEquals(theme, preferences.settings.first().theme)
        }

        viewModel.changeWallpaperColors(true)
        viewModel.changePureBlack(true)
        viewModel.changeCurrency(Currency.GBP)
        val chosen = AppSettings(wallpaperColors = true, pureBlack = true, currency = Currency.GBP)
        withTimeout(5_000) { preferences.settings.first { it == chosen } }
        Unit
    }
}
