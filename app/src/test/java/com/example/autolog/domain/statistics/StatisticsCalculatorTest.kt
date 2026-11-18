
package com.example.autolog.domain.statistics

import org.junit.Assert.*
import org.junit.Test

import java.time.LocalDate

class StatisticsCalculatorTest {

    @Test
    fun currentMonthHasCorrectDates() {

        val period = StatisticsPeriod.currentMonth(
            LocalDate.of(2026, 11, 19)
        )

        assertEquals(
            LocalDate.of(2026, 11, 1),
            period.startDate
        )

        assertEquals(
            LocalDate.of(2026, 11, 30),
            period.endDate
        )
    }

    @Test
    fun currentQuarterHasCorrectDates() {

        val period = StatisticsPeriod.currentQuarter(
            LocalDate.of(2026, 11, 19)
        )

        assertEquals(
            LocalDate.of(2026, 10, 1),
            period.startDate
        )

        assertEquals(
            LocalDate.of(2026, 12, 31),
            period.endDate
        )
    }

    @Test
    fun periodIncludesBothBoundaries() {

        val period = StatisticsPeriod(
            startDate = LocalDate.of(2026, 11, 1),
            endDate = LocalDate.of(2026, 11, 30)
        )

        assertTrue(period.contains("2026-11-01"))
        assertTrue(period.contains("2026-11-15"))
        assertTrue(period.contains("2026-11-30"))

        assertFalse(period.contains("2026-10-31"))
        assertFalse(period.contains("2026-12-01"))
        assertFalse(period.contains("wrong-date"))
    }

    @Test
    fun emptyDataProducesZeroExpenses() {

        val period = StatisticsPeriod.currentYear(
            LocalDate.of(2026, 11, 19)
        )

        val result = StatisticsCalculator.calculate(
            refuelings = emptyList(),
            maintenanceRecords = emptyList(),
            period = period
        )

        assertEquals(0.0, result.totalExpenses, 0.001)
        assertEquals(0, result.refuelingCount)
        assertEquals(0, result.maintenanceCount)

        assertEquals(0L, result.observedDistanceKm)
        assertEquals(0L, result.consumptionDistanceKm)

        assertNull(result.averageConsumption)

        // За год должны присутствовать
        // все 12 месяцев, даже без записей.
        assertEquals(12, result.monthlyExpenses.size)

        assertTrue(result.consumptionPoints.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun endDateCannotBeBeforeStartDate() {

        StatisticsPeriod(
            startDate = LocalDate.of(2026, 12, 1),
            endDate = LocalDate.of(2026, 11, 1)
        )
    }
}
