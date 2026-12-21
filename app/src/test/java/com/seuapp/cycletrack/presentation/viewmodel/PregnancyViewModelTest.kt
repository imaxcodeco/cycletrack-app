package com.seuapp.cycletrack.presentation.viewmodel

import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Pregnancy
import com.seuapp.cycletrack.domain.model.PregnancyStatus
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import com.seuapp.cycletrack.reminders.CycleReminderManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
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

/**
 * Valida o PregnancyViewModel: carregar gravidez ativa, iniciar uma nova, atualizar datas
 * da ativa, e encerrar (status neutro ENDED, sem distinguir motivo).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PregnancyViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val pregnancyRepository = mockk<PregnancyRepository>(relaxed = true)
    private val userSession = mockk<UserSession>()
    private lateinit var viewModel: PregnancyViewModel

    private val userId = "user_123"
    private val start = LocalDate.of(2026, 1, 1)
    private val due = LocalDate.of(2026, 10, 8)

    private fun pregnancy(
        id: String = "p1",
        startDate: LocalDate = start,
        dueDate: LocalDate = due,
        status: PregnancyStatus = PregnancyStatus.ACTIVE,
    ) = Pregnancy(id = id, userId = userId, startDate = startDate, dueDate = dueDate, status = status)

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        every { userSession.currentUserId() } returns userId
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Cria o ViewModel (dispara load() no init) e deixa a coroutine de carregamento terminar. */
    private fun TestScope.createViewModel() {
        viewModel = PregnancyViewModel(pregnancyRepository, userSession, mockk<CycleReminderManager>(relaxed = true))
        advanceUntilIdle()
    }

    @Test
    fun `sem gravidez ativa expoe null`() = runTest(dispatcher) {
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns null
        createViewModel()

        assertNull(viewModel.activePregnancy.value)
    }

    @Test
    fun `carrega a gravidez ativa existente`() = runTest(dispatcher) {
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns pregnancy()
        createViewModel()

        assertEquals(start, viewModel.activePregnancy.value?.startDate)
        assertEquals(due, viewModel.activePregnancy.value?.dueDate)
    }

    @Test
    fun `startPregnancy salva com o usuario atual e status ativo`() = runTest(dispatcher) {
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns null
        createViewModel()

        val slot = slot<Pregnancy>()
        coEvery { pregnancyRepository.startPregnancy(capture(slot)) } returns Unit

        viewModel.startPregnancy(start, due)
        advanceUntilIdle()

        assertEquals(userId, slot.captured.userId)
        assertEquals(start, slot.captured.startDate)
        assertEquals(due, slot.captured.dueDate)
        assertEquals(PregnancyStatus.ACTIVE, slot.captured.status)
    }

    @Test
    fun `toque duplo em startPregnancy so grava uma vez`() = runTest(dispatcher) {
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns null
        createViewModel()

        viewModel.startPregnancy(start, due)
        viewModel.startPregnancy(start, due)
        advanceUntilIdle()

        coVerify(exactly = 1) { pregnancyRepository.startPregnancy(any()) }
    }

    @Test
    fun `updateDates reaproveita o id da gravidez ativa`() = runTest(dispatcher) {
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns pregnancy(id = "p1")
        createViewModel()

        val slot = slot<Pregnancy>()
        coEvery { pregnancyRepository.upsertPregnancy(capture(slot)) } returns Unit

        val newDue = due.plusDays(5)
        viewModel.updateDates(start, newDue)
        advanceUntilIdle()

        assertEquals("p1", slot.captured.id)
        assertEquals(newDue, slot.captured.dueDate)
    }

    @Test
    fun `endPregnancy encerra todas as gravidezes ativas sem apagar o registro`() = runTest(dispatcher) {
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns pregnancy(id = "p1")
        createViewModel()

        viewModel.endPregnancy()
        advanceUntilIdle()

        coVerify(exactly = 1) { pregnancyRepository.endActivePregnancy(userId) }
        coVerify(exactly = 0) { pregnancyRepository.deletePregnancy(any(), any()) }
    }

    @Test
    fun `endPregnancy sem gravidez ativa nao chama o repositorio`() = runTest(dispatcher) {
        coEvery { pregnancyRepository.getActivePregnancy(userId) } returns null
        createViewModel()

        viewModel.endPregnancy()
        advanceUntilIdle()

        coVerify(exactly = 0) { pregnancyRepository.endActivePregnancy(any()) }
    }
}
