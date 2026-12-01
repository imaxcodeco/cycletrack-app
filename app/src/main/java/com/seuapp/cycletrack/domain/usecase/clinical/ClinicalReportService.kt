package com.seuapp.cycletrack.domain.usecase.clinical

import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReportInput
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import com.seuapp.cycletrack.domain.usecase.contraceptive.ContraceptiveComparisonCalculator
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Carrega os registros do usuário atual para o período e delega o cálculo ao
 * [ClinicalReportCalculator] (lógica pura). É o ponto de entrada que a UI de Relatórios
 * (e o futuro gerador de PDF/CSV) vai chamar.
 */
@Singleton
class ClinicalReportService @Inject constructor(
    private val clinicalRepository: ClinicalRepository,
    private val cycleRepository: CycleRepository,
    private val symptomRepository: SymptomRepository,
    private val contraceptiveRepository: ContraceptiveRepository,
    private val userSession: UserSession,
) {
    suspend fun generate(periodStart: LocalDate, periodEnd: LocalDate): ClinicalReport {
        val userId = userSession.currentUserId()
        val profile = clinicalRepository.getClinicalProfile(userId)
        val medications = clinicalRepository.getMedications(userId)
        val cycles = cycleRepository.getRecentCycles(userId, MAX_CYCLES)
        val symptoms = symptomRepository.getAllSymptoms(userId)
        val contraceptiveMethods = contraceptiveRepository.getMethods(userId)
        val contraceptiveEvents = contraceptiveRepository.getEvents(userId)
        val activeContraceptiveMethod = contraceptiveMethods.firstOrNull { it.isActive }
        val contraceptiveComparison = activeContraceptiveMethod
            ?.takeIf { it.type.isImplant || it.type.isIud }
            ?.let { method -> ContraceptiveComparisonCalculator.build(symptoms, method.startDate) }

        return ClinicalReportCalculator.build(
            ClinicalReportInput(
                periodStart = periodStart,
                periodEnd = periodEnd,
                conditions = profile?.conditions ?: emptyList(),
                irregularCycle = profile?.irregularCycle ?: false,
                medications = medications,
                cycles = cycles,
                symptoms = symptoms,
                contraceptiveMethods = contraceptiveMethods,
                contraceptiveEvents = contraceptiveEvents,
                contraceptiveComparison = contraceptiveComparison,
            ),
        )
    }

    companion object {
        private const val MAX_CYCLES = 1000
    }
}
