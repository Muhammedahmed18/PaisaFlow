package com.paisaflow.app.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.paisaflow.app.R
import java.time.LocalDate
import java.time.LocalTime

private const val MILLIS_PER_DAY = 86_400_000L

// The pickers count days at midnight UTC, whatever the phone's zone.
private fun LocalDate.toPickerMillis() = toEpochDay() * MILLIS_PER_DAY

private fun Long.toPickedDate() = LocalDate.ofEpochDay(Math.floorDiv(this, MILLIS_PER_DAY))

@OptIn(ExperimentalMaterial3Api::class)
private fun noLaterThan(latest: LocalDate) = object : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= latest.toPickerMillis()

    override fun isSelectableYear(year: Int) = year <= latest.year
}

/** A calendar that offers no day after [latest]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickDateDialog(
    initial: LocalDate,
    latest: LocalDate,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.toPickerMillis(),
        selectableDates = noLaterThan(latest),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = {
                    state.selectedDateMillis?.let {
                        onPick(it.toPickedDate())
                    }
                    onDismiss()
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    ) {
        // Scrolls where the screen is too short for the whole calendar, as in landscape.
        DatePicker(state, modifier = Modifier.verticalScroll(rememberScrollState()))
    }
}

/** [onPick] gets null when the user removes the time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickTimeDialog(
    initial: LocalTime,
    is24Hour: Boolean,
    onPick: (LocalTime?) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour)
    var typing by rememberSaveable { mutableStateOf(false) }
    // The clock face needs a minimum height. Below it, only typing is offered.
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val tooShort = windowHeight < TimePickerDialogDefaults.MinHeightForTimePicker
    val mode = if (typing || tooShort) TimePickerDisplayMode.Input else TimePickerDisplayMode.Picker
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { TimePickerDialogDefaults.Title(mode) },
        modeToggleButton = if (tooShort) {
            null
        } else {
            { TimePickerDialogDefaults.DisplayModeToggle({ typing = !typing }, mode) }
        },
        // All three answers share one row that wraps. Side by side they push OK off the dialog
        // at large text sizes.
        confirmButton = {
            FlowRow(horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = {
                        onPick(null)
                        onDismiss()
                    },
                ) { Text(stringResource(R.string.time_remove)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                Button(
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        onPick(LocalTime.of(state.hour, state.minute))
                        onDismiss()
                    },
                ) { Text(stringResource(R.string.ok)) }
            }
        },
        dismissButton = null,
    ) {
        if (mode == TimePickerDisplayMode.Picker) TimePicker(state) else TimeInput(state)
    }
}

/** A full screen calendar for the first and last day of a custom range. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeDialog(
    initial: Pair<LocalDate, LocalDate>,
    latest: LocalDate,
    onPick: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initial.first.toPickerMillis(),
        initialSelectedEndDateMillis = initial.second.toPickerMillis(),
        yearRange = DatePickerDefaults.YearRange.first..latest.year,
        selectableDates = noLaterThan(latest),
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.history_custom_dates)) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close))
                        }
                    },
                    actions = {
                        Button(
                            shapes = ButtonDefaults.shapes(),
                            onClick = {
                                state.selectedStartDateMillis?.let { start ->
                                    // One tapped day is a range of that day.
                                    val end = state.selectedEndDateMillis ?: start
                                    onPick(start.toPickedDate(), end.toPickedDate())
                                }
                                onDismiss()
                            },
                            enabled = state.selectedStartDateMillis != null,
                        ) { Text(stringResource(R.string.save)) }
                    },
                )
                val colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                DateRangePicker(
                    state,
                    modifier = Modifier.weight(1f),
                    colors = colors,
                    // The default headline is so large that two dates wrap on most phones.
                    headline = {
                        val start = state.selectedStartDateMillis?.let { formatDate(it.toPickedDate()) }
                        val end = state.selectedEndDateMillis?.let { formatDate(it.toPickedDate()) }
                        Text(
                            "${start ?: "…"} – ${end ?: "…"}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 64.dp, end = 12.dp, bottom = 12.dp),
                        )
                    },
                )
            }
        }
    }
}
