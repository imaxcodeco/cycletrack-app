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

    /**
     * Inicia (ou substitui) a gravidez ativa. [startDate] é a DUM; [dueDate] a DPP (editável).
     *
     * Achado V02 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): guard de
     * isLoading evita que um toque duplo antes da primeira gravação terminar dispare duas
     * inserções; startPregnancy (repositório) encerra qualquer ACTIVE existente numa única
     * transação antes de inserir a nova, em vez de só inserir mais uma ao lado.
     */
    fun startPregnancy(startDate: LocalDate, dueDate: LocalDate) {
        // O guard precisa travar aqui, de forma síncrona — se ficasse dentro do launch, dois
        // toques antes da primeira coroutine sequer começar a rodar passariam os dois.
        if (_isLoading.value) return
        _isLoading.value = true
        viewModelScope.launch {
            try {
                val userId = userSession.currentUserId()
                pregnancyRepository.startPregnancy(
                    Pregnancy(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        startDate = startDate,
                        dueDate = dueDate,
                        status = PregnancyStatus.ACTIVE,
                    ),
                )
                reminderManager.rescheduleCycleReminders()
            } catch (e: Exception) {
                Timber.e(e, "Erro ao iniciar gravidez")
            } finally {
                load()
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

    /**
     * Encerra a gravidez ativa (parto ou perda) — estado neutro, sem distinguir o motivo.
     *
     * Achado V02: encerra TODAS as gravidezes ACTIVE da usuária (endActivePregnancy), não só
     * a que a tela mostrava — uma duplicata de um toque duplo antigo não "reaparece" como
     * ativa depois disso.
     */
    fun endPregnancy() {
        if (_activePregnancy.value == null || _isLoading.value) return
        _isLoading.value = true
        viewModelScope.launch {
            try {
                pregnancyRepository.endActivePregnancy(userSession.currentUserId())
                reminderManager.rescheduleCycleReminders()
            } catch (e: Exception) {
                Timber.e(e, "Erro ao encerrar gravidez")
            } finally {
                load()
            }
        }
    }
}
