package com.paisaflow.app.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.paisaflow.app.domain.model.AppSettings
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.ThemePreference
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Settings only. Financial records live in the database. */
class PreferencesRepository(private val dataStore: DataStore<Preferences>) {
    private val preferences: Flow<Preferences> = dataStore.data.catch { error ->
        // An unreadable settings file falls back to the defaults rather than stopping the app.
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val settings: Flow<AppSettings> = preferences
        .map { values ->
            val defaults = AppSettings()
            AppSettings(
                theme = ThemePreference.entries.find { it.name == values[THEME] } ?: defaults.theme,
                wallpaperColors = values[WALLPAPER_COLORS] ?: defaults.wallpaperColors,
                pureBlack = values[PURE_BLACK] ?: defaults.pureBlack,
                currency = Currency.entries.find { it.name == values[CURRENCY] } ?: defaults.currency,
            )
        }
        .distinctUntilChanged()

    val onboardingCompleted: Flow<Boolean> = preferences
        .map { it[ONBOARDING_COMPLETED] ?: false }
        .distinctUntilChanged()

    /** True from the first thing the welcome screen saves until it is finished. */
    val onboardingStarted: Flow<Boolean> = preferences
        .map { it[ONBOARDING_STARTED] ?: false }
        .distinctUntilChanged()

    suspend fun setOnboardingStarted() {
        dataStore.edit { it[ONBOARDING_STARTED] = true }
    }

    suspend fun setTheme(theme: ThemePreference) {
        dataStore.edit { it[THEME] = theme.name }
    }

    suspend fun setWallpaperColors(enabled: Boolean) {
        dataStore.edit { it[WALLPAPER_COLORS] = enabled }
    }

    suspend fun setPureBlack(enabled: Boolean) {
        dataStore.edit { it[PURE_BLACK] = enabled }
    }

    suspend fun setCurrency(currency: Currency) {
        dataStore.edit { it[CURRENCY] = currency.name }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[ONBOARDING_COMPLETED] = completed }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val WALLPAPER_COLORS = booleanPreferencesKey("wallpaper_colors")
        val PURE_BLACK = booleanPreferencesKey("pure_black")
        val CURRENCY = stringPreferencesKey("currency")
        val ONBOARDING_STARTED = booleanPreferencesKey("onboarding_started")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
