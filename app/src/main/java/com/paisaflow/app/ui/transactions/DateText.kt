package com.paisaflow.app.ui.transactions

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** "24 Dec 2026". */
fun formatDate(date: LocalDate): String = DateTimeFormatter.ofPattern("d MMM yyyy").format(date)

/** "Wed, 23 Dec", with the year only when it is not this year's. */
fun formatDayHeading(date: LocalDate, today: LocalDate): String =
    DateTimeFormatter.ofPattern(if (date.year == today.year) "EEE, d MMM" else "EEE, d MMM yyyy")
        .format(date)

/** "1:20 PM", or "13:20" on a phone set to the 24-hour clock. */
fun formatTime(time: LocalTime, is24Hour: Boolean): String =
    DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a").format(time)
