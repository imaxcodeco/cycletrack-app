package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import com.seuapp.cycletrack.data.repository.OnboardingRepository
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Pregnancy
import com.seuapp.cycletrack.domain.model.PregnancyStatus
import com.seuapp.cycletrack.domain.model.UserProfile
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.domain.usecase.pregnancy.PregnancyMath
import com.seuapp.cycletrack.presentation.ui.onboarding.GOAL_EXPECTING
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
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
    private val userSession: UserSession,
    private val onboardingRepository: OnboardingRepository,
) : ViewModel() {

    suspend fun finishOnboarding(answers: OnboardingAnswers): Boolean {
        return try {
            val userId = checkNotNull(userSession.authenticatedUserId())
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
            val cycle = Cycle.createManual(
                userId = userId,
                startDate = answers.lastPeriodStart,
                periodLength = answers.periodLength,
                previousCycleLength = answers.cycleLength
            )

            val condition = when (answers.conditionKey) {
                "sop" -> ClinicalCondition.PCOS
                "endometriose" -> ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS
                else -> null
            }
            val today = LocalDate.now()
            val week = answers.pregnancyWeek
            val pregnancy = if (answers.goal == GOAL_EXPECTING && week != null) {
                val lmp = answers.lastPeriodStart.takeIf {
                    // weeksPregnant limita o resultado a 42 mesmo após 43 semanas completas.
                    it.isAfter(today.minusWeeks(43)) && PregnancyMath.weeksPregnant(it, today) in 1..42
                } ?: today.minusWeeks(week.toLong())
                Pregnancy(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    startDate = lmp,
                    dueDate = PregnancyMath.dueDateFromLmp(lmp),
                    status = PregnancyStatus.ACTIVE
                )
            } else {
                null
            }

            onboardingRepository.save(profile, cycle, condition, pregnancy)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Erro ao finalizar onboarding")
            false
        }
    }
}
