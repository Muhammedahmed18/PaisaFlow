package com.paisaflow.app.domain.model

import java.time.Instant

/** Longest account name the app accepts. */
const val MAX_ACCOUNT_NAME_LENGTH = 30

/** The id of the account every database starts with. */
const val FIRST_ACCOUNT_ID = 1L

/** Keys of the account icons, as stored in the database. Never rename one. */
enum class AccountIcon(val key: String) {
    CASH("cash"),
    BANK("bank"),
    WALLET("wallet"),
    CARD("card"),
    SAVINGS("savings"),
    ;

    companion object {
        fun fromKey(key: String): AccountIcon = entries.firstOrNull { it.key == key } ?: WALLET
    }
}

data class Account(
    val id: Long,
    val name: String,
    /** Key of an [AccountIcon]. */
    val icon: String,
    /** ARGB colour. */
    val color: Int,
    /** What was in it before tracking started; zero or more. */
    val openingBalancePaisa: Long,
    val sortOrder: Int,
    val isArchived: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
    /** Its income and expenses are left out of the period figures, as for savings. */
    val excludeFromTotals: Boolean = false,
)
