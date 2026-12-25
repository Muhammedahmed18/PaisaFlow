package com.paisaflow.app.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Indexes the two columns that link a transaction to its category. No record changes. */
internal class Migration4To5 : Migration(4, 5) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE INDEX `index_transactions_categoryId_type` ON `transactions` (`categoryId`, `type`)",
        )
    }
}
