package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import com.seuapp.cycletrack.domain.repository.UserProfileRepository
import com.seuapp.cycletrack.export.ExportBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject

/**
 * Exporta todos os dados locais do usuário em JSON (portabilidade LGPD). A escrita no
 * arquivo escolhido fica a cargo da tela (Storage Access Framework).
 */
@HiltViewModel
class ExportViewModel @Inject constructor(
    private val cycleRepository: CycleRepository,
    private val symptomRepository: SymptomRepository,
    private val userProfileRepository: UserProfileRepository,
    private val clinicalRepository: ClinicalRepository,
    private val contraceptiveRepository: ContraceptiveRepository,
    private val pregnancyRepository: PregnancyRepository,
    private val userSession: UserSession,
) : ViewModel() {

    suspend fun generateJson(): String {
        val userId = userSession.currentUserId()
        val profile = userProfileRepository.getProfile(userId)
        val cycles = cycleRepository.getRecentCycles(userId, MAX_CYCLES)
        val symptoms = symptomRepository.getAllSymptoms(userId)
        return ExportBuilder.build(
            profile = profile,
            cycles = cycles,
            symptoms = symptoms,
            exportedAt = Instant.now().toString(),
            clinicalProfile = clinicalRepository.getClinicalProfile(userId),
            medications = clinicalRepository.getMedications(userId),
            pregnancies = pregnancyRepository.getPregnancies(userId),
            contraceptiveMethods = contraceptiveRepository.getMethods(userId),
            contraceptiveEvents = contraceptiveRepository.getEvents(userId),
        )
    }

    fun suggestedFileName(): String = "cycletrack-dados-${Instant.now().epochSecond}.json"

    companion object {
        private const val MAX_CYCLES = 1000
    }
}
