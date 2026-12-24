package com.paisaflow.app.ui.navigation

import androidx.navigation3.runtime.NavKey
import com.paisaflow.app.domain.model.TransactionType
import kotlinx.serialization.Serializable

/** Screens below a bottom bar destination. */
@Serializable
data object CategoriesKey : NavKey

/** [id] is null for a new category. */
@Serializable
data class CategoryEditorKey(val id: Long?, val type: TransactionType) : NavKey
