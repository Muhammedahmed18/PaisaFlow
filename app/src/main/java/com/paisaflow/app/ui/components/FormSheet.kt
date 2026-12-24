package com.paisaflow.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import kotlinx.coroutines.launch

/**
 * A form in a bottom sheet, with a close button and title. Closing it while [hasUnsavedInput] is
 * true asks first. It slides away by itself once [isFinished] is true, then calls [onClose].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormSheet(
    title: String,
    hasUnsavedInput: () -> Boolean,
    isFinished: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    // Set once the form may go: it is finished, or the user chose to discard it.
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun mustAsk() = !closing && !isFinished && hasUnsavedInput()

    // Swiping down and tapping outside go through here, so typed input is never lost unasked.
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { target ->
            val refused = target == SheetValue.Hidden && mustAsk()
            if (refused) confirmDiscard = true
            !refused
        },
    )

    /** Slides the sheet away, then leaves. */
    fun leave() {
        closing = true
        scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() }
    }

    fun requestClose() {
        if (mustAsk()) confirmDiscard = true else leave()
    }

    LaunchedEffect(isFinished) { if (isFinished) leave() }

    ModalBottomSheet(
        onDismissRequest = {
            // The back button gets here even when the sheet refused to hide.
            if (mustAsk()) {
                confirmDiscard = true
                scope.launch { sheetState.show() }
            } else {
                onClose()
            }
        },
        sheetState = sheetState,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        KeyboardBackHandler()
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier.heightIn(min = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = ::requestClose) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
            }
            content()
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDiscard = false
                        leave()
                    },
                ) { Text(stringResource(R.string.discard), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(stringResource(R.string.keep_editing))
                }
            },
        )
    }
}
