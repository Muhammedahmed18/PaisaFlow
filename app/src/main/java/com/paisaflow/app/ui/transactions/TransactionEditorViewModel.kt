package com.paisaflow.app.ui.transactions

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.data.repository.TransferRepository
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.LedgerEntry
import com.paisaflow.app.domain.model.MAX_NOTE_LENGTH
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.TransferDraft
import com.paisaflow.app.domain.money.AmountError
import com.paisaflow.app.domain.money.AmountParseResult
import com.paisaflow.app.domain.money.formatPkrForInput
import com.paisaflow.app.domain.money.parsePkr
import java.time.LocalDate
import java.time.LocalTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Longest note the app accepts. */

private const val AMOUNT_KEY = "amount"
private const val TYPE_KEY = "type"
private const val DATE_KEY = "date"
private const val TIME_KEY = "time"
private const val NOTE_KEY = "note"
private const val START_DATE_KEY = "start_date"
private const val START_TIME_KEY = "start_time"
private const val NO_TIME = -1
private const val TRANSFER_KEY = "transfer"
private const val ACCOUNT_KEY = "account"
private const val TO_ACCOUNT_KEY = "to_account"
private const val START_ACCOUNT_KEY = "start_account"
private const val START_TO_KEY = "start_to_account"

/** Each type remembers its own choice, so switching to the other and back loses nothing. */
private fun categoryKey(type: TransactionType) = "category_$type"

private fun LocalTime?.minuteOfDay(): Int = this?.let { it.hour * 60 + it.minute } ?: NO_TIME

/**
 * Edits the entry [transactionId], or creates one when it is null. The id is a transfer's when
 * [isTransferEntry] is true. A new entry can be switched between expense, income and transfer.
 */
