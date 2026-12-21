package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.domain.model.clinical.ClinicalProfile
import com.seuapp.cycletrack.domain.model.clinical.Medication
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
import com.seuapp.cycletrack.reminders.CycleReminderManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ClinicalProfileViewModel @Inject constructor(
    private val clinicalRepository: ClinicalRepository,
    private val userSession: UserSession,
    private val reminderManager: CycleReminderManager,
) : ViewModel() {

    private val _conditions = MutableStateFlow<Set<ClinicalCondition>>(emptySet())
    val conditions = _conditions.asStateFlow()

    private val _irregularCycle = MutableStateFlow(false)
    val irregularCycle = _irregularCycle.asStateFlow()

    private val _medications = MutableStateFlow<List<Medication>>(emptyList())
    val medications = _medications.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            try {
                val userId = userSession.currentUserId()
                clinicalRepository.getClinicalProfile(userId)?.let { profile ->
                    _conditions.value = profile.conditions.toSet()
                    _irregularCycle.value = profile.irregularCycle
                }
                _medications.value = clinicalRepository.getMedications(userId)
            } catch (e: Exception) {
                Timber.e(e, "Erro ao carregar perfil clínico")
            }
        }
    }

    fun toggleCondition(condition: ClinicalCondition) {
        val current = _conditions.value.toMutableSet()
        if (!current.add(condition)) current.remove(condition)
        _conditions.value = current
        saveProfile()
    }

    fun setIrregularCycle(value: Boolean) {
        _irregularCycle.value = value
        saveProfile()
    }

    fun addMedication(name: String, dosage: String, startDate: LocalDate?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            try {
                val medication = Medication(
                    id = UUID.randomUUID().toString(),
                    userId = userSession.currentUserId(),
                    name = name.trim(),
                    dosage = dosage.trim(),
                    startDate = startDate,
                )
                clinicalRepository.upsertMedication(medication)
                _medications.value = _medications.value + medication
            } catch (e: Exception) {
                Timber.e(e, "Erro ao adicionar medicação")
            }
        }
    }

    fun removeMedication(id: String) {
        viewModelScope.launch {
            try {
                clinicalRepository.deleteMedication(userSession.currentUserId(), id)
                _medications.value = _medications.value.filterNot { it.id == id }
            } catch (e: Exception) {
                Timber.e(e, "Erro ao remover medicação")
            }
        }
    }

    // Achado V08 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): duas chamadas
    // de saveProfile() em sequência rápida (ex. marcar SOP e, logo em seguida, marcar
    // irregularidade) disparam duas gravações Realm independentes; sem serialização, a
    // gravação mais antiga (com estado desatualizado) pode concluir DEPOIS da mais nova,
    // revertendo a mudança mais recente. O Mutex garante que as escritas concluem na mesma
    // ordem em que foram chamadas.
    private val saveMutex = Mutex()

    private fun saveProfile() {
        // Snapshot síncrono no momento da chamada — garante que a ordem de construção
        // (qual chamada "viu" o quê) corresponda à ordem real das ações da usuária.
        val snapshot = ClinicalProfile(
            userId = userSession.currentUserId(),
            conditions = _conditions.value.toList(),
            irregularCycle = _irregularCycle.value,
        )
        viewModelScope.launch {
            saveMutex.withLock {
                try {
                    clinicalRepository.upsertClinicalProfile(snapshot)
                    reminderManager.rescheduleCycleReminders()
                } catch (e: Exception) {
                    Timber.e(e, "Erro ao salvar perfil clínico")
                }
            }
        }
    }
}
