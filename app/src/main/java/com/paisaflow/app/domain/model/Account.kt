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
    MOBILE_WALLET("mobile_wallet"),
    SAFE("safe"),
    GOLD("gold"),
    INVESTMENT("investment"),
    CRYPTO("crypto"),
    SHARED("shared"),
    SHOP("shop"),
    ;

    companion object {
        fun fromKey(key: String): AccountIcon = entries.firstOrNull { it.key == key } ?: WALLET

        /** The icon that suits an account of this name, or null when the name gives no clue. */
        fun guess(name: String): AccountIcon? {
            val words = name.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
            fun has(vararg starts: String) = words.any { word -> starts.any { word.startsWith(it) } }
            // Wallets come first: "JazzCash" is a wallet, not cash.
            return when {
                has("wallet", "easypaisa", "jazzcash", "sadapay", "nayapay", "paypal") -> WALLET
                has("saving", "committee", "goal", "emergency") -> SAVINGS
                has("card", "credit", "debit", "visa", "mastercard") -> CARD
                has("bank", "meezan", "alfalah", "allied") || words.any { it in BANK_SHORT_NAMES } -> BANK
                has("cash") -> CASH
                else -> null
            }
        }

        private val BANK_SHORT_NAMES = setOf("hbl", "ubl", "mcb", "nbp", "scb")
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
