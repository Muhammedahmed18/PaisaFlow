package com.paisaflow.app.domain.calculation

import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.period.DateRange

/*
 * The one place where money is added up. Every screen must use these, so that their figures agree.
 * Sums use exact arithmetic: they fail loudly rather than wrap round to a wrong number.
 */

data class Totals(val incomePaisa: Long, val expensePaisa: Long) {
    /** Income minus expenses; negative when more went out than came in. */
    val netPaisa: Long get() = Math.subtractExact(incomePaisa, expensePaisa)
}

/** Income and expenses of [transactions], limited to [range] when one is given. */
fun totalsOf(transactions: List<Transaction>, range: DateRange? = null): Totals {
    var income = 0L
    var expense = 0L
    for (transaction in transactions) {
        if (range != null && transaction.date !in range) continue
        when (transaction.type) {
            TransactionType.INCOME -> income = Math.addExact(income, transaction.amountPaisa)
            TransactionType.EXPENSE -> expense = Math.addExact(expense, transaction.amountPaisa)
        }
    }
    return Totals(income, expense)
}

/** Opening balance + all income - all expenses. [allTransactions] must be the whole ledger. */
fun currentBalancePaisa(openingBalancePaisa: Long, allTransactions: List<Transaction>): Long =
    Math.addExact(openingBalancePaisa, totalsOf(allTransactions).netPaisa)
