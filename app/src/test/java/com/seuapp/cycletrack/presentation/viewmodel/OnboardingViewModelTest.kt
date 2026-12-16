package com.seuapp.cycletrack.presentation.viewmodel

import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.PregnancyStatus
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodType
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import com.seuapp.cycletrack.domain.repository.UserProfileRepository
import com.seuapp.cycletrack.presentation.ui.onboarding.GOAL_EXPECTING
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    private val profiles = mockk<UserProfileRepository>(relaxed = true)
    private val cycles = mockk<CycleRepository>(relaxed = true)
    private val session = mockk<UserSession>(relaxed = true)
    private val clinical = mockk<ClinicalRepository>(relaxed = true)
    private val pregnancies = mockk<PregnancyRepository>(relaxed = true)
    private val contraceptives = mockk<ContraceptiveRepository>(relaxed = true)
    private lateinit var viewModel: OnboardingViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        every { session.currentUserId() } returns "user"
        viewModel = OnboardingViewModel(profiles, cycles, session, clinical, pregnancies, contraceptives)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `salva SOP e endometriose com as respectivas condicoes`() = runTest {
        viewModel.finishOnboarding(OnboardingAnswers(conditionKey = "sop"))
        viewModel.finishOnboarding(OnboardingAnswers(conditionKey = "endometriose"))

        coVerify {
            clinical.upsertClinicalProfile(match {
                it.userId == "user" && it.conditions == listOf(ClinicalCondition.PCOS)
            })
            clinical.upsertClinicalProfile(match {
                it.conditions == listOf(ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS)
            })
        }
    }

    @Test
    fun `prioriza DUM plausivel mesmo quando difere da semana informada`() = runTest {
        val lmp = LocalDate.now().minusWeeks(12)
        viewModel.finishOnboarding(
            OnboardingAnswers(goal = GOAL_EXPECTING, pregnancyWeek = 10, lastPeriodStart = lmp)
        )

        coVerify(exactly = 1) {
            pregnancies.upsertPregnancy(match {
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
            viewModel.finishOnboarding(
                OnboardingAnswers(goal = GOAL_EXPECTING, pregnancyWeek = 10, lastPeriodStart = date)
            )
        }

        coVerify(exactly = 3) {
            pregnancies.upsertPregnancy(match {
                it.startDate == expected && it.dueDate == expected.plusDays(280)
            })
        }
    }

    @Test
    fun `cria metodo ativo para pilula`() = runTest {
        val today = LocalDate.now()
        viewModel.finishOnboarding(OnboardingAnswers(contraceptiveKey = "pilula"))

        coVerify(exactly = 1) {
            contraceptives.upsertMethod(match {
                it.userId == "user" && it.type == ContraceptiveMethodType.PILL_COMBINED &&
                    it.startDate == today && it.isActive
            })
        }
    }

    @Test
    fun `nao infere metodo para DIU ou uso sem subtipo`() = runTest {
        for (key in listOf("diu", "usando", "nao", null)) {
            viewModel.finishOnboarding(OnboardingAnswers(contraceptiveKey = key))
        }
        coVerify(exactly = 0) { contraceptives.upsertMethod(any()) }
    }

    @Test
    fun `omite condicoes indefinidas e exige objetivo e semana para gravidez`() = runTest {
        viewModel.finishOnboarding(OnboardingAnswers(conditionKey = "nenhuma", pregnancyWeek = 10))
        viewModel.finishOnboarding(OnboardingAnswers(conditionKey = "naosei", goal = GOAL_EXPECTING))

        coVerify(exactly = 0) {
            clinical.upsertClinicalProfile(any())
            pregnancies.upsertPregnancy(any())
        }
    }

    @Test
    fun `falha no ciclo interrompe todas as gravacoes adicionais`() = runTest {
        coEvery { cycles.upsertCycle(any()) } throws IllegalStateException()

        viewModel.finishOnboarding(
            OnboardingAnswers(
                goal = GOAL_EXPECTING,
                pregnancyWeek = 10,
                conditionKey = "sop",
                contraceptiveKey = "pilula"
            )
        )

        coVerifyOrder {
            profiles.upsertProfile(match { it.onboardingCompleted })
            cycles.upsertCycle(any())
        }
        coVerify(exactly = 0) {
            clinical.upsertClinicalProfile(any())
            pregnancies.upsertPregnancy(any())
            contraceptives.upsertMethod(any())
        }
    }

    @Test
    fun `falha clinica apos perfil e ciclo permite as demais gravacoes`() = runTest {
        coEvery { clinical.upsertClinicalProfile(any()) } throws IllegalStateException()

        viewModel.finishOnboarding(
            OnboardingAnswers(
                goal = GOAL_EXPECTING,
                pregnancyWeek = 10,
                conditionKey = "sop",
                contraceptiveKey = "pilula"
            )
        )

        coVerifyOrder {
            profiles.upsertProfile(match { it.onboardingCompleted })
            cycles.upsertCycle(any())
            clinical.upsertClinicalProfile(any())
            pregnancies.upsertPregnancy(any())
            contraceptives.upsertMethod(any())
        }
    }
}
