package com.paisaflow.app.ui.insights

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.calculation.Totals
import com.paisaflow.app.domain.calculation.countedInTotals
import com.paisaflow.app.domain.calculation.spendingByMainCategory
import com.paisaflow.app.domain.calculation.totalsOf
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.period.DateRange
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class InsightsPeriod { THIS_MONTH, LAST_MONTH, CUSTOM }

data class CategoryShare(
    val category: Category,
    val paisa: Long,
    /** How it splits between the category itself and its subcategories, if it has spending there. */
    val parts: List<CategoryShare> = emptyList(),
)

data class InsightsUiState(
    val today: LocalDate,
    val period: InsightsPeriod = InsightsPeriod.THIS_MONTH,
    /** The dates the figures cover. */
    val range: DateRange = DateRange.of(YearMonth.from(today)),
    val totals: Totals = Totals(0, 0),
    /** Expenses by category, the largest first. */
    val spending: List<CategoryShare> = emptyList(),
    /** Nothing has been recorded at all, as opposed to nothing in these dates. */
    val isLedgerEmpty: Boolean = false,
    /** Some account is left out of the figures. */
    val someLeftOut: Boolean = false,
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
)

private const val PERIOD_KEY = "period"
private const val FROM_KEY = "from"
private const val TO_KEY = "to"

class InsightsViewModel(
    transactions: TransactionRepository,
    categories: CategoryRepository,
    accounts: AccountRepository,
    private val savedState: SavedStateHandle,
    private val currentDate: () -> LocalDate,
) : ViewModel() {

    private val today = MutableStateFlow(currentDate())

    private val choice = combine(
        savedState.getStateFlow(PERIOD_KEY, InsightsPeriod.THIS_MONTH.name),
        savedState.getStateFlow<Long?>(FROM_KEY, null),
        savedState.getStateFlow<Long?>(TO_KEY, null),
        today,
    ) { name, from, to, date ->
        val month = YearMonth.from(date)
        val period = InsightsPeriod.valueOf(name)
        val range = when (period) {
            InsightsPeriod.THIS_MONTH -> DateRange.of(month)
            InsightsPeriod.LAST_MONTH -> DateRange.of(month.minusMonths(1))
            // Custom is only chosen together with its dates.
            InsightsPeriod.CUSTOM ->
                DateRange.inclusive(LocalDate.ofEpochDay(from!!), LocalDate.ofEpochDay(to!!))
        }
        InsightsUiState(today = date, period = period, range = range)
    }

    val state: StateFlow<InsightsUiState> = combine(
        transactions.observeAll(),
        categories.observeAll(),
        accounts.observeAll(),
        choice,
    ) { all, categoryList, accountList, chosen ->
        val counted = countedInTotals(all, accountList)
        val byId = categoryList.associateBy { it.id }
        chosen.copy(
            totals = totalsOf(counted, chosen.range),
            spending = spendingByMainCategory(counted, chosen.range) { byId[it]?.parentId }
                .map { main ->
                    CategoryShare(
                        byId.getValue(main.categoryId),
                        main.paisa,
                        main.parts.map { CategoryShare(byId.getValue(it.categoryId), it.paisa) },
                    )
                },
            isLedgerEmpty = all.isEmpty(),
            someLeftOut = accountList.any { it.excludeFromTotals },
            isLoading = false,
        )
    }
        .catch { emit(InsightsUiState(today.value, isLoading = false, loadFailed = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState(today.value))

    /** Read again when the screen comes back, as the day or month may have changed meanwhile. */
    fun refreshDate() {
        today.value = currentDate()
    }

    fun chooseThisMonth() {
        savedState[PERIOD_KEY] = InsightsPeriod.THIS_MONTH.name
    }

    fun chooseLastMonth() {
        savedState[PERIOD_KEY] = InsightsPeriod.LAST_MONTH.name
    }

    /** Both days count, in either order. */
    fun chooseDates(first: LocalDate, last: LocalDate) {
        savedState[FROM_KEY] = minOf(first, last).toEpochDay()
        savedState[TO_KEY] = maxOf(first, last).toEpochDay()
        savedState[PERIOD_KEY] = InsightsPeriod.CUSTOM.name
    }
}
