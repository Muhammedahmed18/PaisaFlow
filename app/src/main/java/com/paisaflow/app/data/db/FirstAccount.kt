package com.paisaflow.app.data.db

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.paisaflow.app.domain.model.AccountIcon
import com.paisaflow.app.domain.model.CategoryColor
import com.paisaflow.app.domain.model.FIRST_ACCOUNT_ID
import java.time.Clock

private const val FIRST_ACCOUNT_NAME = "Cash"

/** The one account every database starts with. The user can rename it. */
internal fun SQLiteConnection.insertFirstAccount(openingBalancePaisa: Long, now: Long) {
    execSQL(
        "INSERT INTO accounts " +
            "(id, name, icon, color, openingBalancePaisa, sortOrder, isArchived, createdAt, updatedAt) " +
            "VALUES ($FIRST_ACCOUNT_ID, '$FIRST_ACCOUNT_NAME', '${AccountIcon.CASH.key}', " +
            "${CategoryColor.GREEN.argb}, $openingBalancePaisa, 0, 0, $now, $now)",
    )
}

/** Adds that account when the database file is first created. */
internal class SeedFirstAccount(private val clock: Clock) : RoomDatabase.Callback() {
    override suspend fun onCreate(connection: SQLiteConnection) {
        connection.insertFirstAccount(openingBalancePaisa = 0, now = clock.millis())
    }
}
