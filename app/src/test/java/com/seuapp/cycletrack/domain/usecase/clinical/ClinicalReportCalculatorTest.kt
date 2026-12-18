package com.seuapp.cycletrack.domain.usecase.clinical

import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCatalog
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.domain.model.clinical.ClinicalNote
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReportInput
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodStatus
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Valida o ClinicalReportCalculator num cenário com ciclos irregulares e sintomas
 * condicionais (endometriose).
 */
class ClinicalReportCalculatorTest {

    private val userId = "u1"
    private val periodStart = LocalDate.of(2026, 1, 1)
    private val periodEnd = LocalDate.of(2026, 3, 31)

    private fun symptom(
        date: LocalDate,
        category: String,
        name: String = "",
        value: Double? = null,
        notes: String = "",
        severity: Int = 2,
    ) = Symptom(
        id = "$category-$name-$date",
        userId = userId,
        date = date,
        name = name,
        category = category,
        severity = severity,
        notes = notes,
        value = value,
    )

    private fun cycle(start: LocalDate) =
        Cycle.createManual(userId, start, periodLength = 5, previousCycleLength = 28)

    private fun buildInput(): ClinicalReportInput {
        val cycles = listOf(
            cycle(LocalDate.of(2026, 1, 1)),   // -> gap 40 até o próximo
            cycle(LocalDate.of(2026, 2, 10)),  // -> gap 23 até o próximo
            cycle(LocalDate.of(2026, 3, 5)),
        )
        val symptoms = listOf(
            // Registros parciais de fluxo: C1=3, C2=2, C3=1. Todos têm 5 dias de duração registrada.
            symptom(LocalDate.of(2026, 1, 1), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_MODERATE),
            symptom(LocalDate.of(2026, 1, 2), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_HEAVY),
            symptom(LocalDate.of(2026, 1, 3), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_LIGHT),
            symptom(LocalDate.of(2026, 2, 10), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_MODERATE),
            symptom(LocalDate.of(2026, 2, 11), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_LIGHT),
            symptom(LocalDate.of(2026, 3, 5), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_HEAVY),
            // Dor
            symptom(LocalDate.of(2026, 1, 2), ClinicalCatalog.CAT_PAIN, value = 7.0),
            symptom(LocalDate.of(2026, 1, 3), ClinicalCatalog.CAT_PAIN, value = 9.0),
            symptom(LocalDate.of(2026, 2, 15), ClinicalCatalog.CAT_PAIN, value = 3.0),
            symptom(LocalDate.of(2026, 3, 6), ClinicalCatalog.CAT_PAIN, value = 6.0),
            // Analgésico
            symptom(LocalDate.of(2026, 1, 2), ClinicalCatalog.CAT_MEDICATION_TODAY, "Analgésico"),
            symptom(LocalDate.of(2026, 3, 6), ClinicalCatalog.CAT_MEDICATION_TODAY, "Analgésico"),
            // Impacto na rotina (crise)
            symptom(LocalDate.of(2026, 1, 3), ClinicalCatalog.CAT_ROUTINE_IMPACT, ClinicalCatalog.IMPACT_ER),
            // GI em 3 dias distintos
            symptom(LocalDate.of(2026, 1, 5), ClinicalCatalog.CAT_GASTROINTESTINAL, "Inchaço abdominal severo"),
            symptom(LocalDate.of(2026, 1, 6), ClinicalCatalog.CAT_GASTROINTESTINAL, "Inchaço abdominal severo"),
            symptom(LocalDate.of(2026, 1, 7), ClinicalCatalog.CAT_GASTROINTESTINAL, "Inchaço abdominal severo"),
            // Localização da dor em 2 dias
            symptom(LocalDate.of(2026, 1, 5), ClinicalCatalog.CAT_PAIN_LOCATION, "Pélvica"),
            symptom(LocalDate.of(2026, 1, 6), ClinicalCatalog.CAT_PAIN_LOCATION, "Pélvica"),
            // Nota sem dor severa ou impacto registrado
            symptom(LocalDate.of(2026, 2, 20), ClinicalCatalog.CAT_NOTE, notes = "dor forte à noite"),
            // Fora do período (deve ser ignorado)
            symptom(LocalDate.of(2025, 12, 20), ClinicalCatalog.CAT_PAIN, value = 10.0),
        )
        return ClinicalReportInput(
            periodStart = periodStart,
            periodEnd = periodEnd,
            conditions = listOf(ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS),
            irregularCycle = false,
            medications = emptyList(),
            cycles = cycles,
            symptoms = symptoms,
        )
    }

