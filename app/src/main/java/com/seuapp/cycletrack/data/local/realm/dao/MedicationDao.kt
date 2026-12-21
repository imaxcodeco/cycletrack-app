package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.MedicationRealm
import io.realm.Realm
import io.realm.Sort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

class MedicationDao @Inject constructor() {

    suspend fun getMedications(userId: String): List<MedicationRealm> = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(MedicationRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .sort("createdAt", Sort.ASCENDING)
                    .findAll()
                    .let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao listar as medicações")
            emptyList()
        }
    }

    suspend fun upsertMedication(medication: MedicationRealm) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    // Preserva o tombstone de exclusão: um upsert comum não deve ressuscitar
                    // uma medicação já apagada.
                    val existingDeletedAt = tx.where(MedicationRealm::class.java)
                        .equalTo("id", medication.id)
                        .findFirst()
                        ?.deletedAt
                    if (existingDeletedAt != null && existingDeletedAt != 0L) {
                        medication.deletedAt = existingDeletedAt
                    }
                    tx.insertOrUpdate(medication)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao salvar a medicação")
        }
    }

    suspend fun deleteMedication(userId: String, id: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(MedicationRealm::class.java)
                        .equalTo("id", id)
                        .equalTo("userId", userId)
                        .findFirst()
                        ?.deletedAt = System.currentTimeMillis()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir a medicação")
        }
    }

    /** Remove definitivamente todas as medicações da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(MedicationRealm::class.java)
                        .equalTo("userId", userId)
                        .findAll()
                        .deleteAllFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir definitivamente as medicações (LGPD)")
            throw e
        }
    }
}
