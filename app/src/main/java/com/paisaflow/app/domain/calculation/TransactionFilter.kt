package com.paisaflow.app.domain.calculation

import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.period.DateRange

/** What the history list is narrowed to. A part that is null or blank narrows nothing. */
data class TransactionFilter(
    /** Looked for in the note and the category name, ignoring case. */
    val query: String = "",
    val type: TransactionType? = null,
    val categoryId: Long? = null,
    val range: DateRange? = null,
) {
    val isActive: Boolean
        get() = query.isNotBlank() || type != null || categoryId != null || range != null
}

/** The transactions that pass every part of [filter], in the order given. */
fun filterTransactions(
    transactions: List<Transaction>,
    categoryNames: Map<Long, String>,
    filter: TransactionFilter,
): List<Transaction> {
    val query = filter.query.trim()
    return transactions.filter { transaction ->
        (filter.type == null || transaction.type == filter.type) &&
            (filter.categoryId == null || transaction.categoryId == filter.categoryId) &&
            (filter.range == null || transaction.date in filter.range) &&
            (
                query.isEmpty() ||
                    transaction.note?.contains(query, ignoreCase = true) == true ||
                    categoryNames[transaction.categoryId]?.contains(query, ignoreCase = true) == true
                )
    }
}
