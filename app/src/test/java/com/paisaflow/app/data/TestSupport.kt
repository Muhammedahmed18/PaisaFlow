package com.paisaflow.app.data

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.data.db.SeedFirstAccount
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.domain.model.FIRST_ACCOUNT_ID
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** A clock the test moves by hand. */
class TestClock(var time: Long = 1_000) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = Instant.ofEpochMilli(time)
}

fun context(): Context = ApplicationProvider.getApplicationContext()

fun inMemoryDatabase(): PaisaFlowDatabase =
    Room.inMemoryDatabaseBuilder<PaisaFlowDatabase>(context())
        .setDriver(AndroidSQLiteDriver())
        .addCallback(SeedFirstAccount(TestClock()))
        .build()

/** Sets the opening balance of the account every database starts with. */
suspend fun AccountRepository.setFirstOpening(paisa: Long) {
    val first = checkNotNull(find(FIRST_ACCOUNT_ID))
    // edit takes the current balance, so add what the entries have done since the opening one.
    val entries = checkNotNull(balanceOf(first.id)) - first.openingBalancePaisa
    edit(first.id, first.name, first.icon, first.color, paisa + entries, first.excludeFromTotals)
}
