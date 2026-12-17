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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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
    fun onlySavedPeriodsRescheduleReminders() = runTest(dispatcher) {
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

    @Test
    fun reportsWriteFailureWithoutChangingReminders() = runTest(dispatcher) {
        coEvery { repository.recordPeriodStart("user", date) } throws IllegalStateException()
        viewModel.logPeriodStart(date)
        advanceUntilIdle()
        assertEquals(LoggingFailure.SAVE, viewModel.error.value)
        coVerify(exactly = 0) { reminders.rescheduleCycleReminders() }
    }
}
