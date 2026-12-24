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

@Serializable
data object AccountsKey : NavKey

/** [id] is null for a new account. */
@Serializable
data class AccountEditorKey(val id: Long?) : NavKey

/** [id] is null for a new entry. [isTransfer] says which kind the id belongs to. */
@Serializable
data class TransactionEditorKey(val id: Long?, val isTransfer: Boolean = false) : NavKey

@Serializable
data class TransactionDetailsKey(val id: Long, val isTransfer: Boolean = false) : NavKey

/** [uri] is the file the user picked. */
@Serializable
data class CsvImportKey(val uri: String) : NavKey
