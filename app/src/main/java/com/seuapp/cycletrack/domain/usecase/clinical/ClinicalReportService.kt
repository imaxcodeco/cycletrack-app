package com.seuapp.cycletrack.domain.usecase.clinical

import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReportInput
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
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
        // Só os sintomas do próprio período do relatório — o comparativo contraceptivo
        // (calculado dentro de ClinicalReportCalculator.build) já é restrito a essa mesma
        // janela, então carregar o histórico completo não traria nenhum dado a mais.
        val symptoms = symptomRepository.getSymptomsInRange(userId, periodStart.toEpochDay(), periodEnd.toEpochDay())
        val contraceptiveMethods = contraceptiveRepository.getMethods(userId)
        val contraceptiveEvents = contraceptiveRepository.getEvents(userId)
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
            ),
        )
    }

    companion object {
        private const val MAX_CYCLES = 1000
    }
}
