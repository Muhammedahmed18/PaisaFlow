package com.paisaflow.app.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Adds subcategories. Every existing category stays a main category. */
internal class Migration3To4 : Migration(3, 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
        // A column that starts empty can carry a foreign key, so no table is rebuilt.
        connection.execSQL(
            "ALTER TABLE categories ADD COLUMN `parentId` INTEGER REFERENCES `categories`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE RESTRICT",
        )
        connection.execSQL("CREATE INDEX `index_categories_parentId` ON `categories` (`parentId`)")
    }
}
