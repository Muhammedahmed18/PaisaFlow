package com.paisaflow.app.ui.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.files.CsvText
import com.paisaflow.app.data.repository.CsvRepository
import com.paisaflow.app.data.repository.ImportCheck
import com.paisaflow.app.data.repository.ImportSummary
import com.paisaflow.app.domain.csv.CsvFileError
import com.paisaflow.app.domain.csv.CsvTable
import com.paisaflow.app.domain.csv.ImportField
import com.paisaflow.app.domain.csv.ImportMapping
import com.paisaflow.app.domain.csv.withFormats
import com.paisaflow.app.domain.model.Currency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface ImportState {
    data object Reading : ImportState
    data class Failed(val error: CsvFileError) : ImportState

    /** Another app's file, while the user checks what its columns hold. */
    data class Columns(
        val table: CsvTable,
        val mapping: ImportMapping,
        val accounts: List<String>,
    ) : ImportState

    data class Preview(
        val summary: ImportSummary,
        val addDuplicates: Boolean,
        /** True once the user chose to leave the unreadable rows out. */
        val skipBadRows: Boolean = false,
        /** True if the columns can still be changed. */
        val mapped: Boolean = false,
        /** True while the file is being saved. */
        val saving: Boolean = false,
    ) : ImportState

    /** Reading or saving went wrong. Nothing was changed. */
    data object Broken : ImportState
    data object Done : ImportState
}

private val FORMAT_FIELDS =
    listOf(ImportField.DATE, ImportField.AMOUNT, ImportField.MONEY_OUT, ImportField.MONEY_IN)

/** Reads the picked file once, shows what it would do, and imports it when asked. */
class ImportViewModel(
    private val csv: CsvRepository,
    private val currency: suspend () -> Currency,
    private val read: suspend () -> CsvText,
) : ViewModel() {

    var state by mutableStateOf<ImportState>(ImportState.Reading)
        private set

    private var text = ""
    private var job: Job? = null

    /** The column screen as the user left it, for another app's file. */
    private var columns: ImportState.Columns? = null

    init {
        job = launchSafely {
            state = when (val file = read()) {
                is CsvText.Failed -> ImportState.Failed(file.error)
                is CsvText.Read -> {
                    text = file.text
                    preview(addDuplicates = false, skipBadRows = false)
                }
            }
        }
    }

    /** Puts [column] in [field], or leaves the field out when it is null. */
    fun changeColumn(field: ImportField, column: Int?) {
        val current = state as? ImportState.Columns ?: return
        // A column holds one thing only.
        val columns = current.mapping.columns.filterValues { it != column }.toMutableMap()
        if (column == null) {
            columns.remove(field)
        } else {
            columns[field] = column
            // Either one amount column, or money out and money in.
            if (field == ImportField.AMOUNT) {
                columns.remove(ImportField.MONEY_OUT)
                columns.remove(ImportField.MONEY_IN)
            } else if (field == ImportField.MONEY_OUT || field == ImportField.MONEY_IN) {
                columns.remove(ImportField.AMOUNT)
            }
        }
        val changed = current.mapping.copy(columns = columns)
        // New date or amount columns are read afresh. Otherwise the user's answers stay.
        val sameFormats = FORMAT_FIELDS.all { columns[it] == current.mapping.columns[it] }
        state = current.copy(mapping = if (sameFormats) changed else withFormats(current.table, changed))
    }

    /** For the date order, number format, direction and account questions. */
    fun changeMapping(mapping: ImportMapping) {
        val current = state as? ImportState.Columns ?: return
        state = current.copy(mapping = mapping)
    }

    fun confirmColumns() {
        val current = state as? ImportState.Columns ?: return
        if (!current.mapping.isComplete) return
        columns = current
        state = ImportState.Reading
        job?.cancel()
        job = launchSafely { state = preview(addDuplicates = false, skipBadRows = false) }
    }

    /** Back from the preview to the column screen. */
    fun editColumns() {
        val current = state as? ImportState.Preview
        if (current?.saving == true) return
        val before = columns ?: return
        job?.cancel()
        state = before
    }

    fun changeAddDuplicates(add: Boolean) {
        val current = state as? ImportState.Preview ?: return
        redo(current.copy(addDuplicates = add))
    }

    fun changeSkipBadRows(skip: Boolean) {
        val current = state as? ImportState.Preview ?: return
        redo(current.copy(skipBadRows = skip))
    }

    private fun redo(wanted: ImportState.Preview) {
        if (wanted.saving) return
        state = wanted
        job?.cancel()
        job = launchSafely { state = preview(wanted.addDuplicates, wanted.skipBadRows) }
    }

    fun confirm() {
        val current = state as? ImportState.Preview ?: return
        // While the preview is being redone, the one on screen is out of date.
        if (current.saving || job?.isActive == true || !current.summary.hasChanges) return
        state = current.copy(saving = true)
        job = launchSafely {
            val result = csv.import(
                text, currency(), current.addDuplicates, columns?.mapping, current.skipBadRows,
            )
            state = when (result) {
                is ImportCheck.Failed -> ImportState.Failed(result.error)
                is ImportCheck.Columns -> ImportState.Broken
                is ImportCheck.Ready ->
                    if (result.summary.badRows.isEmpty() || current.skipBadRows) {
                        ImportState.Done
                    } else {
                        current.copy(summary = result.summary)
                    }
            }
        }
    }

    private suspend fun preview(addDuplicates: Boolean, skipBadRows: Boolean): ImportState =
        when (
            val result = csv.preview(text, currency(), addDuplicates, columns?.mapping, skipBadRows)
        ) {
            is ImportCheck.Failed -> ImportState.Failed(result.error)
            is ImportCheck.Columns ->
                ImportState.Columns(result.table, result.suggested, result.accounts).also { columns = null }
            is ImportCheck.Ready -> ImportState.Preview(
                result.summary, addDuplicates, skipBadRows, mapped = columns != null,
            )
        }

    private fun launchSafely(block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            state = ImportState.Broken
        }
    }
}
