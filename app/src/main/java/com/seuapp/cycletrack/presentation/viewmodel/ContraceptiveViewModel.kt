package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.billing.BillingManager
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveComparison
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEvent
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEventType
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodStatus
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import com.seuapp.cycletrack.domain.usecase.contraceptive.ContraceptiveComparisonCalculator
import com.seuapp.cycletrack.reminders.ContraceptiveReminderManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ContraceptiveViewModel @Inject constructor(
    private val contraceptiveRepository: ContraceptiveRepository,
    private val symptomRepository: SymptomRepository,
    private val userSession: UserSession,
    private val reminderManager: ContraceptiveReminderManager,
    billingManager: BillingManager,
) : ViewModel() {

    val isPro = billingManager.isPro

    private val _methods = MutableStateFlow<List<ContraceptiveMethod>>(emptyList())
    val methods = _methods.asStateFlow()

    private val _activeMethod = MutableStateFlow<ContraceptiveMethod?>(null)
    val activeMethod = _activeMethod.asStateFlow()

    private val _events = MutableStateFlow<List<ContraceptiveEvent>>(emptyList())
    val events = _events.asStateFlow()

    /** Comparativo antes x durante — só calculado para implante/DIU (seção 5). */
    private val _comparison = MutableStateFlow<ContraceptiveComparison?>(null)
    val comparison = _comparison.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                val userId = userSession.currentUserId()
                val allMethods = contraceptiveRepository.getMethods(userId)
                _methods.value = allMethods
                val active = allMethods.firstOrNull { it.isActive }
                _activeMethod.value = active
                _events.value = contraceptiveRepository.getEvents(userId)

                _comparison.value = if (active != null && (active.type.isImplant || active.type.isIud)) {
                    val symptoms = symptomRepository.getAllSymptoms(userId)
                    ContraceptiveComparisonCalculator.build(symptoms, active.startDate)
                } else {
                    null
                }
            } catch (e: Exception) {
                Timber.e(e, "Erro ao carregar métodos contraceptivos")
            } finally {
                _isLoading.value = false
            }
        }
    }

    /** Cria ou atualiza um método (edição usa o mesmo [ContraceptiveMethod.id]). */
    fun saveMethod(method: ContraceptiveMethod) {
        viewModelScope.launch {
            try {
                val withUser = method.copy(userId = userSession.currentUserId())
                contraceptiveRepository.upsertMethod(withUser)
                reminderManager.rescheduleForMethod(if (withUser.isActive) withUser else null)
                load()
            } catch (e: Exception) {
                Timber.e(e, "Erro ao salvar método contraceptivo")
            }
        }
    }

    fun endMethod(method: ContraceptiveMethod, endDate: LocalDate) {
        saveMethod(method.copy(status = ContraceptiveMethodStatus.ENDED, endDate = endDate))
    }

    /**
     * Cadastra um método NOVO como ativo (primeiro cadastro ou troca): se já havia um método
     * ativo, encerra-o na data de início do novo e registra um evento de troca; senão,
     * registra um evento de início. Edição do método já ativo deve chamar [saveMethod].
     */
    fun switchMethod(newMethod: ContraceptiveMethod) {
        viewModelScope.launch {
            try {
                val userId = userSession.currentUserId()
                val methodWithUser = newMethod.copy(userId = userId)
                val previous = _activeMethod.value
                if (previous != null && previous.id != methodWithUser.id) {
                    contraceptiveRepository.upsertMethod(
                        previous.copy(status = ContraceptiveMethodStatus.ENDED, endDate = methodWithUser.startDate),
                    )
                    contraceptiveRepository.upsertEvent(
                        ContraceptiveEvent(
                            id = UUID.randomUUID().toString(),
                            userId = userId,
                            methodId = methodWithUser.id,
                            type = ContraceptiveEventType.SWITCH,
                            date = methodWithUser.startDate,
                        ),
                    )
                } else {
                    contraceptiveRepository.upsertEvent(
                        ContraceptiveEvent(
                            id = UUID.randomUUID().toString(),
                            userId = userId,
                            methodId = methodWithUser.id,
                            type = ContraceptiveEventType.START,
                            date = methodWithUser.startDate,
                        ),
                    )
                }
                contraceptiveRepository.upsertMethod(methodWithUser)
                reminderManager.rescheduleForMethod(methodWithUser)
                load()
            } catch (e: Exception) {
                Timber.e(e, "Erro ao trocar método contraceptivo")
            }
        }
    }

    fun deleteMethod(id: String) {
        viewModelScope.launch {
            try {
                contraceptiveRepository.deleteMethod(id)
                if (_activeMethod.value?.id == id) reminderManager.cancelAll()
                load()
            } catch (e: Exception) {
                Timber.e(e, "Erro ao remover método contraceptivo")
            }
        }
    }

    fun addEvent(event: ContraceptiveEvent) {
        viewModelScope.launch {
            try {
                val eventWithUser = event.copy(userId = userSession.currentUserId())
                contraceptiveRepository.upsertEvent(eventWithUser)
                _events.value = _events.value + eventWithUser

                // Aplicação de injetável: recalcula a próxima data a partir do intervalo que
                // a própria usuária informou no cadastro do método (nunca um valor fixo).
                val method = eventWithUser.methodId?.let { id -> _methods.value.firstOrNull { it.id == id } }
                if (eventWithUser.type == ContraceptiveEventType.INJECTION && method != null && method.intervalDays != null) {
                    saveMethod(
                        method.copy(
                            lastApplicationDate = eventWithUser.date,
                            nextApplicationDate = eventWithUser.date.plusDays(method.intervalDays.toLong()),
                        ),
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "Erro ao registrar evento contraceptivo")
            }
        }
    }

    /**
     * Atalho do Registro Diário (seção 7): alterna um evento simples do dia (ex.: "tomei a
     * pílula hoje"). Vira um [ContraceptiveEvent], não um Symptom — evita duplicar dado já
     * coberto por outra seção.
     */
    fun toggleQuickEvent(type: ContraceptiveEventType, date: LocalDate) {
        viewModelScope.launch {
            try {
                val active = _activeMethod.value ?: return@launch
                val userId = userSession.currentUserId()
                val id = quickEventId(userId, type, date)
                val existing = _events.value.find { it.id == id }
                if (existing != null) {
                    contraceptiveRepository.deleteEvent(id)
                    _events.value = _events.value.filterNot { it.id == id }
                } else {
                    val event = ContraceptiveEvent(id = id, userId = userId, methodId = active.id, type = type, date = date)
                    contraceptiveRepository.upsertEvent(event)
                    _events.value = _events.value + event
                }
            } catch (e: Exception) {
                Timber.e(e, "Erro ao registrar evento rápido contraceptivo")
            }
        }
    }

    fun isQuickEventLogged(type: ContraceptiveEventType, date: LocalDate): Boolean {
        val id = quickEventId(userSession.currentUserId(), type, date)
        return _events.value.any { it.id == id }
    }

    private fun quickEventId(userId: String, type: ContraceptiveEventType, date: LocalDate) =
        "${userId}_${date.toEpochDay()}_${type.key}"
}
