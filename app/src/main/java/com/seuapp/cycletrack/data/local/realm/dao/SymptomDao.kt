package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.SymptomRealm
import com.seuapp.cycletrack.data.session.UserSession
import io.realm.Realm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

class SymptomDao @Inject constructor(
    private val userSession: UserSession,
) {

    suspend fun getSymptoms(userId: String): List<SymptomRealm> = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(SymptomRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .sort("date", io.realm.Sort.DESCENDING)
                    .findAll()
                    .let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao listar os sintomas")
            emptyList()
        }
    }

    suspend fun getSymptom(userId: String, id: String): SymptomRealm? = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(SymptomRealm::class.java)
                    .equalTo("id", id)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .findFirst()
                    ?.let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao ler o sintoma")
            null
        }
    }

    suspend fun getSymptomsForDate(userId: String, date: Long): List<SymptomRealm> = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(SymptomRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("date", date)
                    .equalTo("deletedAt", 0L)
                    .findAll()
                    .let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao listar os sintomas da data")
            throw e
        }
    }

    suspend fun getSymptomsInRange(userId: String, startDate: Long, endDate: Long): List<SymptomRealm> =
        withContext(Dispatchers.IO) {
            try {
                Realm.getDefaultInstance().use { r ->
                    r.refresh()
                    r.where(SymptomRealm::class.java)
                        .equalTo("userId", userId)
                        .between("date", startDate, endDate)
                        .equalTo("deletedAt", 0L)
                        .findAll()
                        .let { r.copyFromRealm(it) }
                }
            } catch (e: Exception) {
                Timber.e(e, "Falha ao listar os sintomas do período")
                emptyList()
            }
        }

    /** Se já existe um registro com este ID marcado como excluído, preserva o tombstone —
     * um upsert comum não deve "ressuscitar" um sintoma já apagado. */
    private fun preserveDeletedAtTombstone(tx: Realm, symptom: SymptomRealm) {
        val existingDeletedAt = tx.where(SymptomRealm::class.java)
            .equalTo("id", symptom.id)
            .findFirst()
            ?.deletedAt
        if (existingDeletedAt != null && existingDeletedAt != 0L) {
            symptom.deletedAt = existingDeletedAt
        }
    }

    suspend fun upsertSymptom(symptom: SymptomRealm) = withContext(Dispatchers.IO) {
        if (userSession.isWriteBlocked(symptom.userId)) {
            Timber.w("Gravação de sintoma bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    preserveDeletedAtTombstone(tx, symptom)
                    tx.insertOrUpdate(symptom)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao salvar o sintoma")
            throw e
        }
    }

    suspend fun upsertSymptoms(symptoms: List<SymptomRealm>) = withContext(Dispatchers.IO) {
        val allowed = symptoms.filterNot { userSession.isWriteBlocked(it.userId) }
        if (allowed.isEmpty()) {
            if (symptoms.isNotEmpty()) Timber.w("Gravação de sintomas bloqueada: usuária em exclusão/logout")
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
            Timber.e(e, "Falha ao salvar os sintomas")
        }
    }

    suspend fun deleteSymptom(userId: String, symptomId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(SymptomRealm::class.java)
                        .equalTo("id", symptomId)
                        .equalTo("userId", userId)
                        .findFirst()
                        ?.deleteFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir o sintoma")
            throw e
        }
    }

    /** Remove definitivamente todos os sintomas da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(SymptomRealm::class.java)
                        .equalTo("userId", userId)
                        .findAll()
                        .deleteAllFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir definitivamente os sintomas (LGPD)")
            throw e
        }
    }

    suspend fun getSymptomCount(userId: String): Int = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(SymptomRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .count()
                    .toInt()
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao contar os sintomas")
            0
        }
    }

    suspend fun hasSymptomOnDate(userId: String, date: Long, symptomName: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                Realm.getDefaultInstance().use { r ->
                    r.refresh()
                    r.where(SymptomRealm::class.java)
                        .equalTo("userId", userId)
                        .equalTo("date", date)
                        .equalTo("name", symptomName)
                        .equalTo("deletedAt", 0L)
                        .count() > 0
                }
            } catch (e: Exception) {
                Timber.e(e, "Falha ao verificar a presença do sintoma na data")
                false
            }
        }
}
