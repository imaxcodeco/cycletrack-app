package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.MedicationRealm
import io.realm.Realm
import io.realm.Sort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class MedicationDao @Inject constructor() {

    private val realm: Realm
        get() = Realm.getDefaultInstance()

    suspend fun getMedications(userId: String): List<MedicationRealm> = withContext(Dispatchers.IO) {
        try {
            val r = realm
            r.refresh()
            r.where(MedicationRealm::class.java)
                .equalTo("userId", userId)
                .equalTo("deletedAt", 0L)
                .sort("createdAt", Sort.ASCENDING)
                .findAll()
                .let { r.copyFromRealm(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun upsertMedication(medication: MedicationRealm) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction { it.insertOrUpdate(medication) }
        } catch (e: Exception) {
            // Falha silenciosa: persistencia local e best-effort
        }
    }

    suspend fun deleteMedication(id: String) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction {
                it.where(MedicationRealm::class.java)
                    .equalTo("id", id)
                    .findFirst()
                    ?.deletedAt = System.currentTimeMillis()
            }
        } catch (e: Exception) {
            // Falha silenciosa
        }
    }

    /** Remove definitivamente todas as medicações da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction { tx ->
                tx.where(MedicationRealm::class.java)
                    .equalTo("userId", userId)
                    .findAll()
                    .deleteAllFromRealm()
            }
        } catch (e: Exception) {
            // Falha silenciosa
        }
    }
}
