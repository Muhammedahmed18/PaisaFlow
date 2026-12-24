package com.paisaflow.app.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Lets an account be left out of the income and expense figures. Existing ones are not. */
internal class Migration2To3 : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE accounts ADD COLUMN `excludeFromTotals` INTEGER NOT NULL DEFAULT 0")
    }
}
