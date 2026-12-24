package com.paisaflow.app.ui.transactions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.calculation.TransactionFilter
import com.paisaflow.app.domain.calculation.filterTransactions
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.period.DateRange
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class DatePreset { ALL, THIS_MONTH, LAST_MONTH, CUSTOM }

/** What the user chose to filter by. */
data class HistoryChoices(
    val type: TransactionType? = null,
    val categoryId: Long? = null,
    val preset: DatePreset = DatePreset.ALL,
    val range: DateRange? = null,
)

data class HistoryDay(val date: LocalDate, val transactions: List<Transaction>)

data class HistoryUiState(
    val choices: HistoryChoices = HistoryChoices(),
    val days: List<HistoryDay> = emptyList(),
    val categories: Map<Long, Category> = emptyMap(),
    /** The categories the category filter offers, archived ones included. */
    val filterCategories: List<Category> = emptyList(),
    val today: LocalDate = LocalDate.MIN,
    /** Nothing has been recorded at all, as opposed to nothing matching. */
    val isLedgerEmpty: Boolean = false,
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
)

private const val QUERY_KEY = "query"
private const val TYPE_KEY = "type"
private const val CATEGORY_KEY = "category"
private const val PRESET_KEY = "preset"
private const val FROM_KEY = "from"
private const val TO_KEY = "to"

class HistoryViewModel(
    transactions: TransactionRepository,
    categories: CategoryRepository,
    private val savedState: SavedStateHandle,
    private val currentDate: () -> LocalDate,
) : ViewModel() {

    val deleter = TransactionDeleter(transactions, viewModelScope)

    /** Kept outside [state] so that the search box never lags behind the keyboard. */
    var query by mutableStateOf(savedState[QUERY_KEY] ?: "")
        private set

    private val queryFlow = savedState.getStateFlow(QUERY_KEY, query)

    private val choices = combine(
        savedState.getStateFlow<String?>(TYPE_KEY, null),
        savedState.getStateFlow<Long?>(CATEGORY_KEY, null),
        savedState.getStateFlow(PRESET_KEY, DatePreset.ALL.name),
        savedState.getStateFlow<Long?>(FROM_KEY, null),
        savedState.getStateFlow<Long?>(TO_KEY, null),
    ) { type, category, presetName, from, to ->
        val preset = DatePreset.valueOf(presetName)
        val month = YearMonth.from(currentDate())
        val range = when (preset) {
            DatePreset.ALL -> null
            DatePreset.THIS_MONTH -> DateRange.of(month)
            DatePreset.LAST_MONTH -> DateRange.of(month.minusMonths(1))
            DatePreset.CUSTOM -> if (from != null && to != null) {
                DateRange.inclusive(LocalDate.ofEpochDay(from), LocalDate.ofEpochDay(to))
            } else {
                null
            }
        }
        HistoryChoices(type?.let(TransactionType::valueOf), category, preset, range)
    }

    // Null stands for a failed read.
    private val ledger = combine(transactions.observeAll(), categories.observeAll()) { a, b -> a to b }
        .map<Pair<List<Transaction>, List<Category>>, Pair<List<Transaction>, List<Category>>?> { it }
        .catch { emit(null) }

    val state: StateFlow<HistoryUiState> =
        combine(ledger, choices, queryFlow) { data, chosen, text ->
            if (data == null) {
                return@combine HistoryUiState(chosen, isLoading = false, loadFailed = true)
            }
            val (all, allCategories) = data
            val byId = allCategories.associateBy { it.id }
            val filter = TransactionFilter(text, chosen.type, chosen.categoryId, chosen.range)
            val shown = filterTransactions(all, byId.mapValues { it.value.name }, filter)
            HistoryUiState(
                choices = chosen,
                // The repository already returns the newest first.
                days = shown.groupBy { it.date }.map { (date, rows) -> HistoryDay(date, rows) },
                categories = byId,
                filterCategories = allCategories.filter {
                    chosen.type == null || it.type == chosen.type
                },
                today = currentDate(),
                isLedgerEmpty = all.isEmpty(),
                isLoading = false,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun changeQuery(value: String) {
        query = value
        savedState[QUERY_KEY] = value
    }

    /** Null shows both types. A category of the other type is dropped, as it could match nothing. */
    fun chooseType(type: TransactionType?) {
        val category = state.value.categories[savedState.get<Long?>(CATEGORY_KEY)]
        if (type != null && category != null && category.type != type) chooseCategory(null)
        savedState[TYPE_KEY] = type?.name
    }

    fun chooseCategory(id: Long?) {
        savedState[CATEGORY_KEY] = id
    }

    fun choosePreset(preset: DatePreset) {
        savedState[PRESET_KEY] = preset.name
    }

    /** Both days count, in either order. */
    fun chooseDates(first: LocalDate, last: LocalDate) {
        savedState[FROM_KEY] = minOf(first, last).toEpochDay()
        savedState[TO_KEY] = maxOf(first, last).toEpochDay()
        choosePreset(DatePreset.CUSTOM)
    }

    fun clearFilters() {
        changeQuery("")
        chooseType(null)
        chooseCategory(null)
        choosePreset(DatePreset.ALL)
    }
}
