package com.seuapp.cycletrack.domain.model.contraceptive

import com.seuapp.cycletrack.domain.model.clinical.SymptomFrequency
import java.time.LocalDate

/**
 * Estatísticas de um período (antes ou durante o uso de um método), construídas apenas a
 * partir de registros já existentes (Symptom). Nunca atribui causalidade — é só contagem.
 */
data class ContraceptivePeriodStats(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val days: Int,
    val observedDays: Int,
    val bleedingDays: Int?,
    val spottingDays: Int?,
    val crampDays: Int?,
    val averagePainScore: Double?,
    val topSymptoms: List<SymptomFrequency>,
) {
    val bleedingRate: Double? get() = rate(bleedingDays)
    val spottingRate: Double? get() = rate(spottingDays)
    val crampRate: Double? get() = rate(crampDays)

    private fun rate(count: Int?): Double? =
        count?.takeIf { observedDays > 0 }?.let { it.toDouble() / observedDays }
}

/**
 * Comparativo "antes x durante". As duas janelas preservam as datas e a cobertura,
 * mesmo quando não há dias observados.
 */
data class ContraceptiveComparison(
    val before: ContraceptivePeriodStats,
    val during: ContraceptivePeriodStats,
)
