package com.paisaflow.app.ui.transactions

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.TransactionRepository
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionDraft
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.money.AmountError
import com.paisaflow.app.domain.money.AmountParseResult
import com.paisaflow.app.domain.money.formatPkrForInput
import com.paisaflow.app.domain.money.parsePkr
import java.time.LocalDate
import java.time.LocalTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Longest note the app accepts. */
const val MAX_NOTE_LENGTH = 200

private const val AMOUNT_KEY = "amount"
private const val TYPE_KEY = "type"
private const val DATE_KEY = "date"
private const val TIME_KEY = "time"
private const val NOTE_KEY = "note"
private const val START_DATE_KEY = "start_date"
private const val START_TIME_KEY = "start_time"
private const val NO_TIME = -1

/** Each type remembers its own choice, so switching to the other and back loses nothing. */
private fun categoryKey(type: TransactionType) = "category_$type"

private fun LocalTime?.minuteOfDay(): Int = this?.let { it.hour * 60 + it.minute } ?: NO_TIME

/** Edits the transaction [transactionId], or creates one when it is null. */
class TransactionEditorViewModel(
    private val transactions: TransactionRepository,
    private val categories: CategoryRepository,
    private val savedState: SavedStateHandle,
    val transactionId: Long?,
    private val currentDate: () -> LocalDate,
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

    private var allCategories by mutableStateOf<List<Category>>(emptyList())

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

    /** True when there is nothing left to do and the screen should close. */
    var isFinished by mutableStateOf(false)
        private set

    /** The saved entry being edited, once read. */
    private var original by mutableStateOf<Transaction?>(null)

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
                    date.toEpochDay() != startDate || time.minuteOfDay() != startTime
            }
            val saved = original ?: return false
            return typed != formatPkrForInput(saved.amountPaisa) || type != saved.type ||
                categoryId != saved.categoryId || date != saved.date || time != saved.time ||
                note != saved.note.orEmpty()
        }

    /** The categories to pick from for the chosen type. */
    val choices: List<Category>
        get() = allCategories.filter {
            it.type == type && (!it.isArchived || it.id == keptCategoryId)
        }

    /** The latest day the date picker allows. */
    val latestDate: LocalDate get() = maxOf(currentDate(), date)

    init {
        // Read before anything is written back, to know what the user had already changed.
        val restored = savedState.contains(AMOUNT_KEY)
        viewModelScope.launch {
            try {
                if (transactionId != null) {
                    val current = transactions.observe(transactionId).first()
                    if (current == null) {
                        isFinished = true
                        return@launch
                    }
                    original = current
                    keptCategoryId = current.categoryId
                    // Keep what the user had typed if the system restarted the app.
                    if (!restored) {
                        amount.edit { replace(0, length, formatPkrForInput(current.amountPaisa)) }
                        changeType(current.type)
                        changeCategory(current.categoryId)
                        changeDate(current.date)
                        changeTime(current.time)
                        changeNote(current.note.orEmpty())
                    }
                }
                rememberInput()
                categories.observeAll().collect {
                    allCategories = it
                    isReady = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
            }
        }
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

    fun changeType(value: TransactionType) {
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

    fun save() {
        if (!isReady || isBusy || isFinished) return
        val parsed = parsePkr(amount.text.toString())
        val category = categoryId?.takeIf { id -> choices.any { it.id == id } }
        amountError = (parsed as? AmountParseResult.Invalid)?.error
        categoryMissing = category == null
        failed = false
        if (parsed !is AmountParseResult.Valid || category == null) return

        val draft = TransactionDraft(parsed.paisa, type, category, date, time, note)
        isBusy = true
        viewModelScope.launch {
            try {
                if (transactionId == null) {
                    transactions.add(draft)
                    isSaved = true
                } else {
                    // False when it was deleted meanwhile, which leaves nothing to save.
                    isSaved = transactions.edit(transactionId, draft)
                }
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
