package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Pregnancy
import com.seuapp.cycletrack.domain.model.PregnancyStatus
import com.seuapp.cycletrack.domain.model.UserProfile
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.domain.model.clinical.ClinicalProfile
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodStatus
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodType
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import com.seuapp.cycletrack.domain.repository.UserProfileRepository
import com.seuapp.cycletrack.domain.usecase.pregnancy.PregnancyMath
import com.seuapp.cycletrack.presentation.ui.onboarding.GOAL_EXPECTING
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import timber.log.Timber

data class OnboardingAnswers(
    val goal: String = "",
    val birthYear: Int? = null,
    val cycleLength: Int = 28,
    val periodLength: Int = 5,
    val lastPeriodStart: LocalDate = LocalDate.now().minusDays(3),
    val heightCm: Int = 165,
    val weightKg: Float = 60f,
    val conditionKey: String? = null,
    val contraceptiveKey: String? = null,
    val pregnancyWeek: Int? = null
)

fun applyAnswer(answers: OnboardingAnswers, resultKey: String, value: String): OnboardingAnswers =
    when (resultKey) {
        "goal" -> answers.copy(goal = value)
        "birthYear" -> answers.copy(birthYear = value.toIntOrNull())
        "cycleLength" -> answers.copy(cycleLength = value.toIntOrNull() ?: 28)
        "periodLength" -> answers.copy(periodLength = value.toIntOrNull() ?: 5)
        "condicoes" -> answers.copy(conditionKey = value)
        "contraceptivos" -> answers.copy(contraceptiveKey = value)
        "semanaGravidez" -> answers.copy(pregnancyWeek = value.toIntOrNull())
        else -> answers
    }

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val userProfileRepository: UserProfileRepository,
    private val cycleRepository: CycleRepository,
    private val userSession: UserSession,
    private val clinicalRepository: ClinicalRepository,
    private val pregnancyRepository: PregnancyRepository,
    private val contraceptiveRepository: ContraceptiveRepository
) : ViewModel() {

    suspend fun finishOnboarding(answers: OnboardingAnswers) {
        val userId: String
        try {
            userId = userSession.currentUserId()
            val dateOfBirth = answers.birthYear?.let { LocalDate.of(it, 1, 1) }

            val profile = UserProfile(
                id = userId,
                email = userSession.currentUserEmail() ?: "",
                displayName = userSession.currentUserName() ?: "",
                goal = answers.goal,
                dateOfBirth = dateOfBirth,
                averageCycleLength = answers.cycleLength,
                averagePeriodLength = answers.periodLength,
                lastPeriodStartDate = answers.lastPeriodStart,
                heightCm = answers.heightCm,
                weightKg = answers.weightKg,
                onboardingCompleted = true
            )
            userProfileRepository.upsertProfile(profile)

            val cycle = Cycle.createManual(
                userId = userId,
                startDate = answers.lastPeriodStart,
                periodLength = answers.periodLength,
                previousCycleLength = answers.cycleLength
            )
            cycleRepository.upsertCycle(cycle)
        } catch (e: Exception) {
            Timber.e(e, "Erro ao finalizar onboarding")
            return
        }

        val condition = when (answers.conditionKey) {
            "sop" -> ClinicalCondition.PCOS
            "endometriose" -> ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS
            else -> null
        }
        if (condition != null) {
            try {
                clinicalRepository.upsertClinicalProfile(
                    ClinicalProfile(userId, conditions = listOf(condition))
                )
            } catch (e: Exception) {
                Timber.e(e, "Erro ao salvar dados adicionais do onboarding")
            }
        }

        val today = LocalDate.now()
        val week = answers.pregnancyWeek
        if (answers.goal == GOAL_EXPECTING && week != null) {
            try {
                val lmp = answers.lastPeriodStart.takeIf {
                    // weeksPregnant limita o resultado a 42 mesmo após 43 semanas completas.
                    it.isAfter(today.minusWeeks(43)) && PregnancyMath.weeksPregnant(it, today) in 1..42
                } ?: today.minusWeeks(week.toLong())
                pregnancyRepository.upsertPregnancy(
                    Pregnancy(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        startDate = lmp,
                        dueDate = PregnancyMath.dueDateFromLmp(lmp),
                        status = PregnancyStatus.ACTIVE
                    )
                )
            } catch (e: Exception) {
                Timber.e(e, "Erro ao salvar dados adicionais do onboarding")
            }
        }

        // O onboarding não identifica o subtipo de DIU nem o método de quem só marcou "usando".
        if (answers.contraceptiveKey == "pilula") {
            try {
                contraceptiveRepository.upsertMethod(
                    ContraceptiveMethod(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        type = ContraceptiveMethodType.PILL_COMBINED,
                        startDate = today,
                        status = ContraceptiveMethodStatus.ACTIVE
                    )
                )
            } catch (e: Exception) {
                Timber.e(e, "Erro ao salvar dados adicionais do onboarding")
            }
        }
        Timber.d("Onboarding finalizado")
    }
}
