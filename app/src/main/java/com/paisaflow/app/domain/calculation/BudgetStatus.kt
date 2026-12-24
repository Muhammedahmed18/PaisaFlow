package com.paisaflow.app.domain.calculation

import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.period.DateRange
import java.time.YearMonth

/** How a month's spending stands against its limit. */
data class BudgetStatus(val limitPaisa: Long, val spentPaisa: Long) {
    /** Negative once the limit is passed. */
    val remainingPaisa: Long get() = Math.subtractExact(limitPaisa, spentPaisa)

    /** Spending exactly the limit is not over it. */
    val isOverBudget: Boolean get() = spentPaisa > limitPaisa

    /** Whole percent, rounded down, so 100 appears only once the limit is reached. Can pass 100. */
    val percentUsed: Long get() = Math.multiplyExact(spentPaisa, 100L) / limitPaisa
}

/**
 * [limitPaisa] is the limit in force for [month]; null means no budget, and so no status. Only
 * expenses dated inside the month count.
 */
fun budgetStatus(limitPaisa: Long?, month: YearMonth, transactions: List<Transaction>): BudgetStatus? {
    if (limitPaisa == null) return null
    require(limitPaisa > 0) { "Budget limit must be above zero" }
    return BudgetStatus(limitPaisa, totalsOf(transactions, DateRange.of(month)).expensePaisa)
}
