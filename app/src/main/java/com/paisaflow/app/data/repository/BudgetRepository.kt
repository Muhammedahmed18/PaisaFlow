package com.paisaflow.app.data.repository

import com.paisaflow.app.data.db.BudgetDao
import com.paisaflow.app.data.db.BudgetEntity
import java.time.Clock
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class BudgetRepository(
    private val dao: BudgetDao,
    private val clock: Clock,
) {
    /** The limit in force for [month], carried forward from the last change. Null if none. */
    fun observeLimitPaisa(month: YearMonth): Flow<Long?> =
        dao.observeInForce(month.toKey()).map { it?.limitPaisa }.distinctUntilChanged()

    /** Applies from [month] until a later change. Null removes the budget. */
    suspend fun setLimitPaisa(month: YearMonth, limitPaisa: Long?) {
        require(limitPaisa == null || limitPaisa > 0) { "Budget limit must be above zero" }
        dao.upsert(BudgetEntity(month.toKey(), limitPaisa, clock.millis()))
    }

    private fun YearMonth.toKey(): Int = year * 100 + monthValue
}
