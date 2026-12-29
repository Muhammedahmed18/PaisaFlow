package com.paisaflow.app

import android.app.UiModeManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.paisaflow.app.data.device.phoneCountry
import com.paisaflow.app.data.files.CsvFiles
import com.paisaflow.app.domain.model.ThemePreference
import com.paisaflow.app.ui.PaisaFlowApp
import com.paisaflow.app.ui.accounts.AccountEditorScreen
import com.paisaflow.app.ui.accounts.AccountEditorViewModel
import com.paisaflow.app.ui.accounts.AccountsViewModel
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.data.ImportScreen
import com.paisaflow.app.ui.data.ImportViewModel
import com.paisaflow.app.ui.onboarding.OnboardingScreen
import com.paisaflow.app.ui.onboarding.OnboardingState
import com.paisaflow.app.ui.onboarding.OnboardingViewModel
import com.paisaflow.app.ui.theme.PaisaFlowTheme
import com.paisaflow.app.ui.theme.ThemeTransition
import kotlinx.coroutines.flow.first

// The scrims enableEdgeToEdge uses by default behind a three-button navigation bar.
private val LIGHT_SCRIM = Color.argb(0xe6, 0xff, 0xff, 0xff)
private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        // The splash screen stays until the app knows which screen to open.
        var ready = false
        splashScreen.setKeepOnScreenCondition { !ready }
        enableEdgeToEdge()
        val container = (application as PaisaFlowApplication).container
        setContent {
            val saved by container.preferences.settings.collectAsStateWithLifecycle(initialValue = null)
            // Nothing is drawn until the choices are read, so the wrong theme never flashes up.
            val settings = saved ?: return@setContent
            val theme = settings.theme

            val darkTheme = when (theme) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }
            LaunchedEffect(theme) { rememberForLaunch(theme) }

            ThemeTransition(darkTheme) { dark ->
                // Status and navigation bar icons follow the app's theme, not only the phone's.
                DisposableEffect(dark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                        navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                    )
                    onDispose {}
                }
                PaisaFlowTheme(
                    darkTheme = dark,
                    wallpaperColors = settings.wallpaperColors,
                    pureBlack = settings.pureBlack,
                ) {
                    val background = MaterialTheme.colorScheme.background
                    // The activity isn't restarted for a light or dark change, so the window is repainted here.
                    SideEffect { window.setBackgroundDrawable(background.toArgb().toDrawable()) }
                    Box(Modifier.fillMaxSize().background(background)) {
                        CompositionLocalProvider(LocalCurrency provides settings.currency) {
                            val onboarding = viewModel {
                                OnboardingViewModel(
                                    container.preferences,
                                    container.accounts,
                                    createSavedStateHandle(),
                                    country = { phoneCountry(applicationContext) },
                                )
                            }
                            SideEffect { ready = onboarding.state != OnboardingState.Checking }
                            when (onboarding.state) {
                                OnboardingState.Checking -> Unit
                                OnboardingState.Welcome -> Welcome(onboarding, container)
                                OnboardingState.Done -> PaisaFlowApp()
                            }
                        }
                    }
                }
            }
        }
    }

    /** The welcome screens, with the import preview and account editor that they open. */
    @Composable
    private fun Welcome(onboarding: OnboardingViewModel, container: AppContainer) {
        val accounts = viewModel {
            AccountsViewModel(container.accounts, container.transactions, container.transfers)
        }
        val state by accounts.state.collectAsStateWithLifecycle()
        OnboardingScreen(
            viewModel = onboarding,
            accounts = state,
            importPreview = { uri ->
                ImportScreen(
                    // Keyed, so that another file is read afresh.
                    viewModel = viewModel(key = "onboarding_import $uri") {
                        val files = CsvFiles(applicationContext.contentResolver)
                        ImportViewModel(
                            container.csv,
                            currency = { container.preferences.settings.first().currency },
                            read = { files.read(uri.toUri()) },
                        )
                    },
                    onBack = onboarding::closeImport,
                    onImported = onboarding::imported,
                )
            },
            accountEditor = { editor ->
                key(editor.session) {
                    AccountEditorScreen(
                        viewModel = viewModel(key = "onboarding_account ${editor.session}") {
                            AccountEditorViewModel(container.accounts, createSavedStateHandle(), editor.accountId)
                        },
                        onClose = { onboarding.closeEditor() },
                    )
                }
            },
        )
    }

    /** From Android 12 the system can be told the choice, so that the launch screen matches it too. */
    private fun rememberForLaunch(theme: ThemePreference) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (theme) {
                ThemePreference.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemePreference.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemePreference.DARK -> UiModeManager.MODE_NIGHT_YES
            },
        )
    }
}
