package com.paisaflow.app.domain.calculation

import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.Transfer
import com.paisaflow.app.domain.period.DateRange

/** What the history list is narrowed to. A part that is null or blank narrows nothing. */
data class TransactionFilter(
    /** Looked for in the note and the category name, ignoring case. */
    val query: String = "",
    val type: TransactionType? = null,
    val categoryId: Long? = null,
    val range: DateRange? = null,
    val accountId: Long? = null,
    val transfersOnly: Boolean = false,
) {
    val isActive: Boolean
        get() = query.isNotBlank() || type != null || categoryId != null || range != null ||
            accountId != null || transfersOnly
}

/** The transactions that pass every part of [filter], in the order given. */
fun filterTransactions(
    transactions: List<Transaction>,
    categoryNames: Map<Long, String>,
    filter: TransactionFilter,
    /** Subcategory id to parent id, so that filtering by a category includes what is under it. */
    parentIds: Map<Long, Long> = emptyMap(),
): List<Transaction> {
    val query = filter.query.trim()
    if (filter.transfersOnly) return emptyList()
    return transactions.filter { transaction ->
        (filter.accountId == null || transaction.accountId == filter.accountId) &&
            (filter.type == null || transaction.type == filter.type) &&
            (
                filter.categoryId == null || transaction.categoryId == filter.categoryId ||
                    parentIds[transaction.categoryId] == filter.categoryId
                ) &&
            (filter.range == null || transaction.date in filter.range) &&
            (
                query.isEmpty() ||
                    transaction.note?.contains(query, ignoreCase = true) == true ||
                    categoryNames[transaction.categoryId]?.contains(query, ignoreCase = true) == true
                )
    }
}

/**
 * The transfers that pass [filter]. A transfer has no type or category, so choosing either hides it.
 * The search looks in the note and both account names.
 */
fun filterTransfers(
    transfers: List<Transfer>,
    accountNames: Map<Long, String>,
    filter: TransactionFilter,
): List<Transfer> {
    if (filter.type != null || filter.categoryId != null) return emptyList()
    val query = filter.query.trim()
    return transfers.filter { transfer ->
        val ends = listOf(transfer.fromAccountId, transfer.toAccountId)
        (filter.accountId == null || filter.accountId in ends) &&
            (filter.range == null || transfer.date in filter.range) &&
            (
                query.isEmpty() ||
                    transfer.note?.contains(query, ignoreCase = true) == true ||
                    ends.any { accountNames[it]?.contains(query, ignoreCase = true) == true }
                )
    }
}
