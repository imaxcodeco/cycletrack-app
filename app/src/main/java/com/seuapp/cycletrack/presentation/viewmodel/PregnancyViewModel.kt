package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Pregnancy
import com.seuapp.cycletrack.domain.model.PregnancyStatus
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import com.seuapp.cycletrack.reminders.CycleReminderManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class PregnancyViewModel @Inject constructor(
    private val pregnancyRepository: PregnancyRepository,
    private val userSession: UserSession,
    private val reminderManager: CycleReminderManager,
) : ViewModel() {

    private val _activePregnancy = MutableStateFlow<Pregnancy?>(null)
    val activePregnancy = _activePregnancy.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _activePregnancy.value = pregnancyRepository.getActivePregnancy(userSession.currentUserId())
            } catch (e: Exception) {
                Timber.e(e, "Erro ao carregar gravidez")
            } finally {
                _isLoading.value = false
            }
        }
    }

    /** Inicia (ou substitui) a gravidez ativa. [startDate] é a DUM; [dueDate] a DPP (editável). */
    fun startPregnancy(startDate: LocalDate, dueDate: LocalDate) {
        viewModelScope.launch {
            try {
                val userId = userSession.currentUserId()
                pregnancyRepository.upsertPregnancy(
                    Pregnancy(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        startDate = startDate,
                        dueDate = dueDate,
                        status = PregnancyStatus.ACTIVE,
                    ),
                )
                load()
                reminderManager.rescheduleCycleReminders()
            } catch (e: Exception) {
                Timber.e(e, "Erro ao iniciar gravidez")
            }
        }
    }

    /** Atualiza as datas da gravidez ativa (ex.: DPP corrigida por ultrassom). */
    fun updateDates(startDate: LocalDate, dueDate: LocalDate) {
        val current = _activePregnancy.value ?: return
        viewModelScope.launch {
            try {
                pregnancyRepository.upsertPregnancy(current.copy(startDate = startDate, dueDate = dueDate))
                load()
                reminderManager.rescheduleCycleReminders()
            } catch (e: Exception) {
                Timber.e(e, "Erro ao atualizar datas da gravidez")
            }
        }
    }

    /** Encerra a gravidez ativa (parto ou perda) — estado neutro, sem distinguir o motivo. */
    fun endPregnancy() {
        val current = _activePregnancy.value ?: return
        viewModelScope.launch {
            try {
                pregnancyRepository.upsertPregnancy(current.copy(status = PregnancyStatus.ENDED))
                load()
                reminderManager.rescheduleCycleReminders()
            } catch (e: Exception) {
                Timber.e(e, "Erro ao encerrar gravidez")
            }
        }
    }
}
