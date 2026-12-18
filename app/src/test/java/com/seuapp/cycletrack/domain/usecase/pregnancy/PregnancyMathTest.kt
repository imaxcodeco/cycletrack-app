package com.seuapp.cycletrack.domain.usecase.pregnancy

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/**
 * Valida PregnancyMath: regra de Naegele (DUM -> DPP), semanas/dias gestacionais derivados
 * das datas (nunca persistidos), e limites de progresso/semanas.
 */
class PregnancyMathTest {

    @Test
    fun `dueDateFromLmp soma 280 dias (regra de Naegele)`() {
        val lmp = LocalDate.of(2026, 1, 1)
        val due = PregnancyMath.dueDateFromLmp(lmp)
        assertEquals(LocalDate.of(2026, 10, 8), due)
    }

    @Test
    fun `lmpFromDueDate e o inverso de dueDateFromLmp`() {
        val due = LocalDate.of(2026, 10, 8)
        val lmp = PregnancyMath.lmpFromDueDate(due)
        assertEquals(LocalDate.of(2026, 1, 1), lmp)
    }

    @Test
    fun `weeksPregnant conta semanas completas desde a DUM`() {
        val start = LocalDate.of(2026, 1, 1)
        assertEquals(0, PregnancyMath.weeksPregnant(start, start))
        assertEquals(1, PregnancyMath.weeksPregnant(start, start.plusDays(7)))
        assertEquals(12, PregnancyMath.weeksPregnant(start, start.plusDays(90)))
    }

    @Test
    fun `weeksPregnant nunca e negativo mesmo com today antes da DUM`() {
        val start = LocalDate.of(2026, 1, 10)
        val today = LocalDate.of(2026, 1, 1)
        assertEquals(0, PregnancyMath.weeksPregnant(start, today))
    }

    @Test
    fun `semanas e dias continuam avancando alem de 42 semanas`() {
        val start = LocalDate.of(2026, 1, 1)
        val today = start.plusWeeks(44).plusDays(3)
        assertEquals(44, PregnancyMath.weeksPregnant(start, today))
        assertEquals(3, PregnancyMath.daysIntoCurrentWeek(start, today))
        assertEquals(45, PregnancyMath.weeksPregnant(start, today.plusDays(4)))
        assertEquals(0, PregnancyMath.daysIntoCurrentWeek(start, today.plusDays(4)))
    }

    @Test
    fun `daysIntoCurrentWeek retorna o resto da divisao por 7`() {
        val start = LocalDate.of(2026, 1, 1)
        assertEquals(0, PregnancyMath.daysIntoCurrentWeek(start, start))
        assertEquals(3, PregnancyMath.daysIntoCurrentWeek(start, start.plusDays(3)))
        assertEquals(0, PregnancyMath.daysIntoCurrentWeek(start, start.plusDays(7)))
    }

    @Test
    fun `progress vai de 0 a 1 ao longo das 280 dias`() {
        val start = LocalDate.of(2026, 1, 1)
        assertEquals(0f, PregnancyMath.progress(start, start), 0.001f)
        assertEquals(0.5f, PregnancyMath.progress(start, start.plusDays(140)), 0.001f)
        assertEquals(1f, PregnancyMath.progress(start, start.plusDays(280)), 0.001f)
    }

    @Test
    fun `progress nao ultrapassa 1 apos a DPP`() {
        val start = LocalDate.of(2026, 1, 1)
        assertEquals(1f, PregnancyMath.progress(start, start.plusDays(400)), 0.001f)
    }
}
