package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import com.seuapp.cycletrack.data.session.UserSession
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
    private val userSession: UserSession,
) : ViewModel() {

    /** Gera o conteúdo JSON com perfil, ciclos e sintomas do usuário atual. */
    suspend fun generateJson(): String {
        val userId = userSession.currentUserId()
        val profile = userProfileRepository.getProfile(userId)
        val cycles = cycleRepository.getRecentCycles(userId, MAX_CYCLES)
        val symptoms = symptomRepository.getAllSymptoms(userId)
        return ExportBuilder.build(profile, cycles, symptoms, Instant.now().toString())
    }

    fun suggestedFileName(): String = "cycletrack-dados-${Instant.now().epochSecond}.json"

    companion object {
        private const val MAX_CYCLES = 1000
    }
}
