package com.paisaflow.app.domain

import com.paisaflow.app.domain.calculation.TransactionFilter
import com.paisaflow.app.domain.calculation.filterTransactions
import com.paisaflow.app.domain.model.Transaction
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import com.paisaflow.app.domain.model.TransactionType.INCOME
import com.paisaflow.app.domain.period.DateRange
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionFilterTest {
    private fun entry(id: Long, type: TransactionType, category: Long, date: String, note: String?) =
        Transaction(id, 100, type, category, LocalDate.parse(date), null, note, Instant.EPOCH, Instant.EPOCH)

    private val names = mapOf(1L to "Food", 2L to "Transport", 3L to "Salary")
    private val ledger = listOf(
        entry(1, EXPENSE, 1, "2026-12-01", "Lunch"),
        entry(2, EXPENSE, 2, "2026-11-30", "Ride to the food court"),
        entry(3, INCOME, 3, "2026-12-31", null),
        entry(4, EXPENSE, 1, "2027-01-01", null),
    )

    private fun ids(filter: TransactionFilter) = filterTransactions(ledger, names, filter).map { it.id }

    @Test
    fun noFilterKeepsEverythingInOrder() = assertEquals(listOf(1L, 2L, 3L, 4L), ids(TransactionFilter()))

    @Test
    fun searchLooksAtNotesAndCategoryNamesIgnoringCase() {
        assertEquals(listOf(1L, 2L, 4L), ids(TransactionFilter(query = " FOOD ")))
        assertEquals(listOf(1L), ids(TransactionFilter(query = "lunch")))
        assertEquals(emptyList<Long>(), ids(TransactionFilter(query = "rent")))
    }

    @Test
    fun aMonthIncludesItsFirstAndLastDayOnly() = assertEquals(
        listOf(1L, 3L),
        ids(TransactionFilter(range = DateRange.of(YearMonth.of(2026, 12)))),
    )

    @Test
    fun partsNarrowTogether() {
        val december = DateRange.of(YearMonth.of(2026, 12))
        assertEquals(listOf(1L), ids(TransactionFilter("", EXPENSE, range = december)))
        assertEquals(listOf(4L), ids(TransactionFilter("", EXPENSE, 1, DateRange.of(YearMonth.of(2027, 1)))))
        assertEquals(emptyList<Long>(), ids(TransactionFilter("", INCOME, 1)))
    }
}
