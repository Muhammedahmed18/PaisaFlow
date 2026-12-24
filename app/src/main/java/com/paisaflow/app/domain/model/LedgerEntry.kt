package com.paisaflow.app.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** One line of history: a [Transaction] or a [Transfer]. */
sealed interface LedgerEntry {
    val id: Long
    val amountPaisa: Long
    val date: LocalDate
    val time: LocalTime?
    val note: String?
    val createdAt: Instant
}

/** Unique across both kinds, whose ids overlap. */
val LedgerEntry.listKey: String
    get() = if (this is Transfer) "transfer-$id" else "transaction-$id"

/** The newest first, in the same order the database uses. An entry with no time goes last in its day. */
private val newestFirst: Comparator<LedgerEntry> =
    compareByDescending<LedgerEntry> { it.date }
        .thenByDescending(nullsFirst<LocalTime>()) { it.time }
        .thenByDescending { it.createdAt }
        .thenByDescending { it.id }

fun mergeNewestFirst(transactions: List<Transaction>, transfers: List<Transfer>): List<LedgerEntry> =
    (transactions + transfers).sortedWith(newestFirst)
