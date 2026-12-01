package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.ContraceptiveMethodRealm
import io.realm.Realm
import io.realm.Sort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class ContraceptiveMethodDao @Inject constructor() {

    private val realm: Realm
        get() = Realm.getDefaultInstance()

    /** Todos os métodos (histórico incluído), mais recente primeiro. */
    suspend fun getMethods(userId: String): List<ContraceptiveMethodRealm> = withContext(Dispatchers.IO) {
        try {
            val r = realm
            r.refresh()
            r.where(ContraceptiveMethodRealm::class.java)
                .equalTo("userId", userId)
                .equalTo("deletedAt", 0L)
                .sort("startDate", Sort.DESCENDING)
                .findAll()
                .let { r.copyFromRealm(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getActiveMethod(userId: String): ContraceptiveMethodRealm? = withContext(Dispatchers.IO) {
        try {
            val r = realm
            r.refresh()
            r.where(ContraceptiveMethodRealm::class.java)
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

    suspend fun upsertMethod(method: ContraceptiveMethodRealm) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction { it.insertOrUpdate(method) }
        } catch (e: Exception) {
            // Falha silenciosa: persistência local e best-effort
        }
    }

    suspend fun deleteMethod(id: String) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction {
                it.where(ContraceptiveMethodRealm::class.java)
                    .equalTo("id", id)
                    .findFirst()
                    ?.deletedAt = System.currentTimeMillis()
            }
        } catch (e: Exception) {
            // Falha silenciosa
        }
    }

    /** Remove definitivamente todos os métodos da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction { tx ->
                tx.where(ContraceptiveMethodRealm::class.java)
                    .equalTo("userId", userId)
                    .findAll()
                    .deleteAllFromRealm()
            }
        } catch (e: Exception) {
            // Falha silenciosa
        }
    }
}
