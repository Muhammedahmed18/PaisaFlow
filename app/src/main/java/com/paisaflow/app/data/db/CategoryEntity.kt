package com.paisaflow.app.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import com.paisaflow.app.domain.model.TransactionType

@Entity(
    tableName = "categories",
    indices = [
        // Names are unique within a type, ignoring (ASCII) case.
        Index(value = ["type", "name"], unique = true),
        // Target of the transactions foreign key.
        Index(value = ["id", "type"], unique = true),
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
)
