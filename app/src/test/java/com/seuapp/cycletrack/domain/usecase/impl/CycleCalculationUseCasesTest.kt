package com.seuapp.cycletrack.domain.usecase.impl

import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.usecase.CyclePhase
import com.seuapp.cycletrack.domain.usecase.FertileWindow
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CycleCalculationUseCasesTest {
    private val repository = mockk<CycleRepository>()
    private val userId = "u"
    private val cycleDay = CalculateCycleDayUseCaseImpl(repository)
    private val phase = GetCurrentCyclePhaseUseCaseImpl(repository)
    private val ovulation = CalculateOvulationDateUseCaseImpl(repository)
    private val fertileWindow = CalculateFertileWindowUseCaseImpl(repository)

    @Test
    fun `data futura ou ciclo curto nao gera calculos mesmo com previsoes antigas`() = runTest {
        val today = LocalDate.now()
        val validCycle = Cycle.createManual(userId, today.minusDays(2), 5)
        val invalidCycles = listOf(
            validCycle.copy(startDate = today.plusDays(1)),
            validCycle.copy(cycleLength = 10),
            validCycle.copy(cycleLength = validCycle.lutealPhaseLength),
        )
        for (cycle in invalidCycles) {
            coEvery { repository.getLatestCycle(userId) } returns cycle
            assertNull(cycleDay(userId))
            assertEquals(CyclePhase.UNKNOWN, phase(userId))
            assertNull(ovulation(userId))
            assertNull(fertileWindow(userId))
        }
    }

    @Test
    fun `ciclo valido preserva dia fase ovulacao e janela fertil`() = runTest {
        val start = LocalDate.now().minusDays(2)
        coEvery { repository.getLatestCycle(userId) } returns Cycle.createManual(userId, start, 5)
        assertEquals(3, cycleDay(userId))
        assertEquals(CyclePhase.MENSTRUAL, phase(userId))
        assertEquals(start.plusDays(13), ovulation(userId))
        assertEquals(FertileWindow(start.plusDays(8), start.plusDays(13)), fertileWindow(userId))
    }
}
