package com.paisaflow.app.data.repository

import androidx.room3.withWriteTransaction
import com.paisaflow.app.data.db.CategoryEntity
import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.TransactionType
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A category of the same type already has this name (it may be archived). */
class DuplicateCategoryNameException(val name: String, val archivedId: Long? = null) :
    IllegalArgumentException("A category with this name already exists")

enum class CategoryRemoval { DELETED, ARCHIVED }

class CategoryRepository(
    private val database: PaisaFlowDatabase,
    private val clock: Clock,
) {
    private val dao = database.categoryDao()

    fun observeAll(): Flow<List<Category>> =
        dao.observeAll().map { rows -> rows.map { it.toModel() } }

    fun observeActive(type: TransactionType): Flow<List<Category>> =
        dao.observeActive(type).map { rows -> rows.map { it.toModel() } }

    suspend fun find(id: Long): Category? = dao.findById(id)?.toModel()

    /** Whether any transaction uses it, so [remove] would archive it instead of deleting. */
    suspend fun isInUse(id: Long): Boolean = database.transactionDao().countForCategory(id) > 0

    /** Returns the new category's id. */
    suspend fun add(
        name: String,
        type: TransactionType,
        icon: String,
        color: Int,
        isDefault: Boolean = false,
        /** Makes it a subcategory, which takes this category's colour. */
        parentId: Long? = null,
        /** Names of subcategories to create under it, all or none with it. */
        subcategories: List<String> = emptyList(),
    ): Long {
        val cleanName = cleanName(name)
        return database.withWriteTransaction {
            dao.findByName(type, cleanName)?.let { throw duplicate(it) }
            val parent = parentId?.let { parentFor(it, type) }
            val now = clock.millis()
            val id = dao.insert(
                CategoryEntity(
                    name = cleanName,
                    type = type,
                    icon = icon,
                    color = parent?.color ?: color,
                    parentId = parent?.id,
                    sortOrder = dao.nextSortOrder(type),
                    isDefault = isDefault,
                    isArchived = false,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            subcategories.forEach { add(it, type, icon, color, parentId = id) }
            id
        }
    }

    /**
     * A category's type cannot change. It can move under a main category and back, unless it has
     * subcategories of its own. Returns false if the category does not exist.
     */
    suspend fun edit(
        id: Long,
        name: String,
        icon: String,
        color: Int,
        parentId: Long? = null,
        /** Names of subcategories to create under it, all or none with the change. */
        subcategories: List<String> = emptyList(),
    ): Boolean {
        val cleanName = cleanName(name)
        return database.withWriteTransaction {
            val current = dao.findById(id) ?: return@withWriteTransaction false
            val sameName = dao.findByName(current.type, cleanName)
            if (sameName != null && sameName.id != id) throw duplicate(sameName)
            val children = dao.childrenOf(id)
            val parent = parentId?.let {
                require(it != id && children.isEmpty()) { "Subcategories go one level deep" }
                parentFor(it, current.type)
            }
            val now = clock.millis()
            val newColor = parent?.color ?: color
            dao.update(
                current.copy(
                    name = cleanName,
                    icon = icon,
                    color = newColor,
                    parentId = parent?.id,
                    updatedAt = now,
                ),
            )
            children.filter { it.color != newColor }.forEach {
                dao.update(it.copy(color = newColor, updatedAt = now))
            }
            subcategories.forEach { add(it, current.type, icon, newColor, parentId = id) }
            true
        }
    }

    /** Saves the order the user put one type's categories in. */
    suspend fun reorder(ids: List<Long>) = database.withWriteTransaction {
        val now = clock.millis()
        ids.forEachIndexed { index, id -> dao.setSortOrder(id, index, now) }
    }

    /**
     * Deletes an unused category and archives one that has transactions. Its subcategories stay,
     * as main categories. Null if not found.
     */
    suspend fun remove(id: Long): CategoryRemoval? = database.withWriteTransaction {
        val current = dao.findById(id) ?: return@withWriteTransaction null
        dao.childrenOf(id).forEach {
            dao.update(it.copy(parentId = null, updatedAt = clock.millis()))
        }
        if (database.transactionDao().countForCategory(id) == 0) {
            dao.delete(id)
            CategoryRemoval.DELETED
        } else {
            dao.update(current.copy(isArchived = true, updatedAt = clock.millis()))
            CategoryRemoval.ARCHIVED
        }
    }

    /** Returns false if the category does not exist. */
    suspend fun restore(id: Long): Boolean = database.withWriteTransaction {
        val current = dao.findById(id) ?: return@withWriteTransaction false
        // Back as a main category if the one it was under has been archived since.
        val parentId = current.parentId?.takeIf { dao.findById(it)?.isArchived == false }
        dao.update(current.copy(isArchived = false, parentId = parentId, updatedAt = clock.millis()))
        true
    }

    private suspend fun parentFor(id: Long, type: TransactionType): CategoryEntity {
        val parent = requireNotNull(dao.findById(id)) { "No such category" }
        require(parent.type == type && parent.parentId == null && !parent.isArchived) {
            "Not a main category of this type"
        }
        return parent
    }

    private fun duplicate(existing: CategoryEntity) =
        DuplicateCategoryNameException(existing.name, existing.id.takeIf { existing.isArchived })

    private fun cleanName(name: String): String =
        name.trim().also { require(it.isNotEmpty()) { "Category name is empty" } }
}

private fun CategoryEntity.toModel() = Category(
    id = id,
    name = name,
    type = type,
    icon = icon,
    color = color,
    sortOrder = sortOrder,
    isDefault = isDefault,
    isArchived = isArchived,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
    parentId = parentId,
)
