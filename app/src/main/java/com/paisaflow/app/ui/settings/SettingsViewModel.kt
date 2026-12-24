package com.paisaflow.app.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.preferences.PreferencesRepository
import com.paisaflow.app.domain.model.AppSettings
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.ThemePreference
import java.io.IOException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val preferences: PreferencesRepository) : ViewModel() {

    /** Null until the saved choices have been read. */
    val settings: StateFlow<AppSettings?> =
        preferences.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var saveFailed by mutableStateOf(false)
        private set

    fun changeTheme(theme: ThemePreference) = save { preferences.setTheme(theme) }

    fun changeWallpaperColors(enabled: Boolean) = save { preferences.setWallpaperColors(enabled) }

    fun changePureBlack(enabled: Boolean) = save { preferences.setPureBlack(enabled) }

    fun changeCurrency(currency: Currency) = save { preferences.setCurrency(currency) }

    private fun save(write: suspend () -> Unit) {
        saveFailed = false
        viewModelScope.launch {
            try {
                write()
            } catch (e: IOException) {
                saveFailed = true
            }
        }
    }
}
