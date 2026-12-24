package com.paisaflow.app.data.repository

import androidx.room3.withWriteTransaction
import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.data.db.TransferEntity
import com.paisaflow.app.domain.model.MAX_TRANSACTION_PAISA
import com.paisaflow.app.domain.model.Transfer
import com.paisaflow.app.domain.model.TransferDraft
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TransferRepository(
    private val database: PaisaFlowDatabase,
    private val clock: Clock,
    /** The latest date an entry may have: today where the user is. */
    private val latestDate: () -> LocalDate,
) {
    private val dao = database.transferDao()

    fun observeAll(): Flow<List<Transfer>> = dao.observeAll().map { rows -> rows.map { it.toModel() } }

    fun observe(id: Long): Flow<Transfer?> = dao.observeById(id).map { it?.toModel() }

    /** Returns the new transfer's id. */
    suspend fun add(draft: TransferDraft): Long = database.withWriteTransaction {
        check(draft, current = null)
        val now = clock.millis()
        dao.insert(draft.toEntity(id = 0, createdAt = now, updatedAt = now))
    }

    /** Returns false if the transfer does not exist. */
    suspend fun edit(id: Long, draft: TransferDraft): Boolean = database.withWriteTransaction {
        val current = dao.findById(id) ?: return@withWriteTransaction false
        check(draft, current)
        dao.update(draft.toEntity(id, current.createdAt, clock.millis()))
        true
    }

    /** Returns false if the transfer does not exist. */
    suspend fun delete(id: Long): Boolean = dao.delete(id) > 0

    private suspend fun check(draft: TransferDraft, current: TransferEntity?) {
        require(draft.amountPaisa in 1..MAX_TRANSACTION_PAISA) { "Amount is out of range" }
        require(draft.fromAccountId != draft.toAccountId) { "Choose two different accounts" }
        require(draft.date <= latestDate() || draft.date.toEpochDay() == current?.dateEpochDay) {
            "Date is in the future"
        }
        // An archived account stays on old transfers but cannot be picked for another one.
        val kept = listOfNotNull(current?.fromAccountId, current?.toAccountId)
        for (accountId in listOf(draft.fromAccountId, draft.toAccountId)) {
            val account = database.accountDao().findById(accountId)
            requireNotNull(account) { "Account does not exist" }
            require(!account.isArchived || accountId in kept) { "Account is archived" }
        }
    }
}

private fun TransferDraft.toEntity(id: Long, createdAt: Long, updatedAt: Long) = TransferEntity(
    id = id,
    fromAccountId = fromAccountId,
    toAccountId = toAccountId,
    amountPaisa = amountPaisa,
    dateEpochDay = date.toEpochDay(),
    minuteOfDay = time?.let { it.hour * 60 + it.minute },
    note = note?.trim()?.takeIf { it.isNotEmpty() },
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun TransferEntity.toModel() = Transfer(
    id = id,
    amountPaisa = amountPaisa,
    fromAccountId = fromAccountId,
    toAccountId = toAccountId,
    date = LocalDate.ofEpochDay(dateEpochDay),
    time = minuteOfDay?.let { LocalTime.of(it / 60, it % 60) },
    note = note,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)
