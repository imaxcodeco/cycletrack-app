package com.seuapp.cycletrack.domain.model.clinical

import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveComparison
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEvent
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import java.time.LocalDate

/**
 * Entrada pura do cálculo do relatório clínico: dados já carregados do banco. A lógica
 * ([ClinicalReportCalculator]) não faz I/O, o que a torna totalmente testável.
 */
data class ClinicalReportInput(
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val conditions: List<ClinicalCondition>,
    val irregularCycle: Boolean,
    val medications: List<Medication>,
    /** Todos os ciclos do usuário (usados para dia-do-ciclo e estatística de duração). */
    val cycles: List<Cycle>,
    /** Todos os sintomas do usuário (serão filtrados ao período internamente). */
    val symptoms: List<Symptom>,
    /** Seção 9 (Métodos Contraceptivos) — todos os métodos/eventos do usuário. */
    val contraceptiveMethods: List<ContraceptiveMethod> = emptyList(),
    val contraceptiveEvents: List<ContraceptiveEvent> = emptyList(),
)

/** Dados das seções do relatório para geração de PDF/CSV. */
data class ClinicalReport(
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val conditions: List<ClinicalCondition>,
    val irregularCycle: Boolean,
    val medications: List<Medication>,
    val summary: ClinicalSummary,
    val bleedingPainTimeline: List<TimelineEntry>,
    val topSymptoms: List<SymptomFrequency>,
    val crisisEvents: List<CrisisEvent>,
    val clinicalNotes: List<ClinicalNote>,
    val contraceptiveMethods: List<ContraceptiveMethod> = emptyList(),
    val contraceptiveEvents: List<ContraceptiveEvent> = emptyList(),
    val contraceptiveComparison: ContraceptiveComparison? = null,
)

/**
 * Seção 1 (KPIs). Campos de ciclo/fluxo podem ser nulos quando não há dados suficientes
 * (tratando ciclos irregulares sem inventar médias).
 */
data class ClinicalSummary(
    val cyclesAnalyzed: Int,
    val averageCycleLength: Int?,
    val minCycleLength: Int?,
    val maxCycleLength: Int?,
    val averageFlowDurationDays: Double?,
    val daysWithModerateSeverePain: Int,
    val daysWithAnalgesic: Int,
    /** Número de intervalos concluídos entre inícios reais dentro do período. */
    val observedCycleIntervals: Int,
    /** Disponível como estimativa separada quando não há intervalos observados. */
    val estimatedAverageCycleLength: Int?,
    /** Ciclos cuja duração foi observada em uma sequência completa de sintomas. */
    val flowCyclesObserved: Int,
    /** Ciclos cuja duração registrada foi usada por falta de cobertura suficiente. */
    val flowCyclesRegistered: Int,
    val menstrualFlowLoggedDays: Int,
    val unassignedMenstrualFlowDays: Int,
)

/** Seção 2 (uma linha por dia relevante). */
data class TimelineEntry(
    val date: LocalDate,
    val cycleDay: Int?,
    val flow: String?,
    val painScore: Int?,
    val usedMedication: Boolean,
)

/** Seção 3 (ordenado por nº de dias, desc). */
data class SymptomFrequency(
    val category: String,
    val name: String,
    val days: Int,
)

/** Seção 4 (dias de crise grave). */
data class CrisisEvent(
    val date: LocalDate,
    val painScore: Int?,
    val reasons: List<String>,
    val note: String?,
)

/** Nota de um dia sem crise. Em dias de crise, a nota fica em [CrisisEvent.note]. */
data class ClinicalNote(
    val date: LocalDate,
    val note: String,
)
