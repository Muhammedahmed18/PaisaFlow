package com.paisaflow.app.data.repository

import androidx.room3.withWriteTransaction
import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.data.db.TransactionEntity
import com.paisaflow.app.domain.model.MAX_TRANSACTION_PAISA
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionDraft
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TransactionRepository(
    private val database: PaisaFlowDatabase,
    private val clock: Clock,
    /** The latest date an entry may have: today where the user is. */
    private val latestDate: () -> LocalDate,
) {
    private val dao = database.transactionDao()

    fun observeAll(): Flow<List<Transaction>> = dao.observeAll().toModels()

    fun observeRecent(limit: Int): Flow<List<Transaction>> = dao.observeRecent(limit).toModels()

    /** [start] is included and [endExclusive] is not. */
    fun observeBetween(start: LocalDate, endExclusive: LocalDate): Flow<List<Transaction>> =
        dao.observeBetween(start.toEpochDay(), endExclusive.toEpochDay()).toModels()

    fun observe(id: Long): Flow<Transaction?> = dao.observeById(id).map { it?.toModel() }

    /** Returns the new transaction's id. */
    suspend fun add(draft: TransactionDraft): Long {
        requireValidAmount(draft.amountPaisa)
        return database.withWriteTransaction {
            requireUsableCategory(draft, currentCategoryId = null)
            requireUsableAccount(draft.accountId, currentAccountId = null)
            requireNotFuture(draft.date, currentDate = null)
            val now = clock.millis()
            dao.insert(draft.toEntity(id = 0, createdAt = now, updatedAt = now))
        }
    }

    /** Returns false if the transaction does not exist. */
    suspend fun edit(id: Long, draft: TransactionDraft): Boolean {
        requireValidAmount(draft.amountPaisa)
        return database.withWriteTransaction {
            val current = dao.findById(id) ?: return@withWriteTransaction false
            requireUsableCategory(draft, current.categoryId)
            requireUsableAccount(draft.accountId, current.accountId)
            requireNotFuture(draft.date, LocalDate.ofEpochDay(current.dateEpochDay))
            dao.update(draft.toEntity(id, current.createdAt, clock.millis()))
            true
        }
    }

    /** Returns false if the transaction does not exist. */
    suspend fun delete(id: Long): Boolean = dao.delete(id) > 0

    private fun requireValidAmount(amountPaisa: Long) {
        require(amountPaisa in 1..MAX_TRANSACTION_PAISA) { "Amount is out of range" }
    }

    /**
     * No future entries. One already saved keeps its date, which can look like tomorrow after the
     * user travels west.
     */
    private fun requireNotFuture(date: LocalDate, currentDate: LocalDate?) {
        require(date <= latestDate() || date == currentDate) { "Date is in the future" }
    }

    /** An archived category stays on old entries but cannot be picked for another one. */
    private suspend fun requireUsableCategory(draft: TransactionDraft, currentCategoryId: Long?) {
        val category = database.categoryDao().findById(draft.categoryId)
        requireNotNull(category) { "Category does not exist" }
        require(category.type == draft.type) { "Category type does not match" }
        require(!category.isArchived || category.id == currentCategoryId) { "Category is archived" }
    }

    private suspend fun requireUsableAccount(accountId: Long, currentAccountId: Long?) {
        val account = database.accountDao().findById(accountId)
        requireNotNull(account) { "Account does not exist" }
        require(!account.isArchived || account.id == currentAccountId) { "Account is archived" }
    }

    private fun Flow<List<TransactionEntity>>.toModels() = map { rows -> rows.map { it.toModel() } }
}

private fun TransactionDraft.toEntity(id: Long, createdAt: Long, updatedAt: Long) = TransactionEntity(
    id = id,
    amountPaisa = amountPaisa,
    type = type,
    categoryId = categoryId,
    accountId = accountId,
    dateEpochDay = date.toEpochDay(),
    minuteOfDay = time?.let { it.hour * 60 + it.minute },
    note = note?.trim()?.takeIf { it.isNotEmpty() },
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun TransactionEntity.toModel() = Transaction(
    id = id,
    amountPaisa = amountPaisa,
    type = type,
    categoryId = categoryId,
    accountId = accountId,
    date = LocalDate.ofEpochDay(dateEpochDay),
    time = minuteOfDay?.let { LocalTime.of(it / 60, it % 60) },
    note = note,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)
