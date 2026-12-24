package com.paisaflow.app.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import java.time.Clock

/**
 * Adds accounts and transfers. Every existing transaction goes into the first account, which also
 * takes over the opening balance that the profile table held, so the total does not change.
 */
internal class Migration1To2(private val clock: Clock) : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE `accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL COLLATE NOCASE, `icon` TEXT NOT NULL, `color` INTEGER NOT NULL, " +
                "`openingBalancePaisa` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, " +
                "`isArchived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
        )
        connection.execSQL("CREATE UNIQUE INDEX `index_accounts_name` ON `accounts` (`name`)")
        val opening = connection.prepare("SELECT openingBalancePaisa FROM profile WHERE id = 1").use {
            if (it.step()) it.getLong(0) else 0L
        }
        connection.insertFirstAccount(opening, clock.millis())

        // SQLite cannot add a foreign key to a table, so the table is rebuilt and copied across.
        connection.execSQL(
            "CREATE TABLE `transactions_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`amountPaisa` INTEGER NOT NULL, `type` TEXT NOT NULL, `categoryId` INTEGER NOT NULL, " +
                "`accountId` INTEGER NOT NULL, `dateEpochDay` INTEGER NOT NULL, `minuteOfDay` INTEGER, " +
                "`note` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`categoryId`, `type`) REFERENCES `categories`(`id`, `type`) " +
                "ON UPDATE RESTRICT ON DELETE RESTRICT , " +
                "FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE RESTRICT )",
        )
        connection.execSQL(
            "INSERT INTO transactions_new (id, amountPaisa, type, categoryId, accountId, dateEpochDay, " +
                "minuteOfDay, note, createdAt, updatedAt) " +
                "SELECT id, amountPaisa, type, categoryId, 1, dateEpochDay, minuteOfDay, note, " +
                "createdAt, updatedAt FROM transactions",
        )
        connection.execSQL("DROP TABLE transactions")
        connection.execSQL("ALTER TABLE transactions_new RENAME TO transactions")
        listOf(
            "dateEpochDay" to "`dateEpochDay`",
            "categoryId_dateEpochDay" to "`categoryId`, `dateEpochDay`",
            "type_dateEpochDay" to "`type`, `dateEpochDay`",
            "accountId_dateEpochDay" to "`accountId`, `dateEpochDay`",
        ).forEach { (name, columns) ->
            connection.execSQL("CREATE INDEX `index_transactions_$name` ON `transactions` ($columns)")
        }

        connection.execSQL(
            "CREATE TABLE `transfers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`fromAccountId` INTEGER NOT NULL, `toAccountId` INTEGER NOT NULL, " +
                "`amountPaisa` INTEGER NOT NULL, `dateEpochDay` INTEGER NOT NULL, `minuteOfDay` INTEGER, " +
                "`note` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`fromAccountId`) REFERENCES `accounts`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE RESTRICT , " +
                "FOREIGN KEY(`toAccountId`) REFERENCES `accounts`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE RESTRICT )",
        )
        listOf("dateEpochDay", "fromAccountId", "toAccountId").forEach {
            connection.execSQL("CREATE INDEX `index_transfers_$it` ON `transfers` (`$it`)")
        }
        connection.execSQL("DROP TABLE profile")
    }
}
