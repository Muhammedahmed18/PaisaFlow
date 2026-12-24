package com.paisaflow.app.ui.transactions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.paisaflow.app.R
import java.time.LocalDate
import java.time.LocalTime

private const val MILLIS_PER_DAY = 86_400_000L

/** A calendar that offers no day after [latest]. */
@Composable
fun PickDateDialog(
    initial: LocalDate,
    latest: LocalDate,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    // The picker counts days at midnight UTC, whatever the phone's zone.
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.toEpochDay() * MILLIS_PER_DAY,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) =
                utcTimeMillis <= latest.toEpochDay() * MILLIS_PER_DAY

            override fun isSelectableYear(year: Int) = year <= latest.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let {
                        onPick(LocalDate.ofEpochDay(Math.floorDiv(it, MILLIS_PER_DAY)))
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
@Composable
fun PickTimeDialog(
    initial: LocalTime,
    is24Hour: Boolean,
    onPick: (LocalTime?) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = {
            TextButton(
                onClick = {
                    onPick(LocalTime.of(state.hour, state.minute))
                    onDismiss()
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onPick(null)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.time_remove)) }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** First and last day of a custom range, each picked from a calendar. */
@Composable
fun DateRangeDialog(
    initial: Pair<LocalDate, LocalDate>,
    latest: LocalDate,
    onPick: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    var from by rememberSaveable { mutableLongStateOf(initial.first.toEpochDay()) }
    var to by rememberSaveable { mutableLongStateOf(initial.second.toEpochDay()) }
    var picking by rememberSaveable { mutableIntStateOf(0) }
    val first = LocalDate.ofEpochDay(from)
    val last = LocalDate.ofEpochDay(to)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.history_custom_dates)) },
        text = {
            Column {
                TextButton(onClick = { picking = 1 }) {
                    Text(stringResource(R.string.history_from, formatDate(first)))
                }
                TextButton(onClick = { picking = 2 }) {
                    Text(stringResource(R.string.history_to, formatDate(last)))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onPick(first, last)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
    if (picking != 0) {
        PickDateDialog(
            initial = if (picking == 1) first else last,
            latest = latest,
            onPick = {
                // Moving one end past the other brings that one along.
                if (picking == 1) {
                    from = it.toEpochDay()
                    to = maxOf(to, from)
                } else {
                    to = it.toEpochDay()
                    from = minOf(from, to)
                }
            },
            onDismiss = { picking = 0 },
        )
    }
}
