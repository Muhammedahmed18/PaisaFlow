package com.paisaflow.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.domain.calculation.accountBalances
import com.paisaflow.app.domain.calculation.countedInTotals
import com.paisaflow.app.domain.calculation.totalOpeningPaisa
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.LedgerEntry
import com.paisaflow.app.domain.model.mergeNewestFirst
import com.paisaflow.app.ui.accounts.AccountBalance
import com.paisaflow.app.domain.calculation.Totals
import com.paisaflow.app.domain.calculation.totalBalancePaisa
import com.paisaflow.app.domain.calculation.totalsOf
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.period.DateRange
import com.paisaflow.app.ui.transactions.TransactionDeleter
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** How many of the newest transactions Home lists. */
const val RECENT_COUNT = 3

data class HomeUiState(
    val today: LocalDate,
    val balancePaisa: Long = 0,
    val openingBalancePaisa: Long = 0,
    /** Income and expenses of the month [today] is in. */
    val month: Totals = Totals(0, 0),
    val recent: List<LedgerEntry> = emptyList(),
    val categories: Map<Long, Category> = emptyMap(),
    val accounts: Map<Long, Account> = emptyMap(),
    /** The active accounts, and any archived one that still holds money. */
    val accountCards: List<AccountBalance> = emptyList(),
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
)

class HomeViewModel(
    transactions: TransactionRepository,
    categories: CategoryRepository,
    accounts: AccountRepository,
    transfers: TransferRepository,
    private val currentDate: () -> LocalDate,
) : ViewModel() {

    val deleter = TransactionDeleter(transactions, transfers, viewModelScope)

    private val today = MutableStateFlow(currentDate())

    val state: StateFlow<HomeUiState> = combine(
        // The whole ledger, because the balances cover all of it.
        transactions.observeAll(),
        transfers.observeAll(),
        categories.observeAll(),
        accounts.observeAll(),
        today,
    ) { all, moves, categoryList, accountList, date ->
        val opening = totalOpeningPaisa(accountList.filter { !it.excludeFromTotals })
        val balances = accountBalances(accountList, all, moves)
        HomeUiState(
            today = date,
            balancePaisa = totalBalancePaisa(accountList, balances),
            openingBalancePaisa = opening,
            month = totalsOf(countedInTotals(all, accountList), DateRange.of(YearMonth.from(date))),
            recent = mergeNewestFirst(all, moves).take(RECENT_COUNT),
            categories = categoryList.associateBy { it.id },
            accounts = accountList.associateBy { it.id },
            accountCards = accountList
                .map { AccountBalance(it, balances.getValue(it.id)) }
                .filter { !it.account.isArchived || it.balancePaisa != 0L },
            isLoading = false,
        )
    }
        .catch { emit(HomeUiState(today = today.value, isLoading = false, loadFailed = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState(today.value))

    /** Read again when the screen comes back, as the day or month may have changed meanwhile. */
    fun refreshDate() {
        today.value = currentDate()
    }
}
