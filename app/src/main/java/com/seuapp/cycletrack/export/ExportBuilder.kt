package com.seuapp.cycletrack.export

import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.PartnerConnection
import com.seuapp.cycletrack.domain.model.Pregnancy
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.model.UserProfile
import com.seuapp.cycletrack.domain.model.clinical.ClinicalProfile
import com.seuapp.cycletrack.domain.model.clinical.Medication
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEvent
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import java.time.Instant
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
        clinicalProfile: ClinicalProfile? = null,
        medications: List<Medication> = emptyList(),
        pregnancies: List<Pregnancy> = emptyList(),
        contraceptiveMethods: List<ContraceptiveMethod> = emptyList(),
        contraceptiveEvents: List<ContraceptiveEvent> = emptyList(),
        partners: List<PartnerConnection> = emptyList(),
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
                    isPredicted = it.isPredicted,
                    source = it.source,
                    notes = it.notes,
                )
            },
            symptoms = symptoms.map {
                SymptomDto(
                    date = it.date.toString(),
                    name = it.name,
                    category = it.category,
                    severity = it.severity,
                    notes = it.notes,
                    // Achado E05 da auditoria: valor legado não finito (NaN/Infinity) faria
                    // o serializador JSON padrão falhar para a exportação inteira — tratado
                    // como ausente em vez de derrubar o arquivo completo.
                    value = it.value?.takeIf { v -> v.isFinite() },
                )
            },
            clinicalProfile = clinicalProfile?.let {
                ClinicalProfileDto(
                    conditions = it.conditions.map { condition -> condition.key },
                    irregularCycle = it.irregularCycle,
                    updatedAt = Instant.ofEpochMilli(it.updatedAt).toString(),
                )
            },
            medications = medications.map {
                MedicationDto(
                    id = it.id,
                    name = it.name,
                    dosage = it.dosage,
                    startDate = it.startDate?.toString(),
                    createdAt = Instant.ofEpochMilli(it.createdAt).toString(),
                )
            },
            pregnancies = pregnancies.map {
                PregnancyDto(
                    id = it.id,
                    startDate = it.startDate.toString(),
                    dueDate = it.dueDate.toString(),
                    status = it.status.key,
                    createdAt = Instant.ofEpochMilli(it.createdAt).toString(),
                )
            },
            contraceptiveMethods = contraceptiveMethods.map {
                ContraceptiveMethodDto(
                    id = it.id,
                    type = it.type.key,
                    commercialName = it.commercialName,
                    startDate = it.startDate.toString(),
                    endDate = it.endDate?.toString(),
                    status = it.status.key,
                    notes = it.notes,
                    armSide = it.armSide?.key,
                    insertionProfessional = it.insertionProfessional,
                    insertionLocation = it.insertionLocation,
                    expectedRemovalDate = it.expectedRemovalDate?.toString(),
                    dosage = it.dosage,
                    regimen = it.regimen,
                    lastApplicationDate = it.lastApplicationDate?.toString(),
                    intervalDays = it.intervalDays,
                    nextApplicationDate = it.nextApplicationDate?.toString(),
                    createdAt = Instant.ofEpochMilli(it.createdAt).toString(),
                )
            },
            contraceptiveEvents = contraceptiveEvents.map {
                ContraceptiveEventDto(
                    id = it.id,
                    methodId = it.methodId,
                    type = it.type.key,
                    date = it.date.toString(),
                    description = it.description,
                    notes = it.notes,
                    createdAt = Instant.ofEpochMilli(it.createdAt).toString(),
                )
            },
            partners = partners.map {
                PartnerDto(
                    id = it.id,
                    partnerName = it.partnerName,
                    inviteCode = it.inviteCode,
                    status = it.status,
                    shareLevel = it.shareLevel,
                    createdAt = Instant.ofEpochMilli(it.createdAt).toString(),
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
        val contraceptiveEvents: List<ContraceptiveEventDto>,
        val contraceptiveMethods: List<ContraceptiveMethodDto>,
        val pregnancies: List<PregnancyDto>,
        val medications: List<MedicationDto>,
        val clinicalProfile: ClinicalProfileDto?,
        val partners: List<PartnerDto>,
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
        val isPredicted: Boolean,
        val source: String,
        val notes: String,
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

    @Serializable
    private data class ClinicalProfileDto(
        val conditions: List<String>,
        val irregularCycle: Boolean,
        val updatedAt: String,
    )

    @Serializable
    private data class MedicationDto(
        val id: String,
        val name: String,
        val dosage: String,
        val startDate: String?,
        val createdAt: String,
    )

    @Serializable
    private data class PregnancyDto(
        val id: String,
        val startDate: String,
        val dueDate: String,
        val status: String,
        val createdAt: String,
    )

    @Serializable
    private data class ContraceptiveMethodDto(
        val id: String,
        val type: String,
        val commercialName: String,
        val startDate: String,
        val endDate: String?,
        val status: String,
        val notes: String,
        val armSide: String?,
        val insertionProfessional: String,
        val insertionLocation: String,
        val expectedRemovalDate: String?,
        val dosage: String,
        val regimen: String,
        val lastApplicationDate: String?,
        val intervalDays: Int?,
        val nextApplicationDate: String?,
        val createdAt: String,
    )

    @Serializable
    private data class ContraceptiveEventDto(
        val id: String,
        val methodId: String?,
        val type: String,
        val date: String,
        val description: String,
        val notes: String,
        val createdAt: String,
    )

    @Serializable
    private data class PartnerDto(
        val id: String,
        val partnerName: String,
        val inviteCode: String,
        val status: String,
        val shareLevel: String,
        val createdAt: String,
    )
}
