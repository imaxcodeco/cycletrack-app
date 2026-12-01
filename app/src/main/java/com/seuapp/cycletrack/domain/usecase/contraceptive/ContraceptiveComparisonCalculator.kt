package com.seuapp.cycletrack.domain.usecase.contraceptive

import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCatalog
import com.seuapp.cycletrack.domain.model.clinical.SymptomFrequency
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveComparison
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptivePeriodStats
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Lógica pura (sem I/O) que compara os registros de sintomas de antes x durante o uso de um
 * método contraceptivo — reaproveita exatamente as mesmas chaves/limiares de
 * [ClinicalCatalog] que [com.seuapp.cycletrack.domain.usecase.clinical.ClinicalReportCalculator]
 * já usa. Só conta o que já foi registrado: nunca atribui causalidade entre o método e os
 * sintomas, e nunca inventa dados para uma janela sem registros.
 */
object ContraceptiveComparisonCalculator {
    private const val DEFAULT_WINDOW_DAYS = 90

    fun build(
        symptoms: List<Symptom>,
        methodStartDate: LocalDate,
        today: LocalDate = LocalDate.now(),
        windowDays: Int = DEFAULT_WINDOW_DAYS,
    ): ContraceptiveComparison {
        val beforeStart = methodStartDate.minusDays(windowDays.toLong())
        val beforeEnd = methodStartDate.minusDays(1)
        val duringStart = methodStartDate
        val duringEnd = minOf(today, methodStartDate.plusDays(windowDays.toLong() - 1))

        val beforeSymptoms = symptoms.filter { !it.date.isBefore(beforeStart) && !it.date.isAfter(beforeEnd) }
        val duringSymptoms = symptoms.filter { !it.date.isBefore(duringStart) && !it.date.isAfter(duringEnd) }

        // "Antes" fica nulo quando não há NENHUM registro no período — não inventa uma
        // estatística vazia como se fosse um dado confiável.
        val before = if (beforeSymptoms.isEmpty()) null else buildStats(beforeSymptoms, beforeStart, beforeEnd)
        val during = buildStats(duringSymptoms, duringStart, duringEnd)

        return ContraceptiveComparison(before, during)
    }

    private fun buildStats(symptoms: List<Symptom>, start: LocalDate, end: LocalDate): ContraceptivePeriodStats {
        val byDate = symptoms.groupBy { it.date }
        val totalDays = (ChronoUnit.DAYS.between(start, end) + 1).toInt().coerceAtLeast(0)

        val bleedingDays = byDate.count { (_, day) ->
            day.any { it.category == ClinicalCatalog.CAT_FLOW && it.name in ClinicalCatalog.BLEEDING_FLOW }
        }
        val spottingDays = byDate.count { (_, day) ->
            day.any { it.category == ClinicalCatalog.CAT_FLOW && it.name == ClinicalCatalog.FLOW_SPOTTING }
        }
        val crampDays = byDate.count { (_, day) ->
            day.any {
                it.category == ClinicalCatalog.CAT_PAIN &&
                    (it.value ?: 0.0) >= ClinicalCatalog.PAIN_RELEVANT.toDouble()
            }
        }
        val painValues = symptoms.filter { it.category == ClinicalCatalog.CAT_PAIN }.mapNotNull { it.value }
        val averagePain = painValues.takeIf { it.isNotEmpty() }?.average()

        val topSymptoms = symptoms
            .filter {
                it.category in ClinicalCatalog.FREQUENCY_CATEGORIES &&
                    it.name.isNotBlank() &&
                    it.name !in ClinicalCatalog.FREQUENCY_EXCLUDED_NAMES
            }
            .groupBy { it.category to it.name }
            .map { (key, list) -> SymptomFrequency(key.first, key.second, list.map { it.date }.distinct().size) }
            .sortedWith(compareByDescending<SymptomFrequency> { it.days }.thenBy { it.name })
            .take(5)

        return ContraceptivePeriodStats(
            days = totalDays,
            bleedingDays = bleedingDays,
            spottingDays = spottingDays,
            crampDays = crampDays,
            averagePainScore = averagePain,
            topSymptoms = topSymptoms,
        )
    }
}
