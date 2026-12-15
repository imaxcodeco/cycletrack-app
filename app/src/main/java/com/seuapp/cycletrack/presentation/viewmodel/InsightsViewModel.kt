package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import kotlin.math.abs

private const val CYCLES_FOR_AVERAGE = 6 // Mesmo limite do HomeViewModel.
private const val MIN_CYCLES_FOR_REGULARITY = 3

enum class CycleRegularity {
    REGULAR, IRREGULAR, INSUFFICIENT_DATA
}

data class InsightsUiState(
    val isLoading: Boolean = false,
    val hasData: Boolean = false,
    val loggedDays: Int = 0,
    val totalSymptoms: Int = 0,
    val topSymptoms: List<Pair<String, Int>> = emptyList(),
    val maxSymptomCount: Int = 1,
    val averageCycleLength: Int = 28,
    val averagePeriodLength: Int = 5,
    val cycleRegularity: CycleRegularity = CycleRegularity.INSUFFICIENT_DATA,
    val realCycles: List<Cycle> = emptyList(),
    val error: String? = null
)

@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val symptomRepository: SymptomRepository,
    private val cycleRepository: CycleRepository,
    private val userSession: UserSession
) : ViewModel() {

    private val _uiState = MutableStateFlow(InsightsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        // O primeiro ON_RESUME pode coincidir com a carga inicial.
        if (_uiState.value.isLoading) return
        _uiState.value = InsightsUiState(isLoading = true)
        viewModelScope.launch {
            try {
                val userId = userSession.currentUserId()
                _uiState.value = withContext(Dispatchers.Default) {
                    val symptoms = symptomRepository.getAllSymptoms(userId)
                    val recentCycles = cycleRepository.getRecentCycles(userId, CYCLES_FOR_AVERAGE)
                    aggregateInsights(symptoms, recentCycles)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error loading insights")
                _uiState.value = InsightsUiState(error = e.message ?: e.javaClass.simpleName)
            }
        }
    }
}

internal fun aggregateInsights(symptoms: List<Symptom>, recentCycles: List<Cycle>): InsightsUiState {
    val topSymptoms = symptoms.groupingBy { it.name }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .take(5)
        .map { it.toPair() }

    val realCycles = recentCycles.reversed()
    val lengths = realCycles.map { it.cycleLength }
    val average = if (lengths.isEmpty()) 28.0 else lengths.average()
    val regularity = when {
        lengths.size < MIN_CYCLES_FOR_REGULARITY -> CycleRegularity.INSUFFICIENT_DATA
        lengths.maxOf { abs(it - average) } <= 4 -> CycleRegularity.REGULAR
        else -> CycleRegularity.IRREGULAR
    }

    return InsightsUiState(
        hasData = symptoms.isNotEmpty() || regularity != CycleRegularity.INSUFFICIENT_DATA,
        loggedDays = symptoms.distinctBy { it.date }.size,
        totalSymptoms = symptoms.size,
        topSymptoms = topSymptoms,
        maxSymptomCount = topSymptoms.firstOrNull()?.second ?: 1,
        averageCycleLength = average.toInt(),
        averagePeriodLength = if (realCycles.isEmpty()) 5 else realCycles.map { it.periodLength }.average().toInt(),
        cycleRegularity = regularity,
        realCycles = realCycles
    )
}
