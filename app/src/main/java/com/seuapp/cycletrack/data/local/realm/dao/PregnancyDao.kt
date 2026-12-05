package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.PregnancyRealm
import io.realm.Realm
import io.realm.Sort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class PregnancyDao @Inject constructor() {

    private val realm: Realm
        get() = Realm.getDefaultInstance()

    /** Todas as gravidezes (histórico incluído), mais recente primeiro. */
    suspend fun getPregnancies(userId: String): List<PregnancyRealm> = withContext(Dispatchers.IO) {
        try {
            val r = realm
            r.refresh()
            r.where(PregnancyRealm::class.java)
                .equalTo("userId", userId)
                .equalTo("deletedAt", 0L)
                .sort("startDate", Sort.DESCENDING)
                .findAll()
                .let { r.copyFromRealm(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getActivePregnancy(userId: String): PregnancyRealm? = withContext(Dispatchers.IO) {
        try {
            val r = realm
            r.refresh()
            r.where(PregnancyRealm::class.java)
                .equalTo("userId", userId)
                .equalTo("statusKey", "active")
                .equalTo("deletedAt", 0L)
                .sort("startDate", Sort.DESCENDING)
                .findFirst()
                ?.let { r.copyFromRealm(it) }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getPregnancy(pregnancyId: String): PregnancyRealm? = withContext(Dispatchers.IO) {
        try {
            val r = realm
            r.refresh()
            r.where(PregnancyRealm::class.java)
                .equalTo("id", pregnancyId)
                .equalTo("deletedAt", 0L)
                .findFirst()
                ?.let { r.copyFromRealm(it) }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun upsertPregnancy(pregnancy: PregnancyRealm) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction { it.insertOrUpdate(pregnancy) }
        } catch (e: Exception) {
            // Falha silenciosa: persistência local e best-effort
        }
    }

    suspend fun deletePregnancy(id: String) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction {
                it.where(PregnancyRealm::class.java)
                    .equalTo("id", id)
                    .findFirst()
                    ?.deletedAt = System.currentTimeMillis()
            }
        } catch (e: Exception) {
            // Falha silenciosa
        }
    }

    /** Remove definitivamente todas as gravidezes da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction { tx ->
                tx.where(PregnancyRealm::class.java)
                    .equalTo("userId", userId)
                    .findAll()
                    .deleteAllFromRealm()
            }
        } catch (e: Exception) {
            // Falha silenciosa
        }
    }
}
