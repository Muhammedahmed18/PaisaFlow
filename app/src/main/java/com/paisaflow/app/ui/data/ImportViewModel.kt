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
import com.paisaflow.app.domain.model.Currency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface ImportState {
    data object Reading : ImportState
    data class Failed(val error: CsvFileError) : ImportState
    data class Preview(
        val summary: ImportSummary,
        val addDuplicates: Boolean,
        /** True while the file is being saved. */
        val saving: Boolean = false,
    ) : ImportState

    /** Reading or saving went wrong. Nothing was changed. */
    data object Broken : ImportState
    data object Done : ImportState
}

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

    init {
        job = launchSafely {
            state = when (val file = read()) {
                is CsvText.Failed -> ImportState.Failed(file.error)
                is CsvText.Read -> {
                    text = file.text
                    preview(addDuplicates = false)
                }
            }
        }
    }

    fun changeAddDuplicates(add: Boolean) {
        val current = state as? ImportState.Preview ?: return
        if (current.saving) return
        state = current.copy(addDuplicates = add)
        job?.cancel()
        job = launchSafely { state = preview(add) }
    }

    fun confirm() {
        val current = state as? ImportState.Preview ?: return
        // While the preview is being redone, the one on screen is out of date.
        if (current.saving || job?.isActive == true || !current.summary.hasChanges) return
        state = current.copy(saving = true)
        job = launchSafely {
            state = when (val result = csv.import(text, currency(), current.addDuplicates)) {
                is ImportCheck.Failed -> ImportState.Failed(result.error)
                is ImportCheck.Ready ->
                    if (result.summary.badRows.isEmpty()) {
                        ImportState.Done
                    } else {
                        ImportState.Preview(result.summary, current.addDuplicates)
                    }
            }
        }
    }

    private suspend fun preview(addDuplicates: Boolean): ImportState =
        when (val result = csv.preview(text, currency(), addDuplicates)) {
            is ImportCheck.Failed -> ImportState.Failed(result.error)
            is ImportCheck.Ready -> ImportState.Preview(result.summary, addDuplicates)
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
