package com.seuapp.cycletrack.domain.usecase.pregnancy

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Cálculos puros de gravidez (sem I/O, testáveis). Nenhum valor aqui é afirmação médica:
 * a regra de Naegele (DUM + 280 dias) é apenas uma estimativa padrão da DPP que a usuária
 * pode editar, e a semana gestacional é derivada só das datas que ela mesma informou.
 */
object PregnancyMath {

    /** Duração gestacional de referência (40 semanas) usada só como estimativa editável. */
    const val GESTATION_DAYS = 280L

    /** DPP estimada pela regra de Naegele a partir da DUM. */
    fun dueDateFromLmp(lmp: LocalDate): LocalDate = lmp.plusDays(GESTATION_DAYS)

    /** DUM estimada a partir de uma DPP informada (ex.: data por ultrassom). */
    fun lmpFromDueDate(dueDate: LocalDate): LocalDate = dueDate.minusDays(GESTATION_DAYS)

    /**
     * Semanas gestacionais completas entre [startDate] (DUM) e [today]. Limitado a 0..42 para
     * não exibir valores sem sentido caso a data informada seja incoerente.
     */
    fun weeksPregnant(startDate: LocalDate, today: LocalDate): Int {
        if (today.isBefore(startDate)) return 0
        return ChronoUnit.WEEKS.between(startDate, today).toInt().coerceIn(0, 42)
    }

    /** Dias dentro da semana atual (0..6), para exibir "12s 3d". */
    fun daysIntoCurrentWeek(startDate: LocalDate, today: LocalDate): Int {
        if (today.isBefore(startDate)) return 0
        return (ChronoUnit.DAYS.between(startDate, today) % 7).toInt().coerceIn(0, 6)
    }

    /**
     * Progresso de 0f..1f ao longo das 40 semanas, para uma barra visual. Limitado a 1f.
     */
    fun progress(startDate: LocalDate, today: LocalDate): Float {
        if (today.isBefore(startDate)) return 0f
        val days = ChronoUnit.DAYS.between(startDate, today).toFloat()
        return (days / GESTATION_DAYS).coerceIn(0f, 1f)
    }
}
