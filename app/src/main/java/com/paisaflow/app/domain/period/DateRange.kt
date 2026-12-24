package com.paisaflow.app.domain.period

import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Calendar days from [start] up to, but not including, [endExclusive]. */
data class DateRange(val start: LocalDate, val endExclusive: LocalDate) {
    init {
        require(start < endExclusive) { "A date range needs at least one day" }
    }

    /** The last day inside the range, for showing it to the user. */
    val lastDay: LocalDate get() = endExclusive.minusDays(1)

    operator fun contains(date: LocalDate): Boolean = date >= start && date < endExclusive

    /** Days still to come, counting [today]. Zero once the range is over. */
    fun daysLeft(today: LocalDate): Long =
        ChronoUnit.DAYS.between(maxOf(today, start), endExclusive).coerceAtLeast(0)

    companion object {
        fun of(month: YearMonth) = DateRange(month.atDay(1), month.plusMonths(1).atDay(1))

        /** A range the user picks, where both ends count. */
        fun inclusive(first: LocalDate, last: LocalDate) = DateRange(first, last.plusDays(1))
    }
}

/**
 * Today's date where the user is. The app's clock runs in UTC, which in Pakistan is still
 * yesterday until 5 am, so always pass the device's [zone].
 */
fun today(clock: Clock, zone: ZoneId): LocalDate = LocalDate.now(clock.withZone(zone))
