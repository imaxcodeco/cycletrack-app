package com.seuapp.cycletrack.domain.usecase

import com.seuapp.cycletrack.domain.model.Cycle
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class PeriodRegistration { FIRST, NEW, HISTORICAL, ALREADY_RECORDED, SAME_PERIOD }

internal data class PeriodRegistrationPlan(
    val result: PeriodRegistration,
    val writes: List<Cycle> = emptyList(),
)

private const val MIN_NEW_CYCLE_GAP = 10
private const val DEFAULT_PERIOD_LENGTH = 5

internal fun planPeriodRegistration(
    userId: String,
    date: LocalDate,
    history: List<Cycle>,
): PeriodRegistrationPlan {
    val cycles = history.filter { it.userId == userId && !it.isPredicted }.sortedByDescending { it.startDate }
    if (cycles.any { it.startDate == date }) return PeriodRegistrationPlan(PeriodRegistration.ALREADY_RECORDED)

    val previous = cycles.firstOrNull { it.startDate.isBefore(date) }
    val next = cycles.lastOrNull { it.startDate.isAfter(date) }
    val previousLength = previous?.let { ChronoUnit.DAYS.between(it.startDate, date).toInt() }
    val nextLength = next?.let { ChronoUnit.DAYS.between(date, it.startDate).toInt() }
    if ((previousLength != null && previousLength < MIN_NEW_CYCLE_GAP) ||
        (nextLength != null && nextLength < MIN_NEW_CYCLE_GAP)
    ) {
        return PeriodRegistrationPlan(PeriodRegistration.SAME_PERIOD)
    }

    val closedPrevious = previous?.withForecastLength(checkNotNull(previousLength))
        ?.copy(updatedAt = System.currentTimeMillis())
    val baseline = forecastCycle(cycles.map { cycle ->
        if (closedPrevious != null && cycle.id == closedPrevious.id) closedPrevious else cycle
    })
    val newCycle = Cycle.createManual(
        userId = userId,
        startDate = date,
        periodLength = baseline?.periodLength ?: DEFAULT_PERIOD_LENGTH,
    ).let { cycle -> cycle.withForecastLength(nextLength ?: baseline?.cycleLength ?: cycle.cycleLength) }

    val result = when {
        next != null -> PeriodRegistration.HISTORICAL
        previous != null -> PeriodRegistration.NEW
        else -> PeriodRegistration.FIRST
    }
    return PeriodRegistrationPlan(result, listOfNotNull(closedPrevious, newCycle))
}
