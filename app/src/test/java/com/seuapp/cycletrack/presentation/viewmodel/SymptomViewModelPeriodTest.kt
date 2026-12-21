package com.seuapp.cycletrack.presentation.viewmodel

import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import com.seuapp.cycletrack.domain.usecase.PeriodRegistration
import com.seuapp.cycletrack.reminders.CycleReminderManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SymptomViewModelPeriodTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<CycleRepository>()
    private val session = mockk<UserSession> { every { currentUserId() } returns "user" }
    private val reminders = mockk<CycleReminderManager>(relaxed = true)
    private val viewModel = SymptomViewModel(mockk<SymptomRepository>(), repository, session, reminders)
    private val date = LocalDate.of(2026, 1, 1)

    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun cleanup() { Dispatchers.resetMain() }

    @Test
    fun `somente periodos gravados reagendam lembretes`() = runTest(dispatcher) {
        coEvery { repository.recordPeriodStart("user", date) } returns PeriodRegistration.HISTORICAL
        viewModel.logPeriodStart(date)
        advanceUntilIdle()
        assertEquals(PeriodRegistration.HISTORICAL, viewModel.periodLogMessage.value)

        coEvery { repository.recordPeriodStart("user", date) } returns PeriodRegistration.ALREADY_RECORDED
        viewModel.logPeriodStart(date)
        advanceUntilIdle()
        assertEquals(PeriodRegistration.ALREADY_RECORDED, viewModel.periodLogMessage.value)
        coVerify(exactly = 1) { reminders.rescheduleCycleReminders() }
    }

    // A atomicidade e a serialização das escritas são do Realm nativo: recordPeriodStart
    // lê e aplica todo o plano em executeTransaction. O rollback de uma falha no insertOrUpdate
    // em lote exige instrumentação com um Realm real; um mock não verificaria essa garantia.
    @Test
    fun `dois registros concorrentes so reagendam quando o repositorio confirma nova gravacao`() = runTest(dispatcher) {
        val firstResult = CompletableDeferred<PeriodRegistration>()
        coEvery { repository.recordPeriodStart("user", date) } coAnswers { firstResult.await() }
        viewModel.logPeriodStart(date)
        runCurrent()
        coEvery { repository.recordPeriodStart("user", date) } returns PeriodRegistration.ALREADY_RECORDED
        viewModel.logPeriodStart(date)
        runCurrent()

        assertEquals(PeriodRegistration.ALREADY_RECORDED, viewModel.periodLogMessage.value)
        coVerify(exactly = 0) { reminders.rescheduleCycleReminders() }
        firstResult.complete(PeriodRegistration.FIRST)
        advanceUntilIdle()

        assertEquals(PeriodRegistration.FIRST, viewModel.periodLogMessage.value)
        coVerify(exactly = 2) { repository.recordPeriodStart("user", date) }
        coVerify(exactly = 1) { reminders.rescheduleCycleReminders() }
    }

    @Test
    fun `falha de gravacao preserva lembretes e permite nova tentativa`() = runTest(dispatcher) {
        coEvery { repository.recordPeriodStart("user", date) } throws IllegalStateException()
        viewModel.logPeriodStart(date)
        advanceUntilIdle()
        assertEquals(LoggingFailure.SAVE, viewModel.error.value)
        coVerify(exactly = 0) { reminders.rescheduleCycleReminders() }

        coEvery { repository.recordPeriodStart("user", date) } returns PeriodRegistration.NEW
        viewModel.logPeriodStart(date)
        advanceUntilIdle()
        assertNull(viewModel.error.value)
        assertEquals(PeriodRegistration.NEW, viewModel.periodLogMessage.value)
        coVerify(exactly = 1) { reminders.rescheduleCycleReminders() }
    }
}