class TransactionEditorViewModel(
    private val transactions: TransactionRepository,
    private val categories: CategoryRepository,
    private val accounts: AccountRepository,
    private val transfers: TransferRepository,
    private val savedState: SavedStateHandle,
    val transactionId: Long?,
    private val currentDate: () -> LocalDate,
    private val isTransferEntry: Boolean = false,
    currentTime: () -> LocalTime = LocalTime::now,
) : ViewModel() {

    /** Plain digits; the field adds the commas. */
    val amount = TextFieldState(savedState[AMOUNT_KEY] ?: "")

    var type by mutableStateOf(TransactionType.valueOf(savedState[TYPE_KEY] ?: "EXPENSE"))
        private set
    var categoryId by mutableStateOf<Long?>(savedState[categoryKey(type)])
        private set
    var date by mutableStateOf(
        savedState.get<Long>(DATE_KEY)?.let(LocalDate::ofEpochDay) ?: currentDate(),
    )
        private set
    var time by mutableStateOf(
        savedState.get<Int>(TIME_KEY).let { minute ->
            when (minute) {
                null -> currentTime().withSecond(0).withNano(0)
                NO_TIME -> null
                else -> LocalTime.of(minute / 60, minute % 60)
            }
        },
    )
        private set
    var note by mutableStateOf(savedState[NOTE_KEY] ?: "")
        private set

    var isTransfer by mutableStateOf(savedState[TRANSFER_KEY] ?: isTransferEntry)
        private set

    /** The account of an expense or income, and where a transfer's money comes from. */
    var accountId by mutableStateOf<Long?>(savedState[ACCOUNT_KEY])
        private set
    var toAccountId by mutableStateOf<Long?>(savedState[TO_ACCOUNT_KEY])
        private set
    var accountsMissing by mutableStateOf(false)
        private set

    private var allCategories by mutableStateOf<List<Category>>(emptyList())
    private var allAccounts by mutableStateOf<List<Account>>(emptyList())

    /** Archived accounts this entry already has, which stay selectable for it. */
    private var keptAccountIds by mutableStateOf<List<Long>>(emptyList())

    /** The accounts to pick from. */
    val accountChoices: List<Account>
        get() = allAccounts.filter { !it.isArchived || it.id in keptAccountIds }

    /** The archived category this entry already has, which stays selectable for it. */
    private var keptCategoryId by mutableStateOf<Long?>(null)

    var amountError by mutableStateOf<AmountError?>(null)
        private set
    var categoryMissing by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var isReady by mutableStateOf(false)
        private set

    /** True while a write runs, which blocks a second one. */
    var isBusy by mutableStateOf(false)
        private set

    /** True after a save, so that it can be confirmed to the user. */
    var isSaved by mutableStateOf(false)
        private set

    /** True after the entry was deleted from the form. */
    var isDeleted by mutableStateOf(false)
        private set

    /** True when there is nothing left to do and the screen should close. */
    var isFinished by mutableStateOf(false)
        private set

    /** The saved entry being edited, once read. */
    private var original by mutableStateOf<Transaction?>(null)
    private var originalTransfer by mutableStateOf<com.paisaflow.app.domain.model.Transfer?>(null)

    // What a new entry was filled in with, which the user did not type.
    private val startDate: Long
    private val startTime: Int

    init {
        startDate = savedState[START_DATE_KEY] ?: date.toEpochDay()
        startTime = savedState[START_TIME_KEY] ?: time.minuteOfDay()
        savedState[START_DATE_KEY] = startDate
        savedState[START_TIME_KEY] = startTime
    }

    /** Whether closing now would lose something the user entered or changed. */
    val hasUnsavedInput: Boolean
        get() {
            val typed = amount.text.toString()
            if (transactionId == null) {
                return typed.isNotEmpty() || note.isNotBlank() || categoryId != null ||
                    date.toEpochDay() != startDate || time.minuteOfDay() != startTime ||
                    accountId != savedState.get<Long>(START_ACCOUNT_KEY) ||
                    (isTransfer && toAccountId != savedState.get<Long>(START_TO_KEY))
            }
            originalTransfer?.let {
                return typed != formatPkrForInput(it.amountPaisa) || accountId != it.fromAccountId ||
                    toAccountId != it.toAccountId || date != it.date || time != it.time ||
                    note != it.note.orEmpty()
            }
            val saved = original ?: return false
            return typed != formatPkrForInput(saved.amountPaisa) || type != saved.type ||
                categoryId != saved.categoryId || accountId != saved.accountId ||
                date != saved.date || time != saved.time || note != saved.note.orEmpty()
        }

    /** The categories to pick from for the chosen type. */
    val choices: List<Category>
        get() = allCategories.filter {
            it.type == type && (!it.isArchived || it.id == keptCategoryId)
        }

    /** The first level of [choices]. A choice whose parent is not offered stands on its own. */
    val mainChoices: List<Category>
        get() {
            val offered = choices
            val ids = offered.map { it.id }.toSet()
            return offered.filter { it.parentId == null || it.parentId !in ids }
        }

    /** The main category of the chosen one, which is itself when it is not a subcategory. */
    val mainCategoryId: Long?
        get() {
            val chosen = choices.find { it.id == categoryId } ?: return null
            return chosen.parentId?.takeIf { parent -> choices.any { it.id == parent } } ?: chosen.id
        }

    /** What can be picked under the chosen category. */
    val subChoices: List<Category>
        get() = mainCategoryId?.let { main -> choices.filter { it.parentId == main } }.orEmpty()

    /** For naming a category by its whole path. */
    val categoriesById: Map<Long, Category>
        get() = allCategories.associateBy { it.id }

    /** Picking a subcategory is optional, so picking it again goes back to the category. */
    fun toggleSubcategory(category: Category) {
        changeCategory(if (categoryId == category.id) category.parentId!! else category.id)
    }

    /** The latest day the date picker allows. */
    val latestDate: LocalDate get() = maxOf(currentDate(), date)

    init {
        // Read before anything is written back, to know what the user had already changed.
        val restored = savedState.contains(AMOUNT_KEY)
        viewModelScope.launch {
            try {
                if (transactionId != null && isTransferEntry) {
                    val current = transfers.observe(transactionId).first()
                    if (current == null) {
                        isFinished = true
                        return@launch
                    }
                    originalTransfer = current
                    keptAccountIds = listOf(current.fromAccountId, current.toAccountId)
                    if (!restored) {
                        amount.edit { replace(0, length, formatPkrForInput(current.amountPaisa)) }
                        changeAccount(current.fromAccountId)
                        changeToAccount(current.toAccountId)
                        changeDate(current.date)
                        changeTime(current.time)
                        changeNote(current.note.orEmpty())
                    }
                } else if (transactionId != null) {
                    val current = transactions.observe(transactionId).first()
                    if (current == null) {
                        isFinished = true
                        return@launch
                    }
                    original = current
                    keptCategoryId = current.categoryId
                    keptAccountIds = listOf(current.accountId)
                    // Keep what the user had typed if the system restarted the app.
                    if (!restored) {
                        amount.edit { replace(0, length, formatPkrForInput(current.amountPaisa)) }
                        changeType(current.type)
                        changeCategory(current.categoryId)
                        changeAccount(current.accountId)
                        changeDate(current.date)
                        changeTime(current.time)
                        changeNote(current.note.orEmpty())
                    }
                }
                rememberInput()
                val lastUsed = if (transactionId == null) lastUsedAccount() else null
                combine(categories.observeAll(), accounts.observeAll(), ::Pair).collect { (c, a) ->
                    allCategories = c
                    allAccounts = a
                    fillAccounts(lastUsed)
                    isReady = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
            }
        }
    }

    /** The account of the entry recorded most recently. */
    private suspend fun lastUsedAccount(): Long? {
        val transaction = transactions.observeAll().first().maxByOrNull { it.createdAt }
        val transfer = transfers.observeAll().first().maxByOrNull { it.createdAt }
        return if (transfer != null && (transaction == null || transfer.createdAt > transaction.createdAt)) {
            transfer.fromAccountId
        } else {
            transaction?.accountId
        }
    }

    /** Preselects accounts where none, or one that has gone, is chosen. */
    private fun fillAccounts(lastUsed: Long?) {
        val ids = accountChoices.map { it.id }
        if (accountId !in ids) accountId = lastUsed?.takeIf { it in ids } ?: ids.firstOrNull()
        if (toAccountId !in ids || toAccountId == accountId) {
            toAccountId = ids.firstOrNull { it != accountId }
        }
        savedState[ACCOUNT_KEY] = accountId
        savedState[TO_ACCOUNT_KEY] = toAccountId
        if (!savedState.contains(START_ACCOUNT_KEY)) savedState[START_ACCOUNT_KEY] = accountId
        if (!savedState.contains(START_TO_KEY)) savedState[START_TO_KEY] = toAccountId
    }

    /** Saves what was typed, so that it survives the system closing the app. */
    private fun rememberInput() {
        savedState[AMOUNT_KEY] = amount.text.toString()
        savedState[TYPE_KEY] = type.name
        savedState[categoryKey(type)] = categoryId
        savedState[DATE_KEY] = date.toEpochDay()
        savedState[TIME_KEY] = time.minuteOfDay()
        savedState[NOTE_KEY] = note
        viewModelScope.launch {
            snapshotFlow { amount.text.toString() }.drop(1).collect {
                savedState[AMOUNT_KEY] = it
                amountError = null
            }
        }
    }

    fun chooseTransfer() {
        isTransfer = true
        categoryMissing = false
        savedState[TRANSFER_KEY] = true
    }

    /** Choosing the other side's account swaps the two. */
    fun changeAccount(id: Long) {
        if (isTransfer && id == toAccountId) toAccountId = accountId
        accountId = id
        accountsMissing = false
        savedState[ACCOUNT_KEY] = id
        savedState[TO_ACCOUNT_KEY] = toAccountId
    }

    fun changeToAccount(id: Long) {
        if (id == accountId) accountId = toAccountId
        toAccountId = id
        accountsMissing = false
        savedState[ACCOUNT_KEY] = accountId
        savedState[TO_ACCOUNT_KEY] = id
    }

    fun changeType(value: TransactionType) {
        isTransfer = false
        savedState[TRANSFER_KEY] = false
        type = value
        categoryId = savedState[categoryKey(value)]
        categoryMissing = false
        savedState[TYPE_KEY] = value.name
    }

    fun changeCategory(id: Long) {
        categoryId = id
        categoryMissing = false
        savedState[categoryKey(type)] = id
    }

    fun changeDate(value: LocalDate) {
        date = value
        savedState[DATE_KEY] = value.toEpochDay()
    }

    fun changeTime(value: LocalTime?) {
        time = value
        savedState[TIME_KEY] = value.minuteOfDay()
    }

    fun changeNote(value: String) {
        note = value.take(MAX_NOTE_LENGTH)
        savedState[NOTE_KEY] = note
    }

    /** Deletes the saved entry being edited, then closes. */
    fun delete() {
        val id = transactionId ?: return
        if (!isReady || isBusy || isFinished) return
        isBusy = true
        failed = false
        viewModelScope.launch {
            try {
                isDeleted = if (isTransferEntry) transfers.delete(id) else transactions.delete(id)
                isFinished = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
            } finally {
                isBusy = false
            }
        }
    }

    /** The entry as it is stored, for the question asked before deleting it. */
    val savedEntry: LedgerEntry?
        get() = original ?: originalTransfer

    val accountsById: Map<Long, Account>
        get() = allAccounts.associateBy { it.id }

    fun save() {
        if (!isReady || isBusy || isFinished) return
        val parsed = parsePkr(amount.text.toString())
        amountError = (parsed as? AmountParseResult.Invalid)?.error
        failed = false
        val ids = accountChoices.map { it.id }
        val account = accountId?.takeIf { it in ids }
        val write: suspend () -> Boolean = if (isTransfer) {
            val to = toAccountId?.takeIf { it in ids && it != account }
            accountsMissing = account == null || to == null
            if (parsed !is AmountParseResult.Valid || account == null || to == null) return
            val draft = TransferDraft(parsed.paisa, account, to, date, time, note)
            suspend {
                if (transactionId == null) {
                    transfers.add(draft)
                    true
                } else {
                    transfers.edit(transactionId, draft)
                }
            }
        } else {
            val category = categoryId?.takeIf { id -> choices.any { it.id == id } }
            categoryMissing = category == null
            accountsMissing = account == null
            if (parsed !is AmountParseResult.Valid || category == null || account == null) return
            val draft = TransactionDraft(parsed.paisa, type, category, date, time, note, account)
            suspend {
                if (transactionId == null) {
                    transactions.add(draft)
                    true
                } else {
                    transactions.edit(transactionId, draft)
                }
            }
        }

        isBusy = true
        viewModelScope.launch {
            try {
                // False when it was deleted meanwhile, which leaves nothing to save.
                isSaved = write()
                isFinished = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
            } finally {
                isBusy = false
            }
        }
    }
}
