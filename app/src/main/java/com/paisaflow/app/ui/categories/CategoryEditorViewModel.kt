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
import com.paisaflow.app.domain.csv.nameKey
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.CategoryColor
import com.paisaflow.app.domain.model.CategoryIcon
import com.paisaflow.app.domain.model.MAX_CATEGORY_NAME_LENGTH
import com.paisaflow.app.domain.model.TransactionType
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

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
private const val PARENT_KEY = "parent"
private const val SUBCATEGORIES_KEY = "subcategories"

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

    /** The main category this one goes under, or null. */
    var parentId by mutableStateOf<Long?>(savedState[PARENT_KEY])
        private set

    /** The categories it can go under. Empty when it has subcategories of its own. */
    var parents by mutableStateOf<List<Category>>(emptyList())
        private set
    var hasSubcategories by mutableStateOf(false)
        private set

    /** The subcategories it already has. */
    var subcategories by mutableStateOf<List<Category>>(emptyList())
        private set

    /** Names typed for new ones, which are created when the form is saved. */
    var newSubcategories by mutableStateOf<List<String>>(
        savedState.get<ArrayList<String>>(SUBCATEGORIES_KEY).orEmpty(),
    )
        private set
    private var allOfType: List<Category> = emptyList()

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
                newSubcategories.isNotEmpty() -> true
                original == null -> name.isNotBlank() || parentId != null ||
                    icon != CategoryIcon.OTHER.key || color != CategoryColor.TEAL.argb
                else -> name != original.name || icon != original.icon || color != original.color ||
                    parentId != original.parentId
            }
        }

    init {
        viewModelScope.launch {
            repository.observeAll()
                .catch { }
                .collect { all ->
                    allOfType = all.filter { it.type == type }
                    subcategories = allOfType.filter {
                        categoryId != null && it.parentId == categoryId && !it.isArchived
                    }
                    hasSubcategories = all.any { it.parentId == categoryId && categoryId != null }
                    parents = if (hasSubcategories) {
                        emptyList()
                    } else {
                        all.filter {
                            it.type == type && it.parentId == null && !it.isArchived && it.id != categoryId
                        }
                    }
                }
        }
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
                if (PARENT_KEY !in savedState) changeParent(category.parentId)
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

    fun changeParent(value: Long?) {
        parentId = value
        savedState[PARENT_KEY] = value
    }

    /** Keeps [name] to be created on save. Returns why it can't be, or null when it was kept. */
    fun addSubcategory(name: String): EditorError? {
        val clean = name.trim().take(MAX_CATEGORY_NAME_LENGTH).trim()
        if (clean.isEmpty()) return EditorError.BlankName
        // Names are unique within a type, the ones waiting to be saved included.
        val taken = allOfType.filter { it.id != categoryId }.map { it.name } +
            newSubcategories + this.name.trim()
        if (taken.any { nameKey(it) == nameKey(clean) }) return EditorError.DuplicateName
        keepSubcategories(newSubcategories + clean)
        return null
    }

    fun removeNewSubcategory(name: String) = keepSubcategories(newSubcategories - name)

    private fun keepSubcategories(names: List<String>) {
        newSubcategories = names
        savedState[SUBCATEGORIES_KEY] = ArrayList(names)
        error = null
    }

    fun save() {
        if (name.isBlank()) {
            error = EditorError.BlankName
            return
        }
        write {
            if (categoryId == null) {
                repository.add(
                    name, type, icon, color,
                    parentId = parentId,
                    subcategories = newSubcategories.takeIf { parentId == null }.orEmpty(),
                )
                change = CategoryChange.Added
            } else {
                repository.edit(
                    categoryId, name, icon, color, parentId,
                    subcategories = newSubcategories.takeIf { parentId == null }.orEmpty(),
                )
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
