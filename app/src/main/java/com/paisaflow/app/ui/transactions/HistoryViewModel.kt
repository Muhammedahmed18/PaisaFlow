package com.paisaflow.app.ui.transactions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.domain.calculation.filterTransfers
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.LedgerEntry
import com.paisaflow.app.domain.model.Transfer
import com.paisaflow.app.domain.model.mergeNewestFirst
import com.paisaflow.app.domain.calculation.TransactionFilter
import com.paisaflow.app.domain.calculation.filterTransactions
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.categoryPath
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
    val accountId: Long? = null,
    val transfersOnly: Boolean = false,
)

data class HistoryDay(val date: LocalDate, val entries: List<LedgerEntry>)

data class HistoryUiState(
    val choices: HistoryChoices = HistoryChoices(),
    val days: List<HistoryDay> = emptyList(),
    val categories: Map<Long, Category> = emptyMap(),
    val accounts: Map<Long, Account> = emptyMap(),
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
private const val ACCOUNT_KEY = "account"
private const val TRANSFERS_KEY = "transfers"

private data class Ledger(
    val transactions: List<Transaction>,
    val categories: List<Category>,
    val transfers: List<Transfer>,
    val accounts: List<Account>,
)

class HistoryViewModel(
    transactions: TransactionRepository,
    categories: CategoryRepository,
    accounts: AccountRepository,
    transfers: TransferRepository,
    private val savedState: SavedStateHandle,
    private val currentDate: () -> LocalDate,
) : ViewModel() {

    /** Kept outside [state] so that the search box never lags behind the keyboard. */
    var query by mutableStateOf(savedState[QUERY_KEY] ?: "")
        private set

    private val queryFlow = savedState.getStateFlow(QUERY_KEY, query)

    private val periodChoices = combine(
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

    private val choices = combine(
        periodChoices,
        savedState.getStateFlow<Long?>(ACCOUNT_KEY, null),
        savedState.getStateFlow(TRANSFERS_KEY, false),
    ) { chosen, account, transfersOnly ->
        chosen.copy(accountId = account, transfersOnly = transfersOnly)
    }

    // Null stands for a failed read.
    private val ledger = combine(
        transactions.observeAll(),
        categories.observeAll(),
        transfers.observeAll(),
        accounts.observeAll(),
        ::Ledger,
    )
        .map<Ledger, Ledger?> { it }
        .catch { emit(null) }

    val state: StateFlow<HistoryUiState> =
        combine(ledger, choices, queryFlow) { data, chosen, text ->
            if (data == null) {
                return@combine HistoryUiState(chosen, isLoading = false, loadFailed = true)
            }
            val (all, allCategories, allTransfers, allAccounts) = data
            val byId = allCategories.associateBy { it.id }
            val accountsById = allAccounts.associateBy { it.id }
            val filter = TransactionFilter(
                text,
                chosen.type,
                chosen.categoryId,
                chosen.range,
                chosen.accountId,
                chosen.transfersOnly,
            )
            val shown = mergeNewestFirst(
                filterTransactions(
                    all,
                    byId.mapValues { categoryPath(it.value, byId) },
                    filter,
                    allCategories.mapNotNull { category -> category.parentId?.let { category.id to it } }.toMap(),
                ),
                filterTransfers(allTransfers, accountsById.mapValues { it.value.name }, filter),
            )
            HistoryUiState(
                choices = chosen,
                days = shown.groupBy { it.date }.map { (date, rows) -> HistoryDay(date, rows) },
                categories = byId,
                accounts = accountsById,
                filterCategories = allCategories
                    .filter { chosen.type == null || it.type == chosen.type }
                    // Each subcategory right after the category it is under.
                    .let { offered ->
                        val children = offered.filter { it.parentId != null }.groupBy { it.parentId }
                        offered.filter { it.parentId == null }.flatMap { listOf(it) + children[it.id].orEmpty() }
                    },
                today = currentDate(),
                isLedgerEmpty = all.isEmpty() && allTransfers.isEmpty(),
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
        savedState[TRANSFERS_KEY] = false
    }

    /** A transfer has no category, so that filter is dropped. */
    fun chooseTransfers() {
        chooseType(null)
        chooseCategory(null)
        savedState[TRANSFERS_KEY] = true
    }

    /** What this month's figure for [categoryId] on the Categories screen is made of. */
    fun showCategory(categoryId: Long) {
        chooseAccount(null)
        changeQuery("")
        savedState[TYPE_KEY] = null
        savedState[TRANSFERS_KEY] = false
        savedState[PRESET_KEY] = DatePreset.THIS_MONTH.name
        savedState[CATEGORY_KEY] = categoryId
    }

    /** Null shows every account. */
    fun chooseAccount(id: Long?) {
        savedState[ACCOUNT_KEY] = id
    }

    fun chooseCategory(id: Long?) {
        if (id != null) savedState[TRANSFERS_KEY] = false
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
        chooseAccount(null)
        choosePreset(DatePreset.ALL)
    }
}
