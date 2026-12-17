package com.seuapp.cycletrack.domain.usecase

import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.reminders.cycleReminderDates
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodRegistrationTest {
    private val start = LocalDate.of(2026, 1, 1)
    private fun cycle(days: Long, length: Int = 28) =
        Cycle.createManual("user", start.plusDays(days), 5, length)

    @Test
    fun insertsBetweenNearestCyclesAndOnlyUpdatesThePreviousNeighbor() {
        val previous = cycle(0, 58).copy(notes = "Existing note")
        val next = cycle(58)
        val latest = cycle(90)
        val plan = planPeriodRegistration("user", start.plusDays(29), listOf(latest, next, previous))

        assertEquals(PeriodRegistration.HISTORICAL, plan.result)
        assertEquals(listOf(29, 29), plan.writes.map { it.cycleLength })
        assertEquals(previous.id, plan.writes.first().id)
        assertEquals(previous.notes, plan.writes.first().notes)
        assertEquals(start.plusDays(29), plan.writes.last().startDate)
    }

    @Test
    fun closesThePreviousCycleWhenAppending() {
        val previous = cycle(0)
        val plan = planPeriodRegistration("user", start.plusDays(30), listOf(previous))

        assertEquals(PeriodRegistration.NEW, plan.result)
        assertEquals(30, plan.writes.first().cycleLength)
        assertEquals(30, plan.writes.last().cycleLength)
    }

    @Test
    fun skipsDuplicateAndNearbyHistoricalDates() {
        val history = listOf(cycle(60), cycle(30), cycle(0))
        val duplicate = planPeriodRegistration("user", start.plusDays(30), history)
        val nearby = planPeriodRegistration("user", start.plusDays(28), history)

        assertEquals(PeriodRegistration.ALREADY_RECORDED, duplicate.result)
        assertEquals(PeriodRegistration.SAME_PERIOD, nearby.result)
        assertTrue(duplicate.writes.isEmpty() && nearby.writes.isEmpty())
    }

    @Test
    fun createsTheFirstCycleWithTheRequestedDate() {
        val plan = planPeriodRegistration("user", start, emptyList())
        assertEquals(PeriodRegistration.FIRST, plan.result)
        assertEquals(start, plan.writes.single().startDate)
    }

    @Test
    fun schedulesFromTheSameAveragedForecastAndCanSuppressReminders() {
        val forecast = checkNotNull(forecastCycle(listOf(cycle(30, 34), cycle(0, 26))))
        val dates = cycleReminderDates(forecast, hidePeriod = false)

        assertEquals(30, forecast.cycleLength)
        assertEquals(forecast.nextPeriodRange().start.minusDays(2), dates.period)
        assertEquals(forecast.fertileWindowStart, dates.fertileWindow)
        assertNull(cycleReminderDates(forecast, hidePeriod = true).period)
        assertNull(cycleReminderDates(null, hidePeriod = false).fertileWindow)
    }
}
