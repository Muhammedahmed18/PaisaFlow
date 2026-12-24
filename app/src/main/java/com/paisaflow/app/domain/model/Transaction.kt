package com.paisaflow.app.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Largest amount one transaction may hold: Rs 999,999,999.99, in paisa. */
const val MAX_TRANSACTION_PAISA = 99_999_999_999L

/** The values a user enters. The amount is always positive; [type] gives its direction. */
data class TransactionDraft(
    val amountPaisa: Long,
    val type: TransactionType,
    val categoryId: Long,
    val date: LocalDate,
    /** Optional, kept to the minute. */
    val time: LocalTime? = null,
    val note: String? = null,
)

data class Transaction(
    val id: Long,
    val amountPaisa: Long,
    val type: TransactionType,
    val categoryId: Long,
    val date: LocalDate,
    val time: LocalTime?,
    val note: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
)
