package com.paisaflow.app.data

import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.model.FIRST_ACCOUNT_ID
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Upgrades older databases, built from the schemas Room exported for them. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private fun createDatabase(version: Int, rows: List<String>) {
        val schema = JSONObject(File("schemas/com.paisaflow.app.data.db.PaisaFlowDatabase/$version.json").readText())
            .getJSONObject("database")
        val file = context().getDatabasePath(PaisaFlowDatabase.NAME)
        file.parentFile?.mkdirs()
        val connection = AndroidSQLiteDriver().open(file.absolutePath)
        try {
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                fun sql(json: JSONObject) = json.getString("createSql").replace("${'$'}{TABLE_NAME}", table)
                connection.execSQL(sql(entity))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) connection.execSQL(sql(indices.getJSONObject(j)))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) connection.execSQL(setup.getString(i))
            rows.forEach { connection.execSQL(it) }
            connection.execSQL("PRAGMA user_version = $version")
        } finally {
            connection.close()
        }
    }

    private val category =
        "INSERT INTO categories VALUES (3, 'Chai', 'EXPENSE', 'food', 1, 0, 0, 0, 10, 10)"

    @Test
    fun keepsEveryRecordAndTheOpeningBalance() = runBlocking {
        createDatabase(1, 
            listOf(
                category,
                "INSERT INTO transactions VALUES (7, 250, 'EXPENSE', 3, 20000, 615, 'Morning', 11, 12)",
                "INSERT INTO transactions VALUES (9, 90, 'EXPENSE', 3, 20001, NULL, NULL, 13, 14)",
                "INSERT INTO profile VALUES (1, 5000, 15)",
            ),
        )

        val database = PaisaFlowDatabase.create(context(), TestClock())
        try {
            val accounts = AccountRepository(database, TestClock())
            val first = accounts.observeAll().first().single()
            assertEquals("Cash", first.name)
            assertEquals(5_000, first.openingBalancePaisa)

            val transactions = TransactionRepository(database, TestClock()) { LocalDate.MAX }
            val saved = transactions.observeAll().first()
            assertEquals(listOf(9L, 7L), saved.map { it.id })
            assertEquals(listOf(90L, 250L), saved.map { it.amountPaisa })
            assertEquals(listOf(FIRST_ACCOUNT_ID, FIRST_ACCOUNT_ID), saved.map { it.accountId })
            assertEquals("Morning", saved.last().note)
            assertEquals(LocalDate.ofEpochDay(20000), saved.last().date)
            assertEquals("Chai", CategoryRepository(database, TestClock()).find(3)?.name)

            // The rebuilt table still takes new entries.
            transactions.add(TransactionDraft(10, EXPENSE, 3, LocalDate.of(2026, 12, 24)))
            assertEquals(3, transactions.observeAll().first().size)
        } finally {
            database.close()
        }
    }

    @Test
    fun startsAtZeroWithoutAnOpeningBalance() = runBlocking {
        createDatabase(1, emptyList())

        val database = PaisaFlowDatabase.create(context(), TestClock())
        try {
            val first = AccountRepository(database, TestClock()).observeAll().first().single()
            assertEquals(0, first.openingBalancePaisa)
        } finally {
            database.close()
        }
    }

    /** Version 2 was in the first Phase 7 build. */
    @Test
    fun keepsVersion2AccountsAndCountsThemInTheTotals() = runBlocking {
        createDatabase(
            2,
            listOf("INSERT INTO accounts VALUES (1, 'Cash', 'cash', 1, 700, 0, 0, 10, 10)"),
        )

        val database = PaisaFlowDatabase.create(context(), TestClock())
        try {
            val first = AccountRepository(database, TestClock()).observeAll().first().single()
            assertEquals(700, first.openingBalancePaisa)
            assertFalse(first.excludeFromTotals)
        } finally {
            database.close()
        }
    }

    @Test
    fun keepsVersion3CategoriesAsMainOnesThatCanTakeSubcategories() = runBlocking {
        createDatabase(3, listOf(category))

        val database = PaisaFlowDatabase.create(context(), TestClock())
        try {
            val categories = CategoryRepository(database, TestClock())
            val kept = checkNotNull(categories.find(3))
            assertEquals("Chai", kept.name)
            assertNull(kept.parentId)
            val child = categories.add("Doodh Patti", EXPENSE, "coffee", 0, parentId = 3)
            assertEquals(3L, categories.find(child)?.parentId)
        } finally {
            database.close()
        }
    }

    /** Version 4 was in the first subcategories build. */
    @Test
    fun keepsVersion4RecordsWhenTheCategoryKeyIsIndexed() = runBlocking {
        createDatabase(
            4,
            listOf(
                "INSERT INTO categories VALUES (3, 'Chai', 'EXPENSE', 'food', 1, 0, 0, 0, 10, 10, NULL)",
                "INSERT INTO accounts VALUES (1, 'Cash', 'cash', 1, 700, 0, 0, 10, 10, 0)",
                "INSERT INTO transactions VALUES (7, 250, 'EXPENSE', 3, 1, 20000, 615, 'Morning', 11, 12)",
            ),
        )

        val database = PaisaFlowDatabase.create(context(), TestClock())
        try {
            val saved = TransactionRepository(database, TestClock()) { LocalDate.MAX }.observeAll().first()
            assertEquals(listOf(250L), saved.map { it.amountPaisa })
        } finally {
            database.close()
        }
    }
}
