package com.paisaflow.app.domain

import com.paisaflow.app.domain.period.DateRange
import com.paisaflow.app.domain.period.today
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DateRangeTest {
    private fun date(text: String) = LocalDate.parse(text)

    @Test
    fun monthIncludesItsFirstAndLastDayOnly() {
        val december = DateRange.of(YearMonth.of(2026, 12))
        assertTrue(date("2026-12-01") in december)
        assertTrue(date("2026-12-31") in december)
        assertFalse(date("2026-11-30") in december)
        assertFalse(date("2027-01-01") in december)
        assertEquals(date("2027-01-01"), december.endExclusive)
        assertEquals(date("2026-12-31"), december.lastDay)
    }

    @Test
    fun februaryFollowsLeapYears() {
        assertEquals(date("2028-02-29"), DateRange.of(YearMonth.of(2028, 2)).lastDay)
        assertEquals(date("2027-02-28"), DateRange.of(YearMonth.of(2027, 2)).lastDay)
        assertEquals(date("2100-02-28"), DateRange.of(YearMonth.of(2100, 2)).lastDay)
    }

    @Test
    fun pickedRangeCountsBothEnds() {
        val oneDay = DateRange.inclusive(date("2026-12-31"), date("2026-12-31"))
        assertTrue(date("2026-12-31") in oneDay)
        assertFalse(date("2027-01-01") in oneDay)
        assertThrows(IllegalArgumentException::class.java) {
            DateRange.inclusive(date("2026-12-02"), date("2026-12-01"))
        }
    }

    @Test
    fun daysLeftCountsToday() {
        val december = DateRange.of(YearMonth.of(2026, 12))
        assertEquals(8, december.daysLeft(date("2026-12-24")))
        assertEquals(1, december.daysLeft(date("2026-12-31")))
        assertEquals(0, december.daysLeft(date("2027-01-01")))
        assertEquals(31, december.daysLeft(date("2026-11-15")))
    }

    @Test
    fun todayIsTheDateWhereTheUserIs() {
        // 02:00 on 1 January in Karachi, still 31 December in UTC.
        val clock = Clock.fixed(Instant.parse("2026-12-31T21:00:00Z"), ZoneOffset.UTC)
        assertEquals(date("2027-01-01"), today(clock, ZoneId.of("Asia/Karachi")))
        assertEquals(date("2026-12-31"), today(clock, ZoneOffset.UTC))
    }
}
