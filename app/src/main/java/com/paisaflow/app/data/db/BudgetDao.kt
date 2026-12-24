package com.paisaflow.app.data.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    /** The latest row at or before [yearMonth] is the one in force. */
    @Query("SELECT * FROM budgets WHERE yearMonth <= :yearMonth ORDER BY yearMonth DESC LIMIT 1")
    fun observeInForce(yearMonth: Int): Flow<BudgetEntity?>

    @Upsert
    suspend fun upsert(budget: BudgetEntity)
}
