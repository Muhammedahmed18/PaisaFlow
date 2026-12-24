package com.paisaflow.app

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

/** Marks the welcome screen as done before the activity starts, so tests land on the app. */
class SkipOnboarding : ExternalResource() {
    override fun before() {
        val application = ApplicationProvider.getApplicationContext<PaisaFlowApplication>()
        runBlocking { application.container.preferences.setOnboardingCompleted(true) }
    }
}