    @Test
    fun `KPIs tratam ciclos irregulares com media e min-max observados`() {
        val r = ClinicalReportCalculator.build(buildInput())
        assertEquals(3, r.summary.cyclesAnalyzed)
        assertEquals(32, r.summary.averageCycleLength) // (40 + 23) / 2 = 31.5 -> 32
        assertEquals(23, r.summary.minCycleLength)
        assertEquals(40, r.summary.maxCycleLength)
        assertEquals(2, r.summary.observedCycleIntervals)
        assertNull(r.summary.estimatedAverageCycleLength)
        assertEquals(5.0, r.summary.averageFlowDurationDays!!, 0.001)
        assertEquals(0, r.summary.flowCyclesObserved)
        assertEquals(3, r.summary.flowCyclesRegistered)
        assertEquals(6, r.summary.menstrualFlowLoggedDays)
        assertEquals(3, r.summary.daysWithModerateSeverePain) // dor 7, 9, 6
        assertEquals(2, r.summary.daysWithAnalgesic)
    }

    @Test
    fun `fluxo completo observado e duracao registrada de outros ciclos compoem a media`() {
        val first = periodStart.plusDays(2)
        val second = first.plusDays(28)
        val third = second.plusDays(28)
        val symptoms = listOf(
            symptom(periodStart, ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_HEAVY),
            symptom(first, ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_LIGHT),
            symptom(first.plusDays(1), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_MODERATE),
            symptom(first.plusDays(2), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_NONE),
            symptom(second, ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_MODERATE),
        )
        val report = ClinicalReportCalculator.build(
            buildInput().copy(cycles = listOf(cycle(first), cycle(second), cycle(third)), symptoms = symptoms),
        )
        assertEquals(4.0, report.summary.averageFlowDurationDays!!, 0.001) // (2 + 5 + 5)/3
        assertEquals(1, report.summary.flowCyclesObserved)
        assertEquals(2, report.summary.flowCyclesRegistered)
        assertEquals(4, report.summary.menstrualFlowLoggedDays)
        assertEquals(1, report.summary.unassignedMenstrualFlowDays)
    }

    @Test
    fun `fluxo cortado pelos limites do relatorio nao vira duracao completa`() {
        val report = ClinicalReportCalculator.build(
            buildInput().copy(
                periodStart = periodStart.plusDays(1),
                periodEnd = periodStart.plusDays(29),
                cycles = listOf(cycle(periodStart), cycle(periodStart.plusDays(28))),
                symptoms = listOf(
                    symptom(periodStart.plusDays(1), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_LIGHT),
                    symptom(periodStart.plusDays(28), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_LIGHT),
                ),
            ),
        )
        assertNull(report.summary.averageFlowDurationDays)
        assertEquals(0, report.summary.flowCyclesObserved)
        assertEquals(0, report.summary.flowCyclesRegistered)
        assertEquals(2, report.summary.menstrualFlowLoggedDays)
    }

    @Test
    fun `ciclo sem intervalo observado apresenta estimativa identificada separadamente`() {
        val report = ClinicalReportCalculator.build(
            buildInput().copy(cycles = listOf(cycle(periodStart), cycle(periodEnd.plusDays(1)))),
        )
        assertEquals(0, report.summary.observedCycleIntervals)
        assertNull(report.summary.averageCycleLength)
        assertNull(report.summary.minCycleLength)
        assertNull(report.summary.maxCycleLength)
        assertEquals(28, report.summary.estimatedAverageCycleLength)
        val pt = ClinicalReportFormatter.summaryLines(report, AppLocale.PT).toMap().getValue("Duração do ciclo")
        val en = ClinicalReportFormatter.summaryLines(report, AppLocale.EN).toMap().getValue("Cycle length")
        assertTrue(pt.contains("Dados insuficientes para estatística observada"))
        assertTrue(pt.contains("Estimativa média: 28 dias"))
        assertTrue(en.contains("Insufficient data for observed statistics"))
        assertTrue(en.contains("Average estimate: 28 days"))
    }

    @Test
    fun `comparativo usa o metodo iniciado no periodo e respeita limites do relatorio e retirada`() {
        val historicalMethod = ContraceptiveMethod(
            id = "historical", userId = userId, type = ContraceptiveMethodType.IUD_COPPER,
            startDate = periodStart.plusDays(10), endDate = periodEnd.minusDays(3),
            status = ContraceptiveMethodStatus.ENDED,
        )
        val currentMethod = historicalMethod.copy(
            id = "current", startDate = periodEnd.plusMonths(8), endDate = null,
            status = ContraceptiveMethodStatus.ACTIVE,
        )
        val symptoms = listOf(
            symptom(periodStart.minusDays(1), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_LIGHT),
            symptom(periodStart, ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_LIGHT),
            symptom(historicalMethod.startDate, ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_LIGHT),
            symptom(periodEnd, ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_HEAVY),
            symptom(currentMethod.startDate, ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_HEAVY),
        )
        val input = buildInput().copy(contraceptiveMethods = listOf(historicalMethod, currentMethod), symptoms = symptoms)
        val report = ClinicalReportCalculator.build(input, today = currentMethod.startDate.plusDays(1))
        val comparison = report.contraceptiveComparison!!
        assertEquals(periodStart, comparison.before.startDate)
        assertEquals(historicalMethod.startDate.minusDays(1), comparison.before.endDate)
        assertEquals(1, comparison.before.bleedingDays)
        assertEquals(historicalMethod.startDate, comparison.during.startDate)
        assertEquals(historicalMethod.endDate, comparison.during.endDate)
        assertEquals(1, comparison.during.bleedingDays)
        assertNull(ClinicalReportCalculator.build(input.copy(contraceptiveMethods = listOf(currentMethod))).contraceptiveComparison)
        val activeDuringReport = historicalMethod.copy(endDate = null, status = ContraceptiveMethodStatus.ACTIVE)
        val openComparison = ClinicalReportCalculator.build(
            input.copy(contraceptiveMethods = listOf(activeDuringReport)),
            today = currentMethod.startDate.plusDays(1),
        ).contraceptiveComparison!!
        assertEquals(periodEnd, openComparison.during.endDate)
        assertEquals(2, openComparison.during.bleedingDays)
    }

