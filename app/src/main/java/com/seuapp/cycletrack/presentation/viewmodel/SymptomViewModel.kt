package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCatalog
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import com.seuapp.cycletrack.domain.usecase.PeriodRegistration
import com.seuapp.cycletrack.reminders.CycleReminderManager
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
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
    private val _periodLogMessage = MutableStateFlow<PeriodRegistration?>(null)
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
                // Achado V10 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): uma
                // tentativa nova (bem-sucedida ou não) não pode deixar o erro de uma
                // gravação anterior visível. Só limpa SAVE — não mexe num erro de LOAD
                // independente.
                _error.compareAndSet(LoggingFailure.SAVE, null)
                val userId = userSession.currentUserId()
                val id = "${userId}_${date.toEpochDay()}_${category}_$name"
                val existing = _symptoms.value.find { it.id == id }
                if (existing != null) {
                    symptomRepository.deleteSymptom(userId, id)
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
                _error.compareAndSet(LoggingFailure.SAVE, null)
                val userId = userSession.currentUserId()
                val id = "${userId}_${date.toEpochDay()}_${category}_$name"
                if (severity == null) {
                    symptomRepository.deleteSymptom(userId, id)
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
                _error.compareAndSet(LoggingFailure.SAVE, null)
                val userId = userSession.currentUserId()
                val id = "${userId}_${date.toEpochDay()}_measurement_$category"
                // Achado E05 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): um
                // valor não finito (NaN/Infinity, ex. vindo de uma entrada digitada extrema)
                // quebra a exportação JSON e o roundToInt do relatório — tratado aqui como
                // campo limpo (mesmo caminho de value == null), não como medida persistida.
                if (value == null || !value.isFinite()) {
                    symptomRepository.deleteSymptom(userId, id)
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
                _error.compareAndSet(LoggingFailure.SAVE, null)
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
                _error.compareAndSet(LoggingFailure.SAVE, null)
                val userId = userSession.currentUserId()
                val id = "${userId}_${date.toEpochDay()}_note"
                val trimmed = text.trim()
                if (trimmed.isEmpty()) {
                    symptomRepository.deleteSymptom(userId, id)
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

    fun logPeriodStart(date: LocalDate) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.compareAndSet(LoggingFailure.SAVE, null)
                val result = cycleRepository.recordPeriodStart(userSession.currentUserId(), date)
                _periodLogMessage.value = result
                if (result != PeriodRegistration.ALREADY_RECORDED && result != PeriodRegistration.SAME_PERIOD) {
                    reminderManager.rescheduleCycleReminders()
                }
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
}
