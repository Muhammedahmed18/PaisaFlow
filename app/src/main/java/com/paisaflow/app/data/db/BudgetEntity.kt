package com.paisaflow.app.data.db

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** One row for each month in which the limit changed. */
@Entity(tableName = "budgets")
data class BudgetEntity(
    /** Year and month as yyyymm, for example 202612. */
    @PrimaryKey val yearMonth: Int,
    /** Null means there is no budget from this month on. */
    val limitPaisa: Long?,
    val updatedAt: Long,
)
