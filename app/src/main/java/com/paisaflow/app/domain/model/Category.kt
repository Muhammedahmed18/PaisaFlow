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
    /** The category this one is a subcategory of, or null for a main category. */
    val parentId: Long? = null,
)

/** "Food · Restaurant" for a subcategory, and the name alone for a main category. */
fun categoryPath(category: Category, byId: Map<Long, Category>): String {
    val parent = category.parentId?.let(byId::get) ?: return category.name
    return "${parent.name} · ${category.name}"
}
