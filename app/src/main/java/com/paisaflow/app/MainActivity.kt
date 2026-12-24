package com.paisaflow.app

import android.app.UiModeManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.paisaflow.app.domain.model.ThemePreference
import com.paisaflow.app.ui.PaisaFlowApp
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.onboarding.OnboardingScreen
import com.paisaflow.app.ui.onboarding.OnboardingState
import com.paisaflow.app.ui.onboarding.OnboardingViewModel
import com.paisaflow.app.ui.theme.PaisaFlowTheme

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
            // Status and navigation bar icons follow the app's theme, not only the phone's.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme },
                )
                onDispose {}
            }
            LaunchedEffect(theme) { rememberForLaunch(theme) }

            PaisaFlowTheme(
                darkTheme = darkTheme,
                wallpaperColors = settings.wallpaperColors,
                pureBlack = settings.pureBlack,
            ) {
                CompositionLocalProvider(LocalCurrency provides settings.currency) {
                    val onboarding = viewModel {
                        OnboardingViewModel(
                            container.preferences,
                            container.accounts,
                            createSavedStateHandle(),
                        )
                    }
                    SideEffect { ready = onboarding.state != OnboardingState.Checking }
                    when (val state = onboarding.state) {
                        OnboardingState.Checking -> Unit
                        is OnboardingState.Welcome -> OnboardingScreen(onboarding, state.accountName)
                        OnboardingState.Done -> PaisaFlowApp()
                    }
                }
            }
        }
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
