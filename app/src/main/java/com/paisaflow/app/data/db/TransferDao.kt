package com.paisaflow.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {
    @Query("SELECT * FROM transfers ORDER BY dateEpochDay DESC, minuteOfDay DESC, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<TransferEntity>>

    @Query("SELECT * FROM transfers")
    suspend fun getAll(): List<TransferEntity>

    @Query("SELECT * FROM transfers WHERE id = :id")
    fun observeById(id: Long): Flow<TransferEntity?>

    @Query("SELECT * FROM transfers WHERE id = :id")
    suspend fun findById(id: Long): TransferEntity?

    @Insert
    suspend fun insert(transfer: TransferEntity): Long

    @Update
    suspend fun update(transfer: TransferEntity)

    @Query("DELETE FROM transfers WHERE id = :id")
    suspend fun delete(id: Long): Int
}
