package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Pregnancy
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import com.seuapp.cycletrack.domain.usecase.CyclePhase
import com.seuapp.cycletrack.domain.usecase.FertileWindow
import com.seuapp.cycletrack.domain.usecase.FORECAST_HISTORY_SIZE
import com.seuapp.cycletrack.domain.usecase.forecastCycle
import com.seuapp.cycletrack.domain.usecase.withForecastLength
import com.seuapp.cycletrack.reminders.CycleReminderManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject
import timber.log.Timber

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val cycleRepository: CycleRepository,
    private val pregnancyRepository: PregnancyRepository,
    private val userSession: UserSession,
    private val reminderManager: CycleReminderManager,
) : ViewModel() {

    private val _activePregnancy = MutableStateFlow<Pregnancy?>(null)
    val activePregnancy = _activePregnancy.asStateFlow()

    private val _currentCycle = MutableStateFlow<Cycle?>(null)
    val currentCycle = _currentCycle.asStateFlow()

    /** Últimos ciclos registrados (mais recente primeiro), para o calendário e os insights. */
    private val _recentCycles = MutableStateFlow<List<Cycle>>(emptyList())
    val recentCycles = _recentCycles.asStateFlow()

    private val _dayOfCycle = MutableStateFlow(1)
    val dayOfCycle = _dayOfCycle.asStateFlow()

    private val _cyclePhase = MutableStateFlow(CyclePhase.UNKNOWN)
    val cyclePhase = _cyclePhase.asStateFlow()

    private val _nextPeriod = MutableStateFlow<LocalDate?>(null)
    val nextPeriod = _nextPeriod.asStateFlow()

    private val _ovulationDate = MutableStateFlow<LocalDate?>(null)
    val ovulationDate = _ovulationDate.asStateFlow()

    private val _fertileWindow = MutableStateFlow<FertileWindow?>(null)
    val fertileWindow = _fertileWindow.asStateFlow()

    private val _cycleCount = MutableStateFlow(0)
    val cycleCount = _cycleCount.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    /**
     * Falso até o primeiro carregamento terminar. Evita o flash de estado vazio
     * ("Dia 1 / —") enquanto o carregamento assíncrono inicial ainda não concluiu.
     */
    private val _isInitialized = MutableStateFlow(false)
    val isInitialized = _isInitialized.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    init {
        loadCurrentCycle()
    }

    private var loadJob: Job? = null

    // Achado V12 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): a carga do
    // init e a do efeito de resume (refreshCurrentCycle) podiam rodar em paralelo sem
    // nenhuma coordenação — a mais lenta das duas podia concluir por último e publicar um
    // estado fora de ordem. Cancela a anterior antes de iniciar uma nova.
    private fun loadCurrentCycle() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            try {
                val userId = userSession.currentUserId()
                _activePregnancy.value = try {
                    pregnancyRepository.getActivePregnancy(userId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to load active pregnancy")
                    // Uma falha temporária não deve reativar previsões durante a gravidez.
                    _activePregnancy.value?.takeIf { it.userId == userId }
                }

                val recentCycles = try {
                    cycleRepository.getRecentCycles(userId, FORECAST_HISTORY_SIZE)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to load recent cycles")
                    emptyList()
                }

                _recentCycles.value = recentCycles
                val forecast = forecastCycle(recentCycles)
                if (forecast == null) clearCycleState() else applyCycle(forecast)

                _cycleCount.value = try {
                    cycleRepository.getCycleCount(userId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    0
                }

                // Achado S02 da auditoria: quantidade de ciclos é dado clínico (histórico de
                // fertilidade), não um contador técnico neutro.
                Timber.d("Cycles loaded")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error in loadCurrentCycle")
                _error.value = e.message
                clearCycleState()
            } finally {
                _isLoading.value = false
                _isInitialized.value = true
            }
        }
    }

    private fun clearCycleState() {
        _currentCycle.value = null
        _recentCycles.value = emptyList()
        _dayOfCycle.value = 1
        _cyclePhase.value = CyclePhase.UNKNOWN
        _nextPeriod.value = null
        _ovulationDate.value = null
        _fertileWindow.value = null
    }

    suspend fun readCalendarHistory(from: LocalDate, through: LocalDate): List<Cycle> =
        cycleRepository.getCyclesInRange(userSession.currentUserId(), from.toEpochDay(), through.toEpochDay())

    fun refreshCurrentCycle() {
        loadCurrentCycle()
    }

    fun addCycle(cycle: Cycle) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                cycleRepository.upsertCycle(cycle)
                reminderManager.rescheduleCycleReminders()
                // Achado S02 da auditoria: evita logar o id do ciclo.
                Timber.d("Cycle added")
                loadCurrentCycle()
            } catch (e: Exception) {
                _error.value = e.message
                Timber.e(e, "Error adding cycle")
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Recalcula ovulacao/janela fertil a partir do cycleLength/periodLength informados,
     * preservando o startDate do ciclo atual, e persiste o resultado.
     */
    fun updateCycleSettings(cycleLength: Int, periodLength: Int) {
        val cycle = _currentCycle.value ?: return
        val recalculated = cycle.withForecastLength(cycleLength).copy(
            periodLength = periodLength,
            endDate = cycle.startDate.plusDays(periodLength.toLong() - 1),
            updatedAt = System.currentTimeMillis(),
        )
        addCycle(recalculated)
    }

    private fun applyCycle(cycle: Cycle) {
        val ovulation = checkNotNull(cycle.ovulationDate)
        val dayOfCycle = (LocalDate.now().toEpochDay() - cycle.startDate.toEpochDay() + 1)
            .toInt().coerceAtLeast(1)
        val ovulationCycleDay = (ovulation.toEpochDay() - cycle.startDate.toEpochDay() + 1).toInt()

        _currentCycle.value = cycle
        _dayOfCycle.value = dayOfCycle
        _cyclePhase.value = when {
            dayOfCycle <= cycle.periodLength -> CyclePhase.MENSTRUAL
            dayOfCycle < ovulationCycleDay - 1 -> CyclePhase.FOLLICULAR
            dayOfCycle <= ovulationCycleDay -> CyclePhase.OVULATION
            else -> CyclePhase.LUTEAL
        }
        _nextPeriod.value = cycle.nextPeriodRange().start
        _ovulationDate.value = ovulation
        _fertileWindow.value = FertileWindow(checkNotNull(cycle.fertileWindowStart), ovulation)
    }
}
