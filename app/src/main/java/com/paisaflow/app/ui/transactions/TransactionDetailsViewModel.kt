package com.paisaflow.app.ui.transactions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.LedgerEntry
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.Transfer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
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
    data class Shown(
        val entry: LedgerEntry,
        val categories: Map<Long, Category>,
        val accounts: Map<Long, Account>,
    ) : DetailsUiState
}

/** Shows the entry [entryId], which is a transfer's id when [isTransfer] is true. */
class TransactionDetailsViewModel(
    private val transactions: TransactionRepository,
    categories: CategoryRepository,
    accounts: AccountRepository,
    private val transfers: TransferRepository,
    private val entryId: Long,
    private val isTransfer: Boolean = false,
) : ViewModel() {

    private val entry: Flow<LedgerEntry?> =
        if (isTransfer) transfers.observe(entryId) else transactions.observe(entryId)

    val state: StateFlow<DetailsUiState> =
        combine(entry, categories.observeAll(), accounts.observeAll()) { shown, allCategories, allAccounts ->
            if (shown == null) {
                DetailsUiState.Gone
            } else {
                DetailsUiState.Shown(
                    shown,
                    allCategories.associateBy { it.id },
                    allAccounts.associateBy { it.id },
                )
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
                if (isTransfer) transfers.delete(entryId) else transactions.delete(entryId)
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
