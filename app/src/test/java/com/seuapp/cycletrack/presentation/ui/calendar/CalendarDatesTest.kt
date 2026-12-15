package com.seuapp.cycletrack.presentation.ui.calendar

import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.presentation.ui.home.HomeDayKind
import com.seuapp.cycletrack.presentation.ui.home.classifyWeek
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CalendarDatesTest {

    @Test
    fun `primeiro dia do mês ocupa a coluna correta de domingo a sábado`() {
        val mesesDe2025 = listOf(6, 9, 4, 1, 5, 8, 2)
        mesesDe2025.forEachIndexed { coluna, mes ->
            val primeiroDia = LocalDate.of(2025, mes, 1)
            assertEquals(primeiroDia.toString(), coluna, calendarOffset(primeiroDia))
        }
    }

    @Test
    fun `ciclo de 28 dias prevê cinco dias de menstruação na virada do ano`() {
        val cycle = Cycle.createManual(
            userId = "teste",
            startDate = LocalDate.of(2025, 12, 1),
            periodLength = 5,
            previousCycleLength = 28
        )

        val range = cycle.nextPeriodRange()
        assertEquals(LocalDate.of(2025, 12, 29), range.start)
        assertEquals(LocalDate.of(2026, 1, 2), range.endInclusive)

        val days = classifyWeek(LocalDate.of(2025, 12, 31), cycle)
        val expected = (0L..4L).map { LocalDate.of(2025, 12, 29).plusDays(it) }.toSet()
        assertEquals(expected, days.filterValues { it == HomeDayKind.PREDICTED }.keys)
    }

    @Test
    fun `faixa da Home prevê um único dia mesmo sem data de término registrada`() {
        val cycle = Cycle.createManual(
            userId = "teste",
            startDate = LocalDate.of(2025, 12, 1),
            periodLength = 1,
            previousCycleLength = 30
        ).copy(endDate = null)

        val nextStart = LocalDate.of(2025, 12, 31)
        val days = classifyWeek(nextStart, cycle)
        assertEquals(setOf(nextStart), days.filterValues { it == HomeDayKind.PREDICTED }.keys)
    }
}
