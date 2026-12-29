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

/** What was spent on one category. */
data class CategorySpend(val categoryId: Long, val paisa: Long)

/**
 * Expenses of [transactions] in [range] by category, the largest first. Together they add up to
 * the expense figure [totalsOf] gives for the same input.
 */
fun spendingByCategory(transactions: List<Transaction>, range: DateRange): List<CategorySpend> =
    amountsByCategory(transactions, range, TransactionType.EXPENSE)

/** [spendingByCategory] for either type: income by category works the same way. */
fun amountsByCategory(
    transactions: List<Transaction>,
    range: DateRange,
    type: TransactionType,
): List<CategorySpend> {
    val spent = mutableMapOf<Long, Long>()
    for (transaction in transactions) {
        if (transaction.type != type || transaction.date !in range) continue
        spent[transaction.categoryId] =
            Math.addExact(spent[transaction.categoryId] ?: 0L, transaction.amountPaisa)
    }
    return spent.map { CategorySpend(it.key, it.value) }
        .sortedWith(compareByDescending<CategorySpend> { it.paisa }.thenBy { it.categoryId })
}

/** What was spent on a main category: its own entries and those of its subcategories. */
data class MainCategorySpend(
    val categoryId: Long,
    val paisa: Long,
    /** The split, largest first, when any of it is in a subcategory. Empty otherwise. */
    val parts: List<CategorySpend>,
)

/** [spendingByCategory] added up by main category. [parentOf] gives a subcategory's parent. */
fun spendingByMainCategory(
    transactions: List<Transaction>,
    range: DateRange,
    parentOf: (categoryId: Long) -> Long?,
): List<MainCategorySpend> =
    spendingByCategory(transactions, range)
        .groupBy { parentOf(it.categoryId) ?: it.categoryId }
        .map { (main, parts) ->
            MainCategorySpend(
                categoryId = main,
                paisa = parts.fold(0L) { sum, part -> Math.addExact(sum, part.paisa) },
                parts = if (parts.all { it.categoryId == main }) emptyList() else parts,
            )
        }
        .sortedWith(compareByDescending<MainCategorySpend> { it.paisa }.thenBy { it.categoryId })

/** [part] as a whole percentage of [total], halves rounded up. */
fun percentOf(part: Long, total: Long): Int {
    if (total <= 0) return 0
    return Math.addExact(Math.multiplyExact(part, 100L), total / 2).div(total).toInt()
}

/** Opening balance + all income - all expenses. [allTransactions] must be the whole ledger. */
fun currentBalancePaisa(openingBalancePaisa: Long, allTransactions: List<Transaction>): Long =
    Math.addExact(openingBalancePaisa, totalsOf(allTransactions).netPaisa)
