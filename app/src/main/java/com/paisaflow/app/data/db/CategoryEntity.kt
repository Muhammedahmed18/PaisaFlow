package com.paisaflow.app.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import com.paisaflow.app.domain.model.TransactionType

@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        // Names are unique within a type, ignoring (ASCII) case.
        Index(value = ["type", "name"], unique = true),
        // Target of the transactions foreign key.
        Index(value = ["id", "type"], unique = true),
        Index(value = ["parentId"]),
    ],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val type: TransactionType,
    val icon: String,
    val color: Int,
    val sortOrder: Int,
    val isDefault: Boolean,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    /** Set on a subcategory. Only one level: a parent never has a parent of its own. */
    val parentId: Long? = null,
)
