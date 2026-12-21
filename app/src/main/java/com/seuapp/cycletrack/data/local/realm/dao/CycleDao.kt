package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.CycleRealm
import com.seuapp.cycletrack.data.session.UserSession
import io.realm.Realm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

class CycleDao @Inject constructor(
    private val userSession: UserSession,
) {

    suspend fun getCycles(userId: String): List<CycleRealm> = withContext(Dispatchers.IO) {
        Realm.getDefaultInstance().use { realm ->
            realm.refresh()
            val cycles = realm.where(CycleRealm::class.java)
                .equalTo("userId", userId)
                .equalTo("deletedAt", 0L)
                .sort("startDate", io.realm.Sort.DESCENDING)
                .findAll()
            realm.copyFromRealm(cycles)
        }
    }

    suspend fun getCycle(userId: String, cycleId: String): CycleRealm? = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(CycleRealm::class.java)
                    .equalTo("id", cycleId)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .findFirst()
                    ?.let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao ler o ciclo")
            null
        }
    }

    suspend fun getLatestCycle(userId: String): CycleRealm? = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(CycleRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .sort("startDate", io.realm.Sort.DESCENDING)
                    .findFirst()
                    ?.let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao ler o ciclo mais recente")
            null
        }
    }

    suspend fun getCyclesInRange(userId: String, startDate: Long, endDate: Long): List<CycleRealm> =
        withContext(Dispatchers.IO) {
            Realm.getDefaultInstance().use { realm ->
                realm.refresh()
                val cycles = realm.where(CycleRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .equalTo("isPredicted", false)
                    .lessThanOrEqualTo("startDate", endDate)
                    .beginGroup()
                    .greaterThanOrEqualTo("startDate", startDate)
                    .or()
                    .greaterThanOrEqualTo("endDate", startDate)
                    .or()
                    .greaterThanOrEqualTo("fertileWindowEnd", startDate)
                    .endGroup()
                    .sort("startDate", io.realm.Sort.DESCENDING)
                    .findAll()
                realm.copyFromRealm(cycles)
            }
        }

    /** Últimos [limit] ciclos (mais recente primeiro), usados para calcular médias de previsão. */
    suspend fun getRecentCycles(userId: String, limit: Int): List<CycleRealm> = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(CycleRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .sort("startDate", io.realm.Sort.DESCENDING)
                    .findAll()
                    .take(limit)
                    .let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao listar os ciclos recentes")
            emptyList()
        }
    }

    suspend fun getPredictedCycles(userId: String): List<CycleRealm> {
        return emptyList()
    }

    suspend fun getCyclesNeedingSync(userId: String): List<CycleRealm> {
        return emptyList()
    }

    /** Se já existe um registro com este ID marcado como excluído, preserva o tombstone —
     * um upsert comum não deve "ressuscitar" um ciclo já apagado. */
    private fun preserveDeletedAtTombstone(tx: Realm, cycle: CycleRealm) {
        val existingDeletedAt = tx.where(CycleRealm::class.java)
            .equalTo("id", cycle.id)
            .findFirst()
            ?.deletedAt
        if (existingDeletedAt != null && existingDeletedAt != 0L) {
            cycle.deletedAt = existingDeletedAt
        }
    }

    suspend fun upsertCycle(cycle: CycleRealm) = withContext(Dispatchers.IO) {
        if (userSession.isWriteBlocked(cycle.userId)) {
            Timber.w("Gravação de ciclo bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    preserveDeletedAtTombstone(tx, cycle)
                    tx.insertOrUpdate(cycle)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao salvar o ciclo")
            throw e
        }
    }

    suspend fun upsertCycles(cycles: List<CycleRealm>) = withContext(Dispatchers.IO) {
        val allowed = cycles.filterNot { userSession.isWriteBlocked(it.userId) }
        if (allowed.isEmpty()) {
            if (cycles.isNotEmpty()) Timber.w("Gravação de ciclos bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    allowed.forEach { preserveDeletedAtTombstone(tx, it) }
                    tx.insertOrUpdate(allowed)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao salvar os ciclos")
        }
    }

    /** Soft-delete: oculta o ciclo das consultas, mas o registro continua no Realm. */
    suspend fun deleteCycle(userId: String, cycleId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(CycleRealm::class.java)
                        .equalTo("id", cycleId)
                        .equalTo("userId", userId)
                        .findFirst()
                        ?.deletedAt = System.currentTimeMillis()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir o ciclo")
        }
    }

    /** Remove o registro definitivamente do Realm (usado na exclusão real de dados). */
    suspend fun hardDeleteCycle(userId: String, cycleId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(CycleRealm::class.java)
                        .equalTo("id", cycleId)
                        .equalTo("userId", userId)
                        .findFirst()
                        ?.deleteFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir definitivamente o ciclo")
        }
    }

    /** Remove definitivamente TODOS os ciclos da usuária (exclusão de conta/dados). */
    suspend fun hardDeleteAllForUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(CycleRealm::class.java)
                        .equalTo("userId", userId)
                        .findAll()
                        .deleteAllFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir definitivamente os ciclos (LGPD)")
            throw e
        }
    }

    suspend fun getCycleStats(userId: String): Map<String, Any> = emptyMap()

    suspend fun getCycleCount(userId: String): Int = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(CycleRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .count()
                    .toInt()
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao contar os ciclos")
            0
        }
    }

    suspend fun hasCycleOnDate(userId: String, date: Long): Boolean = false
}
