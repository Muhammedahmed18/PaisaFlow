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
    ): Long {
        val cleanName = cleanName(name)
        return database.withWriteTransaction {
            dao.findByName(type, cleanName)?.let { throw duplicate(it) }
            val now = clock.millis()
            dao.insert(
                CategoryEntity(
                    name = cleanName,
                    type = type,
                    icon = icon,
                    color = color,
                    sortOrder = dao.nextSortOrder(type),
                    isDefault = isDefault,
                    isArchived = false,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
    }

    /** A category's type cannot change. Returns false if the category does not exist. */
    suspend fun edit(id: Long, name: String, icon: String, color: Int): Boolean {
        val cleanName = cleanName(name)
        return database.withWriteTransaction {
            val current = dao.findById(id) ?: return@withWriteTransaction false
            val sameName = dao.findByName(current.type, cleanName)
            if (sameName != null && sameName.id != id) throw duplicate(sameName)
            dao.update(
                current.copy(name = cleanName, icon = icon, color = color, updatedAt = clock.millis()),
            )
            true
        }
    }

    /** Saves the order the user put one type's categories in. */
    suspend fun reorder(ids: List<Long>) = database.withWriteTransaction {
        val now = clock.millis()
        ids.forEachIndexed { index, id -> dao.setSortOrder(id, index, now) }
    }

    /** Deletes an unused category and archives one that has transactions. Null if not found. */
    suspend fun remove(id: Long): CategoryRemoval? = database.withWriteTransaction {
        val current = dao.findById(id) ?: return@withWriteTransaction null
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
        dao.update(current.copy(isArchived = false, updatedAt = clock.millis()))
        true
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
)
