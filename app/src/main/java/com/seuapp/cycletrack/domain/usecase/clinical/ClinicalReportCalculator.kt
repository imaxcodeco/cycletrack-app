package com.seuapp.cycletrack.domain.usecase.clinical

import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCatalog
import com.seuapp.cycletrack.domain.model.clinical.ClinicalNote
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReportInput
import com.seuapp.cycletrack.domain.model.clinical.ClinicalSummary
import com.seuapp.cycletrack.domain.model.clinical.CrisisEvent
import com.seuapp.cycletrack.domain.model.clinical.SymptomFrequency
import com.seuapp.cycletrack.domain.model.clinical.TimelineEntry
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEvent
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * Lógica pura que transforma os registros do período em um [ClinicalReport] pronto para
 * o gerador de PDF/CSV. Não acessa banco nem rede — recebe os dados já carregados.
 *
 * Trata ciclos irregulares sem distorcer médias: a duração do ciclo é medida pelos
 * intervalos reais entre inícios consecutivos e reportada como média + mínimo/máximo.
 */
object ClinicalReportCalculator {

    fun build(input: ClinicalReportInput): ClinicalReport {
        val start = input.periodStart
        val end = input.periodEnd

        val symptoms = input.symptoms.filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
        val byDate: Map<LocalDate, List<Symptom>> = symptoms.groupBy { it.date }
        val crisisEvents = buildCrisisEvents(byDate)
        val cyclesSortedAsc = input.cycles.sortedBy { it.startDate }
        val (contraceptiveMethods, contraceptiveEvents) = buildContraceptiveSection(input, start, end)

        return ClinicalReport(
            periodStart = start,
            periodEnd = end,
            conditions = input.conditions,
            irregularCycle = input.irregularCycle,
            medications = input.medications,
            summary = buildSummary(input, cyclesSortedAsc, byDate),
            bleedingPainTimeline = buildTimeline(byDate, cyclesSortedAsc),
            topSymptoms = buildTopSymptoms(symptoms),
            crisisEvents = crisisEvents,
            clinicalNotes = buildClinicalNotes(byDate, crisisEvents),
            contraceptiveMethods = contraceptiveMethods,
            contraceptiveEvents = contraceptiveEvents,
            contraceptiveComparison = input.contraceptiveComparison,
        )
    }

    // ---- Seção 9: Métodos Contraceptivos ----

    /**
     * Métodos com alguma sobreposição com o período (iniciados antes do fim do período e
     * ainda ativos, ou encerrados depois do início do período) + eventos dentro do período,
     * ordenados por data. Não atribui causalidade nem infere datas — apenas filtra/ordena
     * o que já foi registrado.
     */
    private fun buildContraceptiveSection(
        input: ClinicalReportInput,
        start: LocalDate,
        end: LocalDate,
    ): Pair<List<ContraceptiveMethod>, List<ContraceptiveEvent>> {
        val methods = input.contraceptiveMethods
            .filter { !it.startDate.isAfter(end) && (it.endDate == null || !it.endDate.isBefore(start)) }
            .sortedBy { it.startDate }
        val events = input.contraceptiveEvents
            .filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
            .sortedBy { it.date }
        return methods to events
    }

    // ---- Seção 1: KPIs ----

    private fun buildSummary(
        input: ClinicalReportInput,
        cyclesSortedAsc: List<Cycle>,
        byDate: Map<LocalDate, List<Symptom>>,
    ): ClinicalSummary {
        val start = input.periodStart
        val end = input.periodEnd
        val cyclesInPeriod = cyclesSortedAsc.filter { it.startDate in start..end }

        // Durações observadas = intervalos reais entre inícios consecutivos cujo início
        // (o ciclo anterior) cai no período. Se não houver, cai no comprimento estimado.
        val observed = cyclesSortedAsc.zipWithNext { a, b ->
            a.startDate to ChronoUnit.DAYS.between(a.startDate, b.startDate).toInt()
        }.filter { (cycleStart, _) -> cycleStart in start..end }.map { it.second }

        val lengths = observed.ifEmpty { cyclesInPeriod.map { it.cycleLength } }
        val avgCycle = lengths.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val minCycle = lengths.minOrNull()
        val maxCycle = lengths.maxOrNull()

        val avgFlow = averageFlowDuration(byDate, cyclesSortedAsc, cyclesInPeriod)

        val painDays = byDate.count { (_, daySymptoms) ->
            maxPain(daySymptoms)?.let { it >= ClinicalCatalog.PAIN_MODERATE } == true
        }
        val analgesicDays = byDate.count { (_, daySymptoms) ->
            daySymptoms.any { it.category == ClinicalCatalog.CAT_MEDICATION_TODAY }
        }

        return ClinicalSummary(
            cyclesAnalyzed = cyclesInPeriod.size,
            averageCycleLength = avgCycle,
            minCycleLength = minCycle,
            maxCycleLength = maxCycle,
            averageFlowDurationDays = avgFlow,
            daysWithModerateSeverePain = painDays,
            daysWithAnalgesic = analgesicDays,
        )
    }

    private fun averageFlowDuration(
        byDate: Map<LocalDate, List<Symptom>>,
        cyclesSortedAsc: List<Cycle>,
        cyclesInPeriod: List<Cycle>,
    ): Double? {
        // Conta dias de menstruação de fato (exclui apenas escape) agrupados por ciclo.
        val menstrualDays = byDate.filterValues { daySymptoms ->
            daySymptoms.any {
                it.category == ClinicalCatalog.CAT_FLOW && it.name in ClinicalCatalog.MENSTRUAL_FLOW
            }
        }.keys

        if (menstrualDays.isNotEmpty()) {
            val perCycle = menstrualDays.groupBy { date -> cycleStartFor(date, cyclesSortedAsc) }
            val counts = perCycle.values.map { it.size }
            if (counts.isNotEmpty()) return counts.average()
        }
        return cyclesInPeriod.map { it.periodLength }.takeIf { it.isNotEmpty() }?.average()
    }

