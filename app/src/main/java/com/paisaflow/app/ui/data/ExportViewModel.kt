package com.paisaflow.app.ui.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** [export] makes the file's text and [write] saves it where the user chose. */
class ExportViewModel(
    private val export: suspend () -> String,
    private val write: suspend (destination: String, text: String) -> Unit,
) : ViewModel() {

    /** The message to show once, as a string resource. */
    var message by mutableStateOf<Int?>(null)
        private set

    fun exportTo(destination: String) {
        viewModelScope.launch {
            message = try {
                write(destination, export())
                R.string.csv_exported
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                R.string.csv_export_failed
            }
        }
    }

    fun messageShown() {
        message = null
    }
}
