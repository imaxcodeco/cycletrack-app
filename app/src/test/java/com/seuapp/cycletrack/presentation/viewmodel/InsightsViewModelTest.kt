package com.seuapp.cycletrack.presentation.viewmodel

import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class InsightsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val symptomRepository = mockk<SymptomRepository>()
    private val cycleRepository = mockk<CycleRepository>()
    private val userSession = mockk<UserSession>()
    private val userId = "user_123"
    private val start = LocalDate.of(2026, 1, 1)

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        every { userSession.currentUserId() } returns userId
        coEvery { cycleRepository.getRecentCycles(userId, 6) } returns emptyList()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun symptom(name: String, day: Int) = Symptom(
        id = "${name}_$day",
        userId = userId,
        date = start.plusDays(day.toLong()),
        name = name
    )

    private fun cycles(vararg lengths: Int) = lengths.mapIndexed { index, length ->
        Cycle.createManual(userId, start.minusMonths(index.toLong()), periodLength = 5, previousCycleLength = length)
    }

    @Test
    fun `carrega todo o historico no init e atualiza os registros no refresh`() = runTest(dispatcher) {
        val history = listOf(symptom("Cólicas", 0), symptom("Fadiga", 0), symptom("Cólicas", 4))
        coEvery { symptomRepository.getAllSymptoms(userId) } returns history

        val viewModel = InsightsViewModel(symptomRepository, cycleRepository, userSession)
        assertTrue(viewModel.uiState.value.isLoading)
        val initial = viewModel.uiState.first { !it.isLoading }
        assertTrue(initial.hasData)
        assertEquals(2, initial.loggedDays)
        assertEquals(3, initial.totalSymptoms)
        assertEquals(28, initial.averageCycleLength)
        assertEquals(5, initial.averagePeriodLength)

        coEvery { symptomRepository.getAllSymptoms(userId) } returns history + symptom("Acne", 5)
        viewModel.refresh()
        val updated = viewModel.uiState.first { !it.isLoading }
        assertEquals(3, updated.loggedDays)
        assertEquals(4, updated.totalSymptoms)
    }

    @Test
    fun `erro encerra carregamento e permite nova tentativa`() = runTest(dispatcher) {
        coEvery { symptomRepository.getAllSymptoms(userId) } throws IllegalStateException("Falha de leitura")

        val viewModel = InsightsViewModel(symptomRepository, cycleRepository, userSession)
        val failure = viewModel.uiState.first { !it.isLoading }
        assertEquals("Falha de leitura", failure.error)

        coEvery { symptomRepository.getAllSymptoms(userId) } returns emptyList()
        viewModel.refresh()
        val empty = viewModel.uiState.first { !it.isLoading }
        assertNull(empty.error)
        assertFalse(empty.hasData)
    }

    @Test
    fun `top 5 preserva as chaves e ordena por frequencia decrescente`() {
        val names = listOf("Acne", "Fadiga", "Cólicas", "Náusea", "Dor de cabeça", "Lombar")
        val symptoms = names.flatMapIndexed { index, name ->
            List(index + 1) { day -> symptom(name, day) }
        }

        val state = aggregateInsights(symptoms, emptyList())

        assertEquals(
            listOf("Lombar" to 6, "Dor de cabeça" to 5, "Náusea" to 4, "Cólicas" to 3, "Fadiga" to 2),
            state.topSymptoms
        )
        assertEquals(6, state.maxSymptomCount)
    }

    @Test
    fun `menos de tres ciclos sem sintomas indica dados insuficientes`() {
        val state = aggregateInsights(emptyList(), cycles(28, 30))

        assertFalse(state.hasData)
        assertEquals(CycleRegularity.INSUFFICIENT_DATA, state.cycleRegularity)
    }

    @Test
    fun `desvio maximo de quatro dias e regular e o grafico segue a ordem cronologica`() {
        val recent = cycles(32, 28, 24)
        val state = aggregateInsights(emptyList(), recent)

        assertTrue(state.hasData)
        assertEquals(CycleRegularity.REGULAR, state.cycleRegularity)
        assertEquals(recent.reversed(), state.realCycles)
        assertEquals(28, state.averageCycleLength)
    }

    @Test
    fun `desvio acima de quatro dias usa a media sem truncar e indica irregularidade`() {
        val recent = cycles(24, 30, 31).mapIndexed { index, cycle -> cycle.copy(periodLength = 4 + index * 2) }
        val state = aggregateInsights(emptyList(), recent)

        // Média de 28,33 dias. O desvio do ciclo de 24 dias supera 4.
        assertEquals(CycleRegularity.IRREGULAR, state.cycleRegularity)
        assertEquals(28, state.averageCycleLength)
        assertEquals(6, state.averagePeriodLength)
    }
}
