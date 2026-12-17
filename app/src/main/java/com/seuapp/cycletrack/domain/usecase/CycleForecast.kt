package com.seuapp.cycletrack.domain.usecase

import com.seuapp.cycletrack.domain.model.Cycle

internal const val FORECAST_HISTORY_SIZE = 6

internal fun forecastCycle(recent: List<Cycle>): Cycle? {
    val history = recent.filterNot { it.isPredicted }.take(FORECAST_HISTORY_SIZE)
    val latest = history.firstOrNull() ?: return null
    val cycleLength = history.map { it.cycleLength }.average().toInt().coerceIn(15, 90)
    val periodLength = history.map { it.periodLength }.average().toInt().coerceIn(1, 15)
    return latest.withForecastLength(cycleLength).copy(periodLength = periodLength)
}

internal fun Cycle.withForecastLength(length: Int): Cycle {
    val lutealPhase = lutealPhaseLength.takeIf { it in 7..21 } ?: 14
    val ovulation = startDate.plusDays((length - lutealPhase).coerceAtLeast(1).toLong() - 1)
    return copy(
        cycleLength = length,
        ovulationDate = ovulation,
        fertileWindowStart = maxOf(startDate, ovulation.minusDays(5)),
        fertileWindowEnd = ovulation,
    )
}
