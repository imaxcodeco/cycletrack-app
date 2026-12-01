package com.seuapp.cycletrack.domain.usecase.contraceptive

import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

/**
 * Valida o ContraceptiveComparisonCalculator: janelas antes/durante, ausência de dados
 * "antes", e sintomas fora da janela (devem ser ignorados).
 */
class ContraceptiveComparisonCalculatorTest {

    private val userId = "u1"
    private val methodStart = LocalDate.of(2026, 3, 1)

    private fun symptom(date: LocalDate, category: String, name: String = "", value: Double? = null) = Symptom(
        id = "$category-$name-$date",
        userId = userId,
        date = date,
        name = name,
        category = category,
        value = value,
    )

    @Test
    fun `before e during contam dias de sangramento e colica separadamente`() {
        val symptoms = listOf(
            // Antes (fevereiro)
            symptom(LocalDate.of(2026, 2, 10), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_HEAVY),
            symptom(LocalDate.of(2026, 2, 11), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_SPOTTING),
            symptom(LocalDate.of(2026, 2, 12), ClinicalCatalog.CAT_PAIN, value = 8.0),
            // Durante (a partir de 1/3)
            symptom(LocalDate.of(2026, 3, 1), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_MODERATE),
            symptom(LocalDate.of(2026, 3, 2), ClinicalCatalog.CAT_PAIN, value = 2.0),
        )

        val result = ContraceptiveComparisonCalculator.build(
            symptoms = symptoms,
            methodStartDate = methodStart,
            today = LocalDate.of(2026, 3, 10),
        )

        assertNotNull(result.before)
        // BLEEDING_FLOW inclui FLOW_SPOTTING, então os 2 dias (heavy + spotting) contam como
        // sangramento; spottingDays conta separadamente só o dia de escape.
        assertEquals(2, result.before!!.bleedingDays)
        assertEquals(1, result.before!!.spottingDays)
        assertEquals(8.0, result.before!!.averagePainScore!!, 0.001)

        assertEquals(1, result.during.bleedingDays)
        assertEquals(0, result.during.spottingDays)
        assertEquals(2.0, result.during.averagePainScore!!, 0.001)
    }

    @Test
    fun `before fica nulo quando nao ha nenhum registro antes do metodo`() {
        val symptoms = listOf(
            symptom(LocalDate.of(2026, 3, 5), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_LIGHT),
        )

        val result = ContraceptiveComparisonCalculator.build(
            symptoms = symptoms,
            methodStartDate = methodStart,
            today = LocalDate.of(2026, 3, 10),
        )

        assertNull(result.before)
        assertEquals(1, result.during.bleedingDays)
    }

    @Test
    fun `sintomas fora da janela de 90 dias sao ignorados`() {
        val symptoms = listOf(
            // Muito antes da janela "antes" (mais de 90 dias antes do início do método)
            symptom(LocalDate.of(2025, 10, 1), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_HEAVY),
            // Dentro da janela "antes"
            symptom(LocalDate.of(2026, 2, 20), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_HEAVY),
        )

        val result = ContraceptiveComparisonCalculator.build(
            symptoms = symptoms,
            methodStartDate = methodStart,
            today = LocalDate.of(2026, 3, 10),
            windowDays = 30,
        )

        assertNotNull(result.before)
        assertEquals(1, result.before!!.bleedingDays)
    }

    @Test
    fun `during nunca ultrapassa a data de hoje`() {
        val symptoms = listOf(
            symptom(LocalDate.of(2026, 3, 2), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_MODERATE),
            // Depois de "hoje" -- não deve contar.
            symptom(LocalDate.of(2026, 3, 20), ClinicalCatalog.CAT_FLOW, ClinicalCatalog.FLOW_MODERATE),
        )

        val result = ContraceptiveComparisonCalculator.build(
            symptoms = symptoms,
            methodStartDate = methodStart,
            today = LocalDate.of(2026, 3, 5),
        )

        assertEquals(1, result.during.bleedingDays)
    }
}
