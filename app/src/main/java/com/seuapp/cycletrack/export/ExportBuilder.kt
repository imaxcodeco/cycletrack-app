package com.seuapp.cycletrack.export

import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.model.UserProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Serializa todos os dados do usuário em JSON para exportação (direito de portabilidade,
 * LGPD Art. 18 / GDPR Art. 20). Usa DTOs com datas em ISO-8601 (String) para que a saída
 * seja estável e legível, e para que a construção seja testável na JVM.
 */
object ExportBuilder {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun build(
        profile: UserProfile?,
        cycles: List<Cycle>,
        symptoms: List<Symptom>,
        exportedAt: String,
    ): String {
        val dto = ExportDto(
            exportedAt = exportedAt,
            profile = profile?.let {
                ProfileDto(
                    email = it.email,
                    displayName = it.displayName,
                    goal = it.goal,
                    dateOfBirth = it.dateOfBirth?.toString(),
                    averageCycleLength = it.averageCycleLength,
                    averagePeriodLength = it.averagePeriodLength,
                    lastPeriodStartDate = it.lastPeriodStartDate?.toString(),
                    heightCm = it.heightCm,
                    weightKg = it.weightKg,
                )
            },
            cycles = cycles.map {
                CycleDto(
                    startDate = it.startDate.toString(),
                    endDate = it.endDate?.toString(),
                    cycleLength = it.cycleLength,
                    periodLength = it.periodLength,
                    ovulationDate = it.ovulationDate?.toString(),
                    fertileWindowStart = it.fertileWindowStart?.toString(),
                    fertileWindowEnd = it.fertileWindowEnd?.toString(),
                )
            },
            symptoms = symptoms.map {
                SymptomDto(
                    date = it.date.toString(),
                    name = it.name,
                    category = it.category,
                    severity = it.severity,
                    notes = it.notes,
                    value = it.value,
                )
            },
        )
        return json.encodeToString(dto)
    }

    @Serializable
    private data class ExportDto(
        val app: String = "CycleTrack",
        val exportedAt: String,
        val profile: ProfileDto?,
        val cycles: List<CycleDto>,
        val symptoms: List<SymptomDto>,
    )

    @Serializable
    private data class ProfileDto(
        val email: String,
        val displayName: String,
        val goal: String,
        val dateOfBirth: String?,
        val averageCycleLength: Int,
        val averagePeriodLength: Int,
        val lastPeriodStartDate: String?,
        val heightCm: Int,
        val weightKg: Float,
    )

    @Serializable
    private data class CycleDto(
        val startDate: String,
        val endDate: String?,
        val cycleLength: Int,
        val periodLength: Int,
        val ovulationDate: String?,
        val fertileWindowStart: String?,
        val fertileWindowEnd: String?,
    )

    @Serializable
    private data class SymptomDto(
        val date: String,
        val name: String,
        val category: String,
        val severity: Int,
        val notes: String,
        val value: Double?,
    )
}
