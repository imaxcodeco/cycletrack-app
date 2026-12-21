package com.seuapp.cycletrack.presentation.viewmodel

import com.seuapp.cycletrack.data.repository.OnboardingRepository
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.PregnancyStatus
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.presentation.ui.onboarding.GOAL_EXPECTING
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingViewModelTest {
    private val repository = mockk<OnboardingRepository>(relaxed = true)
    private val session = mockk<UserSession>(relaxed = true) {
        every { authenticatedUserId() } returns "user"
    }
    private val viewModel = OnboardingViewModel(session, repository)

    @Test
    fun `envia perfil ciclo e condicao juntos para persistencia`() = runTest {
        val date = LocalDate.now().minusDays(6)

        for ((key, condition) in listOf(
            "sop" to ClinicalCondition.PCOS,
            "endometriose" to ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS,
        )) {
            assertTrue(viewModel.finishOnboarding(OnboardingAnswers(lastPeriodStart = date, conditionKey = key)))
            coVerify {
                repository.save(
                    match { it.id == "user" && it.onboardingCompleted },
                    match { it.userId == "user" && it.startDate == date },
                    condition,
                    null,
                )
            }
        }
    }

    @Test
    fun `prioriza DUM plausivel mesmo quando difere da semana informada`() = runTest {
        val lmp = LocalDate.now().minusWeeks(12)
        assertTrue(viewModel.finishOnboarding(
            OnboardingAnswers(goal = GOAL_EXPECTING, pregnancyWeek = 10, lastPeriodStart = lmp),
        ))

        coVerify(exactly = 1) {
            repository.save(any(), any(), null, match {
                it.userId == "user" && it.status == PregnancyStatus.ACTIVE &&
                    it.startDate == lmp && it.dueDate == lmp.plusDays(280)
            })
        }
    }

    @Test
    fun `deriva DUM da semana quando futura recente ou com 43 semanas`() = runTest {
        val today = LocalDate.now()
        val expected = today.minusWeeks(10)
        for (date in listOf(today.plusDays(1), today.minusDays(3), today.minusWeeks(43))) {
            assertTrue(viewModel.finishOnboarding(
                OnboardingAnswers(goal = GOAL_EXPECTING, pregnancyWeek = 10, lastPeriodStart = date),
            ))
        }

        coVerify(exactly = 3) {
            repository.save(any(), any(), null, match {
                it.startDate == expected && it.dueDate == expected.plusDays(280)
            })
        }
    }

    @Test
    fun `omite condicoes indefinidas e exige objetivo e semana para gravidez`() = runTest {
        assertTrue(viewModel.finishOnboarding(OnboardingAnswers(conditionKey = "nenhuma", pregnancyWeek = 10)))
        assertTrue(viewModel.finishOnboarding(OnboardingAnswers(conditionKey = "naosei", goal = GOAL_EXPECTING)))

        coVerify(exactly = 2) { repository.save(any(), any(), null, null) }
    }

    @Test
    fun `falha ao salvar fica visivel e permite repetir com as mesmas respostas`() = runTest {
        val answers = OnboardingAnswers(conditionKey = "sop")
        coEvery { repository.save(any(), any(), any(), any()) } throws IllegalStateException()

        assertFalse(viewModel.finishOnboarding(answers))
        coVerify(exactly = 1) { repository.save(any(), any(), any(), any()) }

        coEvery { repository.save(any(), any(), any(), any()) } returns Unit
        assertTrue(viewModel.finishOnboarding(answers))
        coVerify(exactly = 2) {
            repository.save(
                match { it.id == "user" && it.onboardingCompleted },
                match { it.userId == "user" && it.startDate == answers.lastPeriodStart },
                ClinicalCondition.PCOS,
                null,
            )
        }
    }
}
