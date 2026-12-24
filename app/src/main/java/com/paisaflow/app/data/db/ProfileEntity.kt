package com.paisaflow.app.data.db

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** A single row. Until it is written, the opening balance is zero. */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = SINGLE_ID,
    val openingBalancePaisa: Long,
    val updatedAt: Long,
) {
    companion object {
        const val SINGLE_ID = 1
    }
}
