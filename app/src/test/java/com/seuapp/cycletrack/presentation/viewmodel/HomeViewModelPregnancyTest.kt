package com.seuapp.cycletrack.presentation.viewmodel

import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Pregnancy
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import com.seuapp.cycletrack.reminders.CycleReminderManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelPregnancyTest {

    private val dispatcher = StandardTestDispatcher()
    private val cycleRepository = mockk<CycleRepository>()
    private val pregnancyRepository = mockk<PregnancyRepository>()
    private val userSession = mockk<UserSession>()
    private lateinit var viewModel: HomeViewModel

    private val userId = "user_123"
    private val pregnancy = Pregnancy(
        id = "p1",
        userId = userId,
        startDate = LocalDate.of(2026, 1, 1),
        dueDate = LocalDate.of(2026, 10, 8),
    )

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        every { userSession.currentUserId() } returns userId
        coEvery { cycleRepository.getRecentCycles(userId, any()) } returns emptyList()
        coEvery { cycleRepository.getCycleCount(userId) } returns 0
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.createViewModel() {
        viewModel = HomeViewModel(cycleRepository, pregnancyRepository, userSession, mockk<CycleReminderManager>(relaxed = true))
        advanceUntilIdle()
    }

    @Test
    fun `carrega a gravidez ativa mesmo sem ciclos registrados`() = runTest(dispatcher) {
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns pregnancy
        createViewModel()

        assertEquals(pregnancy, viewModel.activePregnancy.value)
    }

    @Test
    fun `sem gravidez ativa expoe null`() = runTest(dispatcher) {
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns null
        createViewModel()

        coVerify { pregnancyRepository.getActivePregnancy(userId) }
        assertNull(viewModel.activePregnancy.value)
    }

    @Test
    fun `refresh limpa a gravidez encerrada`() = runTest(dispatcher) {
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns pregnancy
        createViewModel()
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns null

        viewModel.refreshCurrentCycle()
        advanceUntilIdle()

        assertNull(viewModel.activePregnancy.value)
    }

    // PregnancyDao.getActivePregnancy relança falhas de leitura. O retorno null
    // significa ausência de gravidez ativa e já é coberto pelo teste de encerramento acima.
    @Test
    fun `falha ao atualizar gravidez preserva a ativa e permite recarregar ciclos`() = runTest(dispatcher) {
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns pregnancy
        createViewModel()
        coEvery { pregnancyRepository.getActivePregnancy(userId) } throws IllegalStateException()

        viewModel.refreshCurrentCycle()
        advanceUntilIdle()

        assertEquals(pregnancy, viewModel.activePregnancy.value)
        coVerify(exactly = 2) { cycleRepository.getRecentCycles(userId, any()) }
        assertNull(viewModel.error.value)
    }
}
