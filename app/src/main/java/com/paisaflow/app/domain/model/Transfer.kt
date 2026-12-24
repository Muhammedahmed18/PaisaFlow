package com.paisaflow.app.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** The values a user enters for a transfer. */
data class TransferDraft(
    val amountPaisa: Long,
    val fromAccountId: Long,
    val toAccountId: Long,
    val date: LocalDate,
    val time: LocalTime? = null,
    val note: String? = null,
)

data class Transfer(
    override val id: Long,
    override val amountPaisa: Long,
    val fromAccountId: Long,
    val toAccountId: Long,
    override val date: LocalDate,
    override val time: LocalTime?,
    override val note: String?,
    override val createdAt: Instant,
    val updatedAt: Instant,
) : LedgerEntry
