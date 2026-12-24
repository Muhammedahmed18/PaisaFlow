package com.paisaflow.app.ui.categories

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.CategoryRemoval
import com.paisaflow.app.data.repository.CategoryRepository
import com.paisaflow.app.data.repository.DuplicateCategoryNameException
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.CategoryColor
import com.paisaflow.app.domain.model.CategoryIcon
import com.paisaflow.app.domain.model.MAX_CATEGORY_NAME_LENGTH
import com.paisaflow.app.domain.model.TransactionType
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

sealed interface EditorError {
    data object BlankName : EditorError
    data object DuplicateName : EditorError
    data class ArchivedName(val id: Long) : EditorError
    data object Failed : EditorError
}

/** What finishing did to the list, for the message shown afterwards. */
enum class CategoryChange { Added, Deleted, Archived }

private const val NAME_KEY = "name"
private const val ICON_KEY = "icon"
private const val COLOR_KEY = "color"

/** Edits the category [categoryId], or creates one of [type] when it is null. */
class CategoryEditorViewModel(
    private val repository: CategoryRepository,
    private val savedState: SavedStateHandle,
    val categoryId: Long?,
    val type: TransactionType,
) : ViewModel() {

    var name by mutableStateOf(savedState[NAME_KEY] ?: "")
        private set
    var icon by mutableStateOf(savedState[ICON_KEY] ?: CategoryIcon.OTHER.key)
        private set
    var color by mutableIntStateOf(savedState[COLOR_KEY] ?: CategoryColor.TEAL.argb)
        private set

    /** The stored name, for the confirmation dialog. */
    var savedName by mutableStateOf("")
        private set
    private var saved: Category? = null

    var change: CategoryChange? = null
        private set

    var isInUse by mutableStateOf(false)
        private set
    var error by mutableStateOf<EditorError?>(null)
        private set
    var isReady by mutableStateOf(categoryId == null)
        private set

    /** True while a write runs, which blocks a second one. */
    var isBusy by mutableStateOf(false)
        private set

    /** True when there is nothing left to do and the screen should close. */
    var isFinished by mutableStateOf(false)
        private set

    /** Whether closing now would lose something the user entered or picked. */
    val hasUnsavedInput: Boolean
        get() {
            val original = saved
            return when {
                !isReady -> false
                original == null ->
                    name.isNotBlank() || icon != CategoryIcon.OTHER.key || color != CategoryColor.TEAL.argb
                else -> name != original.name || icon != original.icon || color != original.color
            }
        }

    init {
        if (categoryId != null) write {
            val category = repository.find(categoryId)
            if (category == null || category.isArchived) {
                isFinished = true
            } else {
                saved = category
                savedName = category.name
                // Keep what the user had typed if the system restarted the app.
                if (NAME_KEY !in savedState) changeName(category.name)
                if (ICON_KEY !in savedState) changeIcon(category.icon)
                if (COLOR_KEY !in savedState) changeColor(category.color)
                isInUse = repository.isInUse(categoryId)
                isReady = true
            }
        }
    }

    fun changeName(value: String) {
        name = value.take(MAX_CATEGORY_NAME_LENGTH)
        savedState[NAME_KEY] = name
        error = null
    }

    fun changeIcon(value: String) {
        icon = value
        savedState[ICON_KEY] = value
    }

    fun changeColor(value: Int) {
        color = value
        savedState[COLOR_KEY] = value
    }

    fun save() {
        if (name.isBlank()) {
            error = EditorError.BlankName
            return
        }
        write {
            if (categoryId == null) {
                repository.add(name, type, icon, color)
                change = CategoryChange.Added
            } else {
                repository.edit(categoryId, name, icon, color)
            }
            isFinished = true
        }
    }

    /** Archives a category that has transactions and deletes one that has none. */
    fun remove() {
        val id = categoryId ?: return
        write {
            change = when (repository.remove(id)) {
                CategoryRemoval.DELETED -> CategoryChange.Deleted
                CategoryRemoval.ARCHIVED -> CategoryChange.Archived
                null -> null
            }
            isFinished = true
        }
    }

    fun restoreArchived(id: Long) = write {
        repository.restore(id)
        isFinished = true
    }

    private fun write(block: suspend () -> Unit) {
        if (isBusy || isFinished) return
        isBusy = true
        error = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: DuplicateCategoryNameException) {
                error = e.archivedId?.let { EditorError.ArchivedName(it) } ?: EditorError.DuplicateName
            } catch (e: Exception) {
                error = EditorError.Failed
            } finally {
                isBusy = false
            }
        }
    }
}
