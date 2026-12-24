package com.paisaflow.app.domain.model

import java.time.Instant

data class Category(
    val id: Long,
    val name: String,
    val type: TransactionType,
    /** Key of an icon bundled with the app. */
    val icon: String,
    /** ARGB colour. */
    val color: Int,
    val sortOrder: Int,
    val isDefault: Boolean,
    val isArchived: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
)
