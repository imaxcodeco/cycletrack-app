package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.reminders.CycleReminderManager
import com.seuapp.cycletrack.reminders.ReminderType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class ReminderUiState(
    val enabled: Boolean,
    val time: String,
)

@HiltViewModel
class ReminderViewModel @Inject constructor(
    private val reminderManager: CycleReminderManager,
    private val cycleRepository: CycleRepository,
    private val userSession: UserSession,
) : ViewModel() {

    private val _states = MutableStateFlow(loadStates())
    val states = _states.asStateFlow()

    private fun loadStates(): Map<ReminderType, ReminderUiState> =
        ReminderType.entries.associateWith { type ->
            ReminderUiState(
                enabled = reminderManager.prefs.isEnabled(type),
                time = reminderManager.prefs.getTime(type),
            )
        }

    fun setEnabled(type: ReminderType, enabled: Boolean) {
        reminderManager.prefs.setEnabled(type, enabled)
        _states.value = loadStates()
        applyScheduling(type)
    }

    fun setTime(type: ReminderType, time: String) {
        reminderManager.prefs.setTime(type, time)
        _states.value = loadStates()
        applyScheduling(type)
    }

    private fun applyScheduling(type: ReminderType) {
        viewModelScope.launch {
            try {
                when (type) {
                    ReminderType.DAILY_TIP -> reminderManager.rescheduleDailyTip()
                    ReminderType.PERIOD, ReminderType.OVULATION -> {
                        val latest = cycleRepository.getRecentCycles(userSession.currentUserId(), 1)
                            .firstOrNull()
                        reminderManager.rescheduleCycleReminders(latest)
                    }
                    // Lembretes de método contraceptivo não aparecem na tela genérica de
                    // Lembretes (ver RemindersScreen) — são reagendados por
                    // ContraceptiveReminderManager a partir do método ativo, não por horário fixo.
                    ReminderType.CONTRACEPTIVE_INJECTION,
                    ReminderType.CONTRACEPTIVE_PATCH,
                    ReminderType.CONTRACEPTIVE_RING,
                    ReminderType.CONTRACEPTIVE_REMOVAL,
                    ReminderType.CONTRACEPTIVE_CONSULTATION,
                    -> Unit
                }
            } catch (e: Exception) {
                Timber.e(e, "Error scheduling reminder $type")
            }
        }
    }
}
