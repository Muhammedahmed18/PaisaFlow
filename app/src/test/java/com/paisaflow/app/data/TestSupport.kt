package com.paisaflow.app.data

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.paisaflow.app.data.db.PaisaFlowDatabase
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
        .build()