    @Test
    fun `timeline inclui dias de sangramento e dor com dia do ciclo correto`() {
        val r = ClinicalReportCalculator.build(buildInput())
        // 01-01, 01-02, 01-03, 02-10, 02-11, 02-15, 03-05, 03-06
        assertEquals(8, r.bleedingPainTimeline.size)
        assertTrue(r.bleedingPainTimeline.zipWithNext().all { !it.first.date.isAfter(it.second.date) })

        val feb15 = r.bleedingPainTimeline.first { it.date == LocalDate.of(2026, 2, 15) }
        assertEquals(6, feb15.cycleDay) // ciclo começou em 02-10 -> dia 6
        assertEquals(3, feb15.painScore)
        assertNull(feb15.flow)
    }

    @Test
    fun `top sintomas ordenados por numero de dias`() {
        val r = ClinicalReportCalculator.build(buildInput())
        assertEquals("Inchaço abdominal severo", r.topSymptoms[0].name)
        assertEquals(3, r.topSymptoms[0].days)
        assertEquals("Pélvica", r.topSymptoms[1].name)
        assertEquals(2, r.topSymptoms[1].days)
    }

    @Test
    fun `dor severa e pronto-socorro no mesmo dia contam como uma crise e a nota de outro dia fica separada`() {
        val r = ClinicalReportCalculator.build(buildInput())
        val jan3 = r.crisisEvents.single()
        assertEquals(LocalDate.of(2026, 1, 3), jan3.date)
        assertEquals(9, jan3.painScore)
        assertTrue(jan3.reasons.contains(ClinicalCatalog.IMPACT_ER))
        assertNull(jan3.note)
        assertEquals(ClinicalNote(LocalDate.of(2026, 2, 20), "dor forte à noite"), r.clinicalNotes.single())
    }

    @Test
    fun `nota sozinha fica nas notas do periodo sem gerar crise`() {
        val text = "Hoje viajei e dormi melhor"
        val symptoms = listOf(
            symptom(periodStart, ClinicalCatalog.CAT_NOTE, notes = text),
            symptom(periodEnd, ClinicalCatalog.CAT_NOTE, notes = "   "),
            symptom(periodEnd.plusDays(1), ClinicalCatalog.CAT_NOTE, notes = "Fora do período"),
        )
        val r = ClinicalReportCalculator.build(buildInput().copy(symptoms = symptoms))

        assertTrue(r.crisisEvents.isEmpty())
        assertEquals(listOf(ClinicalNote(periodStart, text)), r.clinicalNotes)
    }

    @Test
    fun `dor severa ou impacto de crise preservam a nota apenas na crise`() {
        val symptoms = listOf(
            symptom(periodStart, ClinicalCatalog.CAT_PAIN, value = ClinicalCatalog.PAIN_CRISIS.toDouble()),
            symptom(periodStart, ClinicalCatalog.CAT_NOTE, notes = "Pela manhã"),
            symptom(periodEnd, ClinicalCatalog.CAT_ROUTINE_IMPACT, ClinicalCatalog.IMPACT_MISSED),
            symptom(periodEnd, ClinicalCatalog.CAT_NOTE, notes = "À tarde"),
        )
        val r = ClinicalReportCalculator.build(buildInput().copy(symptoms = symptoms))

        assertEquals(listOf(periodStart, periodEnd), r.crisisEvents.map { it.date })
        assertEquals(listOf("Pela manhã", "À tarde"), r.crisisEvents.map { it.note })
        assertTrue(r.clinicalNotes.isEmpty())
    }

    @Test
    fun `sintomas fora do periodo sao ignorados`() {
        val r = ClinicalReportCalculator.build(buildInput())
        // A dor 10 em 2025-12-20 não deve aparecer em nenhuma seção.
        assertTrue(r.bleedingPainTimeline.none { it.date.year == 2025 })
        assertTrue(r.crisisEvents.none { it.date.year == 2025 })
    }
}
