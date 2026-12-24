package com.paisaflow.app.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.paisaflow.app.data.preferences.PreferencesRepository
import com.paisaflow.app.domain.model.AppSettings
import com.paisaflow.app.domain.model.ThemePreference
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PreferencesRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Runs [block] against the settings file, then releases it as a process exit would. */
    private fun withPreferences(file: File, block: suspend (PreferencesRepository) -> Unit) =
        runBlocking {
            val job = Job()
            val store = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job),
                produceFile = { file },
            )
            block(PreferencesRepository(store))
            job.cancelAndJoin()
        }

    @Test
    fun defaultsThenSavedValuesSurviveReopening() {
        val file = File(folder.root, "settings.preferences_pb")

        withPreferences(file) {
            assertEquals(ThemePreference.SYSTEM, it.settings.first().theme)
            assertEquals(AppSettings(), it.settings.first())
            assertEquals(false, it.onboardingCompleted.first())
            it.setTheme(ThemePreference.DARK)
            it.setOnboardingCompleted(true)
        }
        withPreferences(file) {
            assertEquals(ThemePreference.DARK, it.settings.first().theme)
            assertEquals(true, it.onboardingCompleted.first())
        }
    }
}
