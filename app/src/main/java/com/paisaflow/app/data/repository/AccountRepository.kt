package com.paisaflow.app.data.repository

import androidx.room3.withWriteTransaction
import com.paisaflow.app.data.db.AccountEntity
import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.MAX_TRANSACTION_PAISA
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** An account already has this name (it may be archived). */
class DuplicateAccountNameException(val name: String, val archivedId: Long? = null) :
    IllegalArgumentException("An account with this name already exists")

/** The only active account cannot be removed. */
class LastAccountException : IllegalStateException("At least one account must stay active")

/** An account with entries can be archived only once it is empty. */
class AccountNotEmptyException(val balancePaisa: Long) :
    IllegalStateException("The account still holds money")

enum class AccountRemoval { DELETED, ARCHIVED }

class AccountRepository(
    private val database: PaisaFlowDatabase,
    private val clock: Clock,
) {
    private val dao = database.accountDao()

    fun observeAll(): Flow<List<Account>> = dao.observeAll().map { rows -> rows.map { it.toModel() } }

    suspend fun find(id: Long): Account? = dao.findById(id)?.toModel()

    /** What the account holds now: its opening balance and everything its entries did. Null if not found. */
    suspend fun balanceOf(id: Long): Long? = database.withWriteTransaction {
        dao.findById(id)?.let { Math.addExact(it.openingBalancePaisa, dao.netEntries(id)) }
    }

    /** Whether it has entries, so [remove] would archive it instead of deleting. */
    suspend fun isInUse(id: Long): Boolean = dao.countEntries(id) > 0

    /** Returns the new account's id. */
    suspend fun add(
        name: String,
        icon: String,
        color: Int,
        openingBalancePaisa: Long = 0,
        excludeFromTotals: Boolean = false,
    ): Long {
        val cleanName = cleanName(name)
        requireValidBalance(openingBalancePaisa)
        return database.withWriteTransaction {
            dao.findByName(cleanName)?.let { throw duplicate(it) }
            val now = clock.millis()
            dao.insert(
                AccountEntity(
                    name = cleanName,
                    icon = icon,
                    color = color,
                    openingBalancePaisa = openingBalancePaisa,
                    sortOrder = dao.nextSortOrder(),
                    isArchived = false,
                    createdAt = now,
                    updatedAt = now,
                    excludeFromTotals = excludeFromTotals,
                ),
            )
        }
    }

    /**
     * A [balancePaisa] is what the account holds now. The opening balance is worked out from it, so
     * that no entry is added or changed; it can end up below zero. Null leaves the opening balance.
     * Returns false if the account does not exist.
     */
    suspend fun edit(
        id: Long,
        name: String,
        icon: String,
        color: Int,
        balancePaisa: Long?,
        excludeFromTotals: Boolean,
    ): Boolean {
        val cleanName = cleanName(name)
        balancePaisa?.let(::requireValidBalance)
        return database.withWriteTransaction {
            val current = dao.findById(id) ?: return@withWriteTransaction false
            val sameName = dao.findByName(cleanName)
            if (sameName != null && sameName.id != id) throw duplicate(sameName)
            val opening = if (balancePaisa == null) {
                current.openingBalancePaisa
            } else {
                Math.subtractExact(balancePaisa, dao.netEntries(id)).also {
                    require(it in -MAX_TRANSACTION_PAISA..MAX_TRANSACTION_PAISA) { "Opening balance is out of range" }
                }
            }
            dao.update(
                current.copy(
                    name = cleanName,
                    icon = icon,
                    color = color,
                    openingBalancePaisa = opening,
                    updatedAt = clock.millis(),
                    excludeFromTotals = excludeFromTotals,
                ),
            )
            true
        }
    }

    /**
     * Deletes an account with no entries and archives an empty one that has them. Null if not found.
     * Throws [LastAccountException] or [AccountNotEmptyException] when neither is allowed.
     */
    suspend fun remove(id: Long): AccountRemoval? = database.withWriteTransaction {
        val current = dao.findById(id) ?: return@withWriteTransaction null
        if (!current.isArchived && dao.countActive() <= 1) throw LastAccountException()
        if (dao.countEntries(id) == 0) {
            dao.delete(id)
            AccountRemoval.DELETED
        } else {
            val balance = Math.addExact(current.openingBalancePaisa, dao.netEntries(id))
            if (balance != 0L) throw AccountNotEmptyException(balance)
            dao.update(current.copy(isArchived = true, updatedAt = clock.millis()))
            AccountRemoval.ARCHIVED
        }
    }

    /** Returns false if the account does not exist. */
    suspend fun restore(id: Long): Boolean = database.withWriteTransaction {
        val current = dao.findById(id) ?: return@withWriteTransaction false
        dao.update(current.copy(isArchived = false, updatedAt = clock.millis()))
        true
    }

    /** A balance the user types is never below zero. */
    private fun requireValidBalance(paisa: Long) {
        require(paisa in 0..MAX_TRANSACTION_PAISA) { "Balance is out of range" }
    }

    private fun duplicate(existing: AccountEntity) =
        DuplicateAccountNameException(existing.name, existing.id.takeIf { existing.isArchived })

    private fun cleanName(name: String): String =
        name.trim().also { require(it.isNotEmpty()) { "Account name is empty" } }
}

private fun AccountEntity.toModel() = Account(
    id = id,
    name = name,
    icon = icon,
    color = color,
    openingBalancePaisa = openingBalancePaisa,
    sortOrder = sortOrder,
    isArchived = isArchived,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
    excludeFromTotals = excludeFromTotals,
)
