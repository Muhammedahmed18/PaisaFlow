package com.paisaflow.app.domain.calculation

import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.Transfer

/**
 * Each account's balance: opening + income - expenses + transfers in - transfers out.
 * [transactions] and [transfers] must be the whole ledger.
 */
fun accountBalances(
    accounts: List<Account>,
    transactions: List<Transaction>,
    transfers: List<Transfer>,
): Map<Long, Long> {
    val balances = accounts.associateTo(mutableMapOf()) { it.id to it.openingBalancePaisa }
    fun move(accountId: Long, paisa: Long) {
        balances[accountId] = Math.addExact(balances[accountId] ?: 0L, paisa)
    }
    transactions.forEach {
        move(it.accountId, if (it.type == TransactionType.INCOME) it.amountPaisa else -it.amountPaisa)
    }
    transfers.forEach {
        move(it.fromAccountId, -it.amountPaisa)
        move(it.toAccountId, it.amountPaisa)
    }
    return balances
}

/**
 * The transactions that count towards income and expense figures: those of accounts not left out.
 * Each account's own balance always uses every transaction.
 */
fun countedInTotals(transactions: List<Transaction>, accounts: List<Account>): List<Transaction> {
    val excluded = accounts.filter { it.excludeFromTotals }.mapTo(mutableSetOf()) { it.id }
    return transactions.filter { it.accountId !in excluded }
}

/** The current balance: what is in the accounts that are not left out. */
fun totalBalancePaisa(accounts: List<Account>, balances: Map<Long, Long>): Long =
    accounts.filter { !it.excludeFromTotals }
        .fold(0L) { sum, account -> Math.addExact(sum, balances.getValue(account.id)) }

/** What is in the accounts left out of the current balance. */
fun savingsBalancePaisa(accounts: List<Account>, balances: Map<Long, Long>): Long =
    accounts.filter { it.excludeFromTotals }
        .fold(0L) { sum, account -> Math.addExact(sum, balances.getValue(account.id)) }

fun totalOpeningPaisa(accounts: List<Account>): Long =
    accounts.fold(0L) { sum, account -> Math.addExact(sum, account.openingBalancePaisa) }
