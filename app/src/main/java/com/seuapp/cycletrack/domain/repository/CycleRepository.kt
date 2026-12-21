package com.seuapp.cycletrack.domain.repository

import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.usecase.PeriodRegistration
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface CycleRepository {

    fun getCycles(userId: String): Flow<List<Cycle>>

    suspend fun getAllCycles(userId: String): List<Cycle>

    suspend fun getCycle(userId: String, cycleId: String): Cycle?

    suspend fun getLatestCycle(userId: String): Cycle?

    /** Últimos [limit] ciclos (mais recente primeiro), para calcular médias de previsão. */
    suspend fun getRecentCycles(userId: String, limit: Int): List<Cycle>

    suspend fun getCyclesInRange(userId: String, startDate: Long, endDate: Long): List<Cycle>

    suspend fun getPredictedCycles(userId: String): List<Cycle>

    suspend fun getCyclesNeedingSync(userId: String): List<Cycle>

    suspend fun recordPeriodStart(userId: String, date: LocalDate): PeriodRegistration

    suspend fun upsertCycle(cycle: Cycle)

    suspend fun upsertCycles(cycles: List<Cycle>)

    suspend fun deleteCycle(userId: String, cycleId: String)

    suspend fun hardDeleteCycle(userId: String, cycleId: String)

    /** Remove definitivamente todos os ciclos da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String)

    suspend fun getCycleStats(userId: String): Map<String, Any>

    suspend fun getCycleCount(userId: String): Int

    suspend fun hasCycleOnDate(userId: String, date: Long): Boolean
}
