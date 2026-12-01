package com.seuapp.cycletrack.domain.model.contraceptive

import com.seuapp.cycletrack.domain.model.clinical.SymptomFrequency

/**
 * Estatísticas de um período (antes ou durante o uso de um método), construídas apenas a
 * partir de registros já existentes (Symptom). Nunca atribui causalidade — é só contagem.
 */
data class ContraceptivePeriodStats(
    val days: Int,
    val bleedingDays: Int,
    val spottingDays: Int,
    val crampDays: Int,
    val averagePainScore: Double?,
    val topSymptoms: List<SymptomFrequency>,
)

/**
 * Comparativo "antes x durante" (seção 5, linha do tempo comparativa do implante). [before] é
 * nulo quando não há dados suficientes anteriores ao início do método.
 */
data class ContraceptiveComparison(
    val before: ContraceptivePeriodStats?,
    val during: ContraceptivePeriodStats,
)
