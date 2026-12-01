package com.seuapp.cycletrack.presentation.viewmodel

import com.seuapp.cycletrack.billing.BillingManager
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEvent
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEventType
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodStatus
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodType
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import com.seuapp.cycletrack.reminders.ContraceptiveReminderManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * Valida o ContraceptiveViewModel: primeiro cadastro (evento START), troca de método
 * (encerra o anterior + evento SWITCH), encerramento manual, registro de evento com
 * recálculo de próxima aplicação (injetável), e alternância de evento rápido do Registro
 * Diário (toggleQuickEvent).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ContraceptiveViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val contraceptiveRepository = mockk<ContraceptiveRepository>(relaxed = true)
    private val symptomRepository = mockk<SymptomRepository>(relaxed = true)
    private val userSession = mockk<UserSession>()
    private val reminderManager = mockk<ContraceptiveReminderManager>(relaxed = true)
    private val billingManager = mockk<BillingManager>()
    private lateinit var viewModel: ContraceptiveViewModel

    private val userId = "user_123"
    private val start = LocalDate.of(2026, 1, 1)

    private fun method(
        id: String = "m1",
        type: ContraceptiveMethodType = ContraceptiveMethodType.IMPLANT,
        startDate: LocalDate = start,
        status: ContraceptiveMethodStatus = ContraceptiveMethodStatus.ACTIVE,
        intervalDays: Int? = null,
        lastApplicationDate: LocalDate? = null,
    ) = ContraceptiveMethod(
        id = id,
        userId = userId,
        type = type,
        startDate = startDate,
        status = status,
        intervalDays = intervalDays,
        lastApplicationDate = lastApplicationDate,
    )

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        every { userSession.currentUserId() } returns userId
        every { billingManager.isPro } returns MutableStateFlow(false)
        coEvery { contraceptiveRepository.getMethods(userId) } returns emptyList()
        coEvery { contraceptiveRepository.getEvents(userId) } returns emptyList()
        coEvery { symptomRepository.getAllSymptoms(userId) } returns emptyList()
        viewModel = ContraceptiveViewModel(
            contraceptiveRepository,
            symptomRepository,
            userSession,
            reminderManager,
            billingManager,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `primeiro cadastro - registra evento START e nao encerra nenhum metodo anterior`() = runTest(dispatcher) {
        advanceUntilIdle() // load() inicial, sem método ativo

        val newMethod = method()
        val savedEvent = slot<ContraceptiveEvent>()
        coEvery { contraceptiveRepository.upsertEvent(capture(savedEvent)) } returns Unit

        viewModel.switchMethod(newMethod)
        advanceUntilIdle()

        assertEquals(ContraceptiveEventType.START, savedEvent.captured.type)
        coVerify(exactly = 1) { contraceptiveRepository.upsertMethod(any()) }
    }

    @Test
    fun `trocar metodo - encerra o anterior na data de inicio do novo e registra SWITCH`() = runTest(dispatcher) {
        val previous = method(id = "previous", startDate = start)
        coEvery { contraceptiveRepository.getMethods(userId) } returns listOf(previous)
        viewModel.load()
        advanceUntilIdle()

        val newStart = start.plusDays(90)
        val newMethod = method(id = "new", startDate = newStart)
        val savedMethods = mutableListOf<ContraceptiveMethod>()
        coEvery { contraceptiveRepository.upsertMethod(capture(savedMethods)) } returns Unit
        val savedEvent = slot<ContraceptiveEvent>()
        coEvery { contraceptiveRepository.upsertEvent(capture(savedEvent)) } returns Unit

        viewModel.switchMethod(newMethod)
        advanceUntilIdle()

        assertEquals(ContraceptiveEventType.SWITCH, savedEvent.captured.type)
        val endedPrevious = savedMethods.first { it.id == previous.id }
        assertEquals(ContraceptiveMethodStatus.ENDED, endedPrevious.status)
        assertEquals(newStart, endedPrevious.endDate)
    }

    @Test
    fun `endMethod - marca status ENDED com a data informada`() = runTest(dispatcher) {
        val active = method()
        coEvery { contraceptiveRepository.getMethods(userId) } returns listOf(active)
        viewModel.load()
        advanceUntilIdle()

        val savedMethod = slot<ContraceptiveMethod>()
        coEvery { contraceptiveRepository.upsertMethod(capture(savedMethod)) } returns Unit
        val endDate = start.plusDays(10)

        viewModel.endMethod(active, endDate)
        advanceUntilIdle()

        assertEquals(ContraceptiveMethodStatus.ENDED, savedMethod.captured.status)
        assertEquals(endDate, savedMethod.captured.endDate)
    }

    @Test
    fun `addEvent de injecao recalcula a proxima aplicacao a partir do intervalo informado`() = runTest(dispatcher) {
        val injectable = method(
            id = "inj",
            type = ContraceptiveMethodType.INJECTABLE_QUARTERLY,
            intervalDays = 90,
        )
        coEvery { contraceptiveRepository.getMethods(userId) } returns listOf(injectable)
        viewModel.load()
        advanceUntilIdle()

        val applicationDate = start.plusDays(90)
        val savedMethod = slot<ContraceptiveMethod>()
        coEvery { contraceptiveRepository.upsertMethod(capture(savedMethod)) } returns Unit

        viewModel.addEvent(
            ContraceptiveEvent(
                id = "ev1",
                userId = userId,
                methodId = injectable.id,
                type = ContraceptiveEventType.INJECTION,
                date = applicationDate,
            ),
        )
        advanceUntilIdle()

        assertEquals(applicationDate, savedMethod.captured.lastApplicationDate)
        assertEquals(applicationDate.plusDays(90), savedMethod.captured.nextApplicationDate)
    }

    @Test
    fun `sem metodo registrado - activeMethod fica nulo e comparison fica nulo`() = runTest(dispatcher) {
        advanceUntilIdle()

        assertNull(viewModel.activeMethod.value)
        assertNull(viewModel.comparison.value)
    }

    @Test
    fun `toggleQuickEvent - registra e depois remove o mesmo evento do dia`() = runTest(dispatcher) {
        val active = method(type = ContraceptiveMethodType.PILL_COMBINED)
        coEvery { contraceptiveRepository.getMethods(userId) } returns listOf(active)
        viewModel.load()
        advanceUntilIdle()

        val date = LocalDate.of(2026, 2, 1)
        coEvery { contraceptiveRepository.upsertEvent(any()) } returns Unit
        coEvery { contraceptiveRepository.deleteEvent(any()) } returns Unit

        viewModel.toggleQuickEvent(ContraceptiveEventType.PILL_TAKEN, date)
        advanceUntilIdle()
        assertTrue(viewModel.isQuickEventLogged(ContraceptiveEventType.PILL_TAKEN, date))

        viewModel.toggleQuickEvent(ContraceptiveEventType.PILL_TAKEN, date)
        advanceUntilIdle()
        assertTrue(!viewModel.isQuickEventLogged(ContraceptiveEventType.PILL_TAKEN, date))
    }
}
