package com.paisaflow.app.ui.categories

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.TransactionType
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
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val actionFailed: Boolean = false,
)

private const val TYPE_KEY = "type"

class CategoriesViewModel(
    private val repository: CategoryRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val typeName = savedState.getStateFlow(TYPE_KEY, TransactionType.EXPENSE.name)
    private val actionFailed = MutableStateFlow(false)

    // Null stands for a failed read.
    private val categories = repository.observeAll()
        .map<List<Category>, List<Category>?> { it }
        .catch { emit(null) }

    val state: StateFlow<CategoriesUiState> =
        combine(typeName, categories, actionFailed) { name, all, failed ->
            val type = TransactionType.valueOf(name)
            val (archived, active) = all.orEmpty().filter { it.type == type }.partition { it.isArchived }
            CategoriesUiState(
                type = type,
                active = active.filter { it.parentId == null },
                subcategories = active.filter { it.parentId != null }.groupBy { it.parentId },
                archived = archived,
                isLoading = false,
                loadFailed = all == null,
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
