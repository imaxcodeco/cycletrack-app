package com.seuapp.cycletrack.domain.model

import java.time.LocalDate
import java.util.UUID

data class Cycle(
    val id: String,
    val userId: String,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val cycleLength: Int,
    val periodLength: Int,
    val lutealPhaseLength: Int = 14,
    val ovulationDate: LocalDate?,
    val fertileWindowStart: LocalDate?,
    val fertileWindowEnd: LocalDate?,
    val isPredicted: Boolean = false,
    val confidenceScore: Float = 0.0f,
    val source: String = SOURCE_MANUAL,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun canCalculate(today: LocalDate = LocalDate.now()): Boolean =
        canCalculate(startDate, cycleLength, lutealPhaseLength, today)

    fun calculatedOvulationDate(today: LocalDate = LocalDate.now()): LocalDate? =
        calculateOvulationDate(startDate, cycleLength, lutealPhaseLength, today)

    internal fun nextPeriodRange(): ClosedRange<LocalDate> {
        val nextStart = startDate.plusDays(cycleLength.toLong())
        return nextStart..nextStart.plusDays((periodLength - 1).toLong())
    }

    companion object {
        const val SOURCE_MANUAL = "manual"
        const val SOURCE_PREDICTED = "predicted"
        const val SOURCE_SERVER = "server"
        const val SOURCE_HEALTH_CONNECT = "health_connect"

        private fun canCalculate(
            startDate: LocalDate,
            cycleLength: Int,
            lutealPhaseLength: Int,
            today: LocalDate,
        ): Boolean = !startDate.isAfter(today) && lutealPhaseLength > 0 && cycleLength > lutealPhaseLength

        private fun calculateOvulationDate(
            startDate: LocalDate,
            cycleLength: Int,
            lutealPhaseLength: Int,
            today: LocalDate,
        ): LocalDate? {
            if (!canCalculate(startDate, cycleLength, lutealPhaseLength, today)) return null
            // Dia 1 = início da menstruação. Ciclo de 28 dias, fase lútea de 14 -> dia 14.
            return startDate.plusDays((cycleLength - lutealPhaseLength - 1).toLong())
        }

        fun createManual(
            userId: String,
            startDate: LocalDate,
            periodLength: Int,
            previousCycleLength: Int? = null,
            notes: String = ""
        ): Cycle {
            val endDate = startDate.plusDays((periodLength - 1).toLong())
            val cycleLength = previousCycleLength ?: 28
            val lutealPhase = 14
            val ovulationDate = calculateOvulationDate(startDate, cycleLength, lutealPhase, LocalDate.now())
            // Janela fértil = 6 dias terminando no dia da ovulação (ASRM, "Optimizing natural
            // fertility: a committee opinion"): 5 dias antes + o próprio dia da ovulação.
            val fertileStart = ovulationDate?.minusDays(5L)
            val fertileEnd = ovulationDate

            return Cycle(
                id = UUID.randomUUID().toString(),
                userId = userId,
                startDate = startDate,
                endDate = endDate,
                cycleLength = cycleLength,
                periodLength = periodLength,
                lutealPhaseLength = lutealPhase,
                ovulationDate = ovulationDate,
                fertileWindowStart = fertileStart,
                fertileWindowEnd = fertileEnd,
                source = SOURCE_MANUAL,
                notes = notes
            )
        }
    }
}
