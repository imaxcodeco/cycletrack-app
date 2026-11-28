package com.seuapp.cycletrack.domain.model.clinical

import java.time.LocalDate

/**
 * Medicação ou anticoncepcional de uso contínuo. Aparece no cabeçalho do relatório médico.
 */
data class Medication(
    val id: String,
    val userId: String,
    val name: String,
    val dosage: String = "",
    val startDate: LocalDate? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
