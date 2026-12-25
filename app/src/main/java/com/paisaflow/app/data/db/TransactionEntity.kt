package com.paisaflow.app.data.db

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import com.paisaflow.app.domain.model.TransactionType

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            // Including the type means a transaction can never disagree with its category.
            parentColumns = ["id", "type"],
            childColumns = ["categoryId", "type"],
            onDelete = ForeignKey.RESTRICT,
            onUpdate = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("dateEpochDay"),
        // Covers the foreign key to the category.
        Index("categoryId", "type"),
        Index("categoryId", "dateEpochDay"),
        Index("type", "dateEpochDay"),
        Index("accountId", "dateEpochDay"),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountPaisa: Long,
    val type: TransactionType,
    val categoryId: Long,
    val accountId: Long,
    val dateEpochDay: Long,
    val minuteOfDay: Int?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long,
)
