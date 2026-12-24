package com.paisaflow.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.ProfileRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.calculation.Totals
import com.paisaflow.app.domain.calculation.currentBalancePaisa
import com.paisaflow.app.domain.calculation.totalsOf
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.Transaction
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
    val recent: List<Transaction> = emptyList(),
    val categories: Map<Long, Category> = emptyMap(),
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
)

class HomeViewModel(
    transactions: TransactionRepository,
    categories: CategoryRepository,
    profile: ProfileRepository,
    private val currentDate: () -> LocalDate,
) : ViewModel() {

    val deleter = TransactionDeleter(transactions, viewModelScope)

    private val today = MutableStateFlow(currentDate())

    val state: StateFlow<HomeUiState> = combine(
        // The whole ledger, because the balance covers all of it.
        transactions.observeAll(),
        categories.observeAll(),
        profile.observeOpeningBalancePaisa(),
        today,
    ) { all, categoryList, opening, date ->
        HomeUiState(
            today = date,
            balancePaisa = currentBalancePaisa(opening, all),
            openingBalancePaisa = opening,
            month = totalsOf(all, DateRange.of(YearMonth.from(date))),
            recent = all.take(RECENT_COUNT),
            categories = categoryList.associateBy { it.id },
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
