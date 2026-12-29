package com.paisaflow.app.ui.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.domain.calculation.accountBalances
import com.paisaflow.app.domain.calculation.savingsBalancePaisa
import com.paisaflow.app.domain.calculation.totalBalancePaisa
import com.paisaflow.app.domain.model.Account
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountBalance(val account: Account, val balancePaisa: Long)

data class AccountsUiState(
    val active: List<AccountBalance> = emptyList(),
    val archived: List<AccountBalance> = emptyList(),
    val totalPaisa: Long = 0,
    /** What is in the accounts kept in Savings. */
    val savingsPaisa: Long = 0,
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val actionFailed: Boolean = false,
)

class AccountsViewModel(
    private val accounts: AccountRepository,
    transactions: TransactionRepository,
    transfers: TransferRepository,
) : ViewModel() {

    private val actionFailed = MutableStateFlow(false)

    // Null stands for a failed read.
    private val balances = combine(
        accounts.observeAll(),
        transactions.observeAll(),
        transfers.observeAll(),
    ) { all, entries, moves ->
        val byId = accountBalances(all, entries, moves)
        all.map { AccountBalance(it, byId.getValue(it.id)) }
    }
        .map<List<AccountBalance>, List<AccountBalance>?> { it }
        .catch { emit(null) }

    val state: StateFlow<AccountsUiState> = combine(balances, actionFailed) { all, failed ->
        val (archived, active) = all.orEmpty().partition { it.account.isArchived }
        val accountList = all.orEmpty().map { it.account }
        val balanceById = all.orEmpty().associate { it.account.id to it.balancePaisa }
        AccountsUiState(
            savingsPaisa = savingsBalancePaisa(accountList.filterNot { it.isArchived }, balanceById),
            active = active,
            archived = archived,
            totalPaisa = totalBalancePaisa(accountList, balanceById),
            isLoading = false,
            loadFailed = all == null,
            actionFailed = failed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountsUiState())

    fun restore(id: Long) {
        actionFailed.value = false
        viewModelScope.launch {
            try {
                accounts.restore(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionFailed.value = true
            }
        }
    }
}
