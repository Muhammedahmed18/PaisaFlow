package com.paisaflow.app

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.data.preferences.PreferencesRepository
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.BudgetRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.CsvRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.domain.period.today
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

/** The app's single set of data objects, created on first use. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val clock = Clock.systemUTC()
    private val database by lazy { PaisaFlowDatabase.create(appContext, clock) }

    val categories by lazy { CategoryRepository(database, clock) }
    val transactions by lazy { TransactionRepository(database, clock, ::today) }
    val budgets by lazy { BudgetRepository(database.budgetDao(), clock) }
    val accounts by lazy { AccountRepository(database, clock) }
    val transfers by lazy { TransferRepository(database, clock, ::today) }
    val csv by lazy { CsvRepository(database, clock, ::today) }

    /** Today where the user is, read again each time so a change of day or zone is picked up. */
    fun today(): LocalDate = today(clock, ZoneId.systemDefault())

    val preferences by lazy {
        PreferencesRepository(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                produceFile = { appContext.preferencesDataStoreFile("settings") },
            ),
        )
    }
}