    // ---- Seção 2: matriz de sangramento e dor ----

    private fun buildTimeline(
        byDate: Map<LocalDate, List<Symptom>>,
        cyclesSortedAsc: List<Cycle>,
    ): List<TimelineEntry> {
        return byDate.mapNotNull { (date, daySymptoms) ->
            val flow = strongestFlow(daySymptoms)
            val pain = maxPain(daySymptoms)
            val isBleeding = flow != null && flow in ClinicalCatalog.BLEEDING_FLOW
            val isRelevantPain = pain != null && pain >= ClinicalCatalog.PAIN_RELEVANT
            if (!isBleeding && !isRelevantPain) return@mapNotNull null

            TimelineEntry(
                date = date,
                cycleDay = cycleDayFor(date, cyclesSortedAsc),
                flow = flow,
                painScore = pain,
                usedMedication = daySymptoms.any { it.category == ClinicalCatalog.CAT_MEDICATION_TODAY },
            )
        }.sortedBy { it.date }
    }

    // ---- Seção 3: top 5 sintomas ----

    private fun buildTopSymptoms(symptoms: List<Symptom>): List<SymptomFrequency> {
        return symptoms
            .filter {
                it.category in ClinicalCatalog.FREQUENCY_CATEGORIES &&
                    it.name.isNotBlank() &&
                    it.name !in ClinicalCatalog.FREQUENCY_EXCLUDED_NAMES
            }
            .groupBy { it.category to it.name }
            .map { (key, list) ->
                SymptomFrequency(
                    category = key.first,
                    name = key.second,
                    days = list.map { it.date }.distinct().size,
                )
            }
            .sortedWith(compareByDescending<SymptomFrequency> { it.days }.thenBy { it.name })
            .take(5)
    }

    // ---- Seção 4: crises graves e notas ----

    private fun buildCrisisEvents(byDate: Map<LocalDate, List<Symptom>>): List<CrisisEvent> {
        return byDate.mapNotNull { (date, daySymptoms) ->
            val pain = maxPain(daySymptoms)
            val impacts = daySymptoms
                .filter { it.category == ClinicalCatalog.CAT_ROUTINE_IMPACT }
                .map { it.name }
                .filter { it in ClinicalCatalog.IMPACT_CRISIS }
            val severePain = pain != null && pain >= ClinicalCatalog.PAIN_CRISIS
            if (!severePain && impacts.isEmpty()) return@mapNotNull null

            // `reasons` guarda apenas chaves estáveis (nunca texto pronto para exibição) —
            // a dor severa já está em `painScore`; a formatação localizada ("Dor 9/10" /
            // "Pain 9/10") é responsabilidade da camada de apresentação (ver
            // ClinicalReportFormatter), não do cálculo puro.
            val reasons = buildList {
                if (ClinicalCatalog.IMPACT_ER in impacts) add(ClinicalCatalog.IMPACT_ER)
                if (ClinicalCatalog.IMPACT_MISSED in impacts) add(ClinicalCatalog.IMPACT_MISSED)
            }

            CrisisEvent(date = date, painScore = pain, reasons = reasons, note = dayNote(daySymptoms))
        }.sortedBy { it.date }
    }

    private fun buildClinicalNotes(
        byDate: Map<LocalDate, List<Symptom>>,
        crisisEvents: List<CrisisEvent>,
    ): List<ClinicalNote> {
        val crisisDates = crisisEvents.mapTo(mutableSetOf()) { it.date }
        return byDate.mapNotNull { (date, daySymptoms) ->
            if (date in crisisDates) return@mapNotNull null
            dayNote(daySymptoms)?.let { ClinicalNote(date, it) }
        }.sortedBy { it.date }
    }

    // ---- Helpers ----

    private fun dayNote(daySymptoms: List<Symptom>): String? =
        daySymptoms.firstOrNull { it.notes.isNotBlank() }?.notes

    /** Nota de dor do dia (maior valor de [ClinicalCatalog.CAT_PAIN]), ou null. */
    private fun maxPain(daySymptoms: List<Symptom>): Int? =
        daySymptoms
            .filter { it.category == ClinicalCatalog.CAT_PAIN }
            .mapNotNull { it.value?.roundToInt() }
            .maxOrNull()
            ?.coerceIn(ClinicalCatalog.PAIN_MIN, ClinicalCatalog.PAIN_MAX)

    /** Fluxo mais forte registrado no dia, ou null. */
    private fun strongestFlow(daySymptoms: List<Symptom>): String? {
        val flows = daySymptoms.filter { it.category == ClinicalCatalog.CAT_FLOW }.map { it.name }
        return ClinicalCatalog.FLOW_VALUES.lastOrNull { it in flows && it != ClinicalCatalog.FLOW_NONE }
            ?: flows.firstOrNull()
    }

    /** Início do ciclo que contém [date] (início mais recente <= date), ou null. */
    private fun cycleStartFor(date: LocalDate, cyclesSortedAsc: List<Cycle>): LocalDate? =
        cyclesSortedAsc.lastOrNull { !it.startDate.isAfter(date) }?.startDate

    /** Dia do ciclo (1-indexado) de [date], ou null se nenhum ciclo o contém. */
    private fun cycleDayFor(date: LocalDate, cyclesSortedAsc: List<Cycle>): Int? {
        val cycleStart = cycleStartFor(date, cyclesSortedAsc) ?: return null
        return ChronoUnit.DAYS.between(cycleStart, date).toInt() + 1
    }
}
