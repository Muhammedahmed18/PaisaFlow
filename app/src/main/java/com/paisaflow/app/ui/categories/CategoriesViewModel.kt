package com.paisaflow.app.ui.categories

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.calculation.amountsByCategory
import com.paisaflow.app.domain.calculation.countedInTotals
import com.paisaflow.app.domain.calculation.totalsOf
import com.paisaflow.app.domain.period.DateRange
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoriesUiState(
    val type: TransactionType = TransactionType.EXPENSE,
    /** The main categories, in the user's order. */
    val active: List<Category> = emptyList(),
    /** By the id of the category they are under. */
    val subcategories: Map<Long?, List<Category>> = emptyMap(),
    val archived: List<Category> = emptyList(),
    /** The month the figures are for. */
    val month: YearMonth? = null,
    /** This month's amount of each main category, its subcategories included. */
    val amounts: Map<Long, Long> = emptyMap(),
    val expensePaisa: Long = 0,
    val incomePaisa: Long = 0,
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val actionFailed: Boolean = false,
)

private const val TYPE_KEY = "type"

class CategoriesViewModel(
    private val repository: CategoryRepository,
    transactions: TransactionRepository,
    accounts: AccountRepository,
    private val currentDate: () -> LocalDate,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val typeName = savedState.getStateFlow(TYPE_KEY, TransactionType.EXPENSE.name)
    private val actionFailed = MutableStateFlow(false)

    // Null stands for a failed read.
    private val categories = repository.observeAll()
        .map<List<Category>, List<Category>?> { it }
        .catch { emit(null) }

    // The same entries that Home and Insights count.
    private val counted = combine(transactions.observeAll(), accounts.observeAll(), ::countedInTotals)
        .map<List<Transaction>, List<Transaction>?> { it }
        .catch { emit(null) }

    val state: StateFlow<CategoriesUiState> =
        combine(typeName, categories, counted, actionFailed) { name, all, entries, failed ->
            val type = TransactionType.valueOf(name)
            val (archived, active) = all.orEmpty().filter { it.type == type }.partition { it.isArchived }
            val month = YearMonth.from(currentDate())
            val range = DateRange.of(month)
            val totals = totalsOf(entries.orEmpty(), range)
            val parents = all.orEmpty().associate { it.id to it.parentId }
            val amounts = mutableMapOf<Long, Long>()
            amountsByCategory(entries.orEmpty(), range, type).forEach {
                val main = parents[it.categoryId] ?: it.categoryId
                amounts[main] = Math.addExact(amounts[main] ?: 0L, it.paisa)
            }
            CategoriesUiState(
                type = type,
                month = month,
                amounts = amounts,
                expensePaisa = totals.expensePaisa,
                incomePaisa = totals.incomePaisa,
                active = active.filter { it.parentId == null },
                subcategories = active.filter { it.parentId != null }.groupBy { it.parentId },
                archived = archived,
                isLoading = false,
                loadFailed = all == null || entries == null,
                actionFailed = failed,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    fun selectType(type: TransactionType) {
        savedState[TYPE_KEY] = type.name
    }

    fun restore(id: Long) = write { repository.restore(id) }

    fun reorder(ids: List<Long>) = write { repository.reorder(ids) }

    private fun write(block: suspend () -> Unit) {
        actionFailed.value = false
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionFailed.value = true
            }
        }
    }
}
