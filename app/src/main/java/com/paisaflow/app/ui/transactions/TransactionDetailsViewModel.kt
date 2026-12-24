package com.paisaflow.app.ui.transactions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.Transaction
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DetailsUiState {
    data object Loading : DetailsUiState
    data object LoadFailed : DetailsUiState

    /** It does not exist, or no longer does. */
    data object Gone : DetailsUiState
    data class Shown(val transaction: Transaction, val category: Category?) : DetailsUiState
}

class TransactionDetailsViewModel(
    private val transactions: TransactionRepository,
    categories: CategoryRepository,
    val transactionId: Long,
) : ViewModel() {

    val state: StateFlow<DetailsUiState> =
        combine(transactions.observe(transactionId), categories.observeAll()) { transaction, all ->
            if (transaction == null) {
                DetailsUiState.Gone
            } else {
                DetailsUiState.Shown(transaction, all.find { it.id == transaction.categoryId })
            }
        }
            .catch { emit(DetailsUiState.LoadFailed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailsUiState.Loading)

    var isDeleted by mutableStateOf(false)
        private set
    var deleteFailed by mutableStateOf(false)
        private set
    private var isDeleting = false

    fun delete() {
        if (isDeleting || isDeleted) return
        isDeleting = true
        deleteFailed = false
        viewModelScope.launch {
            try {
                transactions.delete(transactionId)
                isDeleted = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deleteFailed = true
            } finally {
                isDeleting = false
            }
        }
    }
}
