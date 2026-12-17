package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCatalog
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import com.seuapp.cycletrack.reminders.CycleReminderManager
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

enum class LoggingFailure { LOAD, SAVE }

@HiltViewModel
class SymptomViewModel @Inject constructor(
    private val symptomRepository: SymptomRepository,
    private val cycleRepository: CycleRepository,
    private val userSession: UserSession,
    private val reminderManager: CycleReminderManager
) : ViewModel() {

    private val _symptoms = MutableStateFlow<List<Symptom>>(emptyList())
    val symptoms = _symptoms.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<LoggingFailure?>(null)
    val error = _error.asStateFlow()

    /** Mensagem de feedback após registrar menstruação, consumida pela UI (snackbar). */
    private val _periodLogMessage = MutableStateFlow<String?>(null)
    val periodLogMessage = _periodLogMessage.asStateFlow()

    fun consumePeriodLogMessage() {
        _periodLogMessage.value = null
    }

    private var loadJob: Job? = null
    private var displayedDate: LocalDate? = null

    fun consumeError(failure: LoggingFailure) {
        _error.compareAndSet(failure, null)
    }

    fun loadSymptoms(date: LocalDate) {
        loadJob?.cancel()
        if (displayedDate != date) _symptoms.value = emptyList()
        displayedDate = date
        loadJob = viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                val symptoms = symptomRepository.getSymptomsForDate(userSession.currentUserId(), date.toEpochDay())
                if (displayedDate == date) _symptoms.value = symptoms
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = LoggingFailure.LOAD
                Timber.e(e, "Error loading symptoms")
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Alterna um item (chip) de uma categoria para a data informada: se já estiver
     * marcado, remove; senão, cria. O id é determinístico (userId+data+categoria+nome)
     * para que marcar/desmarcar seja idempotente.
     */
    fun toggleSymptom(date: LocalDate, category: String, name: String) {
        viewModelScope.launch {
            try {
                val userId = userSession.currentUserId()
                val id = "${userId}_${date.toEpochDay()}_${category}_$name"
                val existing = _symptoms.value.find { it.id == id }
                if (existing != null) {
                    symptomRepository.deleteSymptom(id)
                    if (displayedDate == date) _symptoms.value = _symptoms.value.filterNot { it.id == id }
                } else {
                    val symptom = Symptom(
                        id = id,
                        userId = userId,
                        date = date,
                        name = name,
                        category = category
                    )
                    symptomRepository.upsertSymptom(symptom)
                    if (displayedDate == date) _symptoms.value = _symptoms.value + symptom
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = LoggingFailure.SAVE
                Timber.e(e, "Error toggling symptom")
            }
        }
    }

    /**
     * Define a intensidade (severity) de um sintoma para a data. Se [severity] for nulo,
     * remove o registro (deseleção). Idempotente por data+categoria+nome.
     */
    fun setSymptomIntensity(date: LocalDate, category: String, name: String, severity: Int?) {
        viewModelScope.launch {
            try {
                val userId = userSession.currentUserId()
                val id = "${userId}_${date.toEpochDay()}_${category}_$name"
                if (severity == null) {
                    symptomRepository.deleteSymptom(id)
                    if (displayedDate == date) _symptoms.value = _symptoms.value.filterNot { it.id == id }
                    return@launch
                }
                val symptom = Symptom(
                    id = id,
                    userId = userId,
                    date = date,
                    name = name,
                    category = category,
                    severity = severity,
                )
                symptomRepository.upsertSymptom(symptom)
                if (displayedDate == date) _symptoms.value = _symptoms.value.filterNot { it.id == id } + symptom
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = LoggingFailure.SAVE
                Timber.e(e, "Error setting symptom intensity")
            }
        }
    }

    /**
     * Salva uma medida numerica (peso ou temperatura) para a data informada.
     * Usa um id deterministico por categoria+data para que editar sobrescreva
     * o valor anterior em vez de duplicar. Se [value] for nulo, remove o
     * registro (campo limpo pela usuaria).
     */
    fun saveMeasurement(date: LocalDate, category: String, value: Double?) {
        viewModelScope.launch {
            try {
                val userId = userSession.currentUserId()
                val id = "${userId}_${date.toEpochDay()}_measurement_$category"
                if (value == null) {
                    symptomRepository.deleteSymptom(id)
                    if (displayedDate == date) _symptoms.value = _symptoms.value.filterNot { it.id == id }
                    return@launch
                }
                val symptom = Symptom(
                    id = id,
                    userId = userId,
                    date = date,
                    name = category,
                    category = category,
                    value = value
                )
                symptomRepository.upsertSymptom(symptom)
                if (displayedDate == date) _symptoms.value = _symptoms.value.filterNot { it.id == id } + symptom
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = LoggingFailure.SAVE
                Timber.e(e, "Error saving measurement")
            }
        }
    }

    fun addSymptom(symptom: Symptom) {
        viewModelScope.launch {
            try {
                symptomRepository.upsertSymptom(symptom)
                _symptoms.value = _symptoms.value + symptom
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = LoggingFailure.SAVE
                Timber.e(e, "Error adding symptom")
            }
        }
    }

    /**
     * Salva (ou remove, se em branco) a nota livre da paciente no dia. Id determinístico
     * por data para sobrescrever em vez de duplicar. Usa [ClinicalCatalog.CAT_NOTE].
     */
    fun saveNote(date: LocalDate, text: String) {
        viewModelScope.launch {
            try {
                val userId = userSession.currentUserId()
                val id = "${userId}_${date.toEpochDay()}_note"
                val trimmed = text.trim()
                if (trimmed.isEmpty()) {
                    symptomRepository.deleteSymptom(id)
                    if (displayedDate == date) _symptoms.value = _symptoms.value.filterNot { it.id == id }
                    return@launch
                }
                val symptom = Symptom(
                    id = id,
                    userId = userId,
                    date = date,
                    name = ClinicalCatalog.CAT_NOTE,
                    category = ClinicalCatalog.CAT_NOTE,
                    notes = trimmed,
                )
                symptomRepository.upsertSymptom(symptom)
                if (displayedDate == date) _symptoms.value = _symptoms.value.filterNot { it.id == id } + symptom
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = LoggingFailure.SAVE
                Timber.e(e, "Error saving note")
            }
        }
    }

    /**
     * Registra o início de uma menstruação na data informada, criando ou avançando o ciclo.
     *
     * Regras:
     * - Sem nenhum ciclo ainda: cria o primeiro ciclo começando em [date].
     * - [date] à frente do ciclo atual (>= [MIN_NEW_CYCLE_GAP] dias): é uma nova menstruação.
     *   Fecha o ciclo anterior gravando sua duração REAL observada (dias entre os dois inícios)
     *   e cria um novo ciclo em [date], estimando o comprimento pela média dos ciclos recentes.
     *   É isso que faz a previsão melhorar a cada ciclo registrado.
     * - [date] dentro de [MIN_NEW_CYCLE_GAP] dias do início atual: considerado o mesmo período
     *   (evita criar ciclos duplicados por marcar o fluxo em dias seguidos). Não faz nada.
     * - [date] antes do ciclo atual: registra um ciclo passado (backfill de histórico), com a
     *   duração igual ao intervalo até o próximo início conhecido.
     */
    fun logPeriodStart(date: LocalDate) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                val userId = userSession.currentUserId()
                val recent = cycleRepository.getRecentCycles(userId, CYCLES_FOR_AVERAGE)
                val latest = recent.firstOrNull()
                val avgPeriod = recent.map { it.periodLength }
                    .ifEmpty { listOf(DEFAULT_PERIOD_LENGTH) }
                    .average().toInt().coerceIn(1, 15)

                when {
                    latest == null -> {
                        cycleRepository.upsertCycle(
                            Cycle.createManual(userId, date, avgPeriod)
                        )
                        _periodLogMessage.value = "Menstruação registrada."
                    }

                    date == latest.startDate -> {
                        _periodLogMessage.value = "Esta menstruação já estava registrada neste dia."
                    }

                    date.isAfter(latest.startDate) -> {
                        val gap = ChronoUnit.DAYS.between(latest.startDate, date).toInt()
                        if (gap < MIN_NEW_CYCLE_GAP) {
                            _periodLogMessage.value =
                                "Este dia faz parte da menstruação atual."
                        } else {
                            // Fecha o ciclo anterior com a duração real observada.
                            cycleRepository.upsertCycle(latest.copy(cycleLength = gap))
                            // Estima o novo ciclo pela média dos ciclos recentes já observados.
                            val estimatedLength = recent.map { it.cycleLength }
                                .plus(gap)
                                .average().toInt().coerceIn(15, 90)
                            cycleRepository.upsertCycle(
                                Cycle.createManual(
                                    userId = userId,
                                    startDate = date,
                                    periodLength = avgPeriod,
                                    previousCycleLength = estimatedLength
                                )
                            )
                            _periodLogMessage.value = "Nova menstruação registrada."
                        }
                    }

                    else -> {
                        // date antes do ciclo atual: ciclo passado (backfill).
                        val lengthToNext =
                            ChronoUnit.DAYS.between(date, latest.startDate).toInt().coerceIn(15, 90)
                        cycleRepository.upsertCycle(
                            Cycle.createManual(
                                userId = userId,
                                startDate = date,
                                periodLength = avgPeriod,
                                previousCycleLength = lengthToNext
                            )
                        )
                        _periodLogMessage.value = "Ciclo anterior registrado."
                    }
                }
                // O ciclo mudou: reagenda os lembretes de menstruação/ovulação com as
                // novas datas previstas (se estiverem ativados).
                val newLatest = cycleRepository.getRecentCycles(userId, 1).firstOrNull()
                reminderManager.rescheduleCycleReminders(newLatest)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = LoggingFailure.SAVE
                Timber.e(e, "Error logging period start")
            } finally {
                _isLoading.value = false
            }
        }
    }

    companion object {
        /** Ciclos recentes usados para estimar a duração do próximo. */
        private const val CYCLES_FOR_AVERAGE = 6

        /** Duração de menstruação padrão quando não há histórico. */
        private const val DEFAULT_PERIOD_LENGTH = 5

        /**
         * Intervalo mínimo (dias) entre dois inícios para contar como ciclos distintos.
         * Abaixo disso, trata-se do mesmo período — evita ciclos duplicados por marcar o
         * fluxo em dias consecutivos. Ciclos clínicos normais têm >= 21 dias; 10 é um guarda
         * conservador que ainda permite ciclos curtos reais.
         */
        private const val MIN_NEW_CYCLE_GAP = 10
    }
}
