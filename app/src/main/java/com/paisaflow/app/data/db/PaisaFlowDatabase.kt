package com.paisaflow.app.data.db

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver
import java.time.Clock
import kotlinx.coroutines.Dispatchers

/**
 * Migration rule: every schema change raises [Database.version], adds a tested migration here and
 * commits the new file under app/schemas. Destructive migration is never enabled, so a missing
 * migration fails loudly instead of erasing the user's records.
 */
@Database(
    entities = [
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        ProfileEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class PaisaFlowDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun profileDao(): ProfileDao

    companion object {
        const val NAME = "paisaflow.db"

        fun create(context: Context, clock: Clock = Clock.systemUTC()): PaisaFlowDatabase =
            Room.databaseBuilder<PaisaFlowDatabase>(
                context.applicationContext,
                context.getDatabasePath(NAME).absolutePath,
            )
                .setDriver(AndroidSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .addCallback(SeedDefaultCategories(clock))
                .build()
    }
}
