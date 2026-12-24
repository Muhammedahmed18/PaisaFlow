package com.paisaflow.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

private const val NEWEST_FIRST = "ORDER BY dateEpochDay DESC, minuteOfDay DESC, createdAt DESC, id DESC"

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions $NEWEST_FIRST")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions $NEWEST_FIRST")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions $NEWEST_FIRST LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TransactionEntity>>

    @Query(
        "SELECT * FROM transactions " +
            "WHERE dateEpochDay >= :startEpochDay AND dateEpochDay < :endEpochDay $NEWEST_FIRST",
    )
    fun observeBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun observeById(id: Long): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun findById(id: Long): TransactionEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    suspend fun countForCategory(categoryId: Long): Int

    @Insert
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun delete(id: Long): Int
}
