package com.paisaflow.app.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.preferences.PreferencesRepository
import com.paisaflow.app.domain.model.ThemePreference
import java.io.IOException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val preferences: PreferencesRepository) : ViewModel() {

    /** Null until the saved choice has been read. */
    val theme: StateFlow<ThemePreference?> =
        preferences.theme.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var saveFailed by mutableStateOf(false)
        private set

    fun changeTheme(theme: ThemePreference) {
        saveFailed = false
        viewModelScope.launch {
            try {
                preferences.setTheme(theme)
            } catch (e: IOException) {
                saveFailed = true
            }
        }
    }
}
