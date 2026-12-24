package com.paisaflow.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    /** Includes archived accounts, so that history can always be labelled. */
    @Query("SELECT * FROM accounts ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder, id")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun findById(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE name = :name")
    suspend fun findByName(name: String): AccountEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM accounts")
    suspend fun nextSortOrder(): Int

    @Query("SELECT COUNT(*) FROM accounts WHERE isArchived = 0")
    suspend fun countActive(): Int

    /** How many transactions and transfers touch the account. */
    @Query(
        "SELECT (SELECT COUNT(*) FROM transactions WHERE accountId = :id) + " +
            "(SELECT COUNT(*) FROM transfers WHERE fromAccountId = :id OR toAccountId = :id)",
    )
    suspend fun countEntries(id: Long): Int

    /** What the entries have added to (or taken from) the opening balance. */
    @Query(
        "SELECT " +
            "(SELECT COALESCE(SUM(CASE type WHEN 'INCOME' THEN amountPaisa ELSE -amountPaisa END), 0) " +
            "FROM transactions WHERE accountId = :id) + " +
            "(SELECT COALESCE(SUM(amountPaisa), 0) FROM transfers WHERE toAccountId = :id) - " +
            "(SELECT COALESCE(SUM(amountPaisa), 0) FROM transfers WHERE fromAccountId = :id)",
    )
    suspend fun netEntries(id: Long): Long

    @Insert
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun delete(id: Long)
}
