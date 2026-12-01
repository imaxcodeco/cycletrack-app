package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.ContraceptiveEventRealm
import io.realm.Realm
import io.realm.Sort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class ContraceptiveEventDao @Inject constructor() {

    private val realm: Realm
        get() = Realm.getDefaultInstance()

    suspend fun getEvents(userId: String): List<ContraceptiveEventRealm> = withContext(Dispatchers.IO) {
        try {
            val r = realm
            r.refresh()
            r.where(ContraceptiveEventRealm::class.java)
                .equalTo("userId", userId)
                .equalTo("deletedAt", 0L)
                .sort("date", Sort.DESCENDING)
                .findAll()
                .let { r.copyFromRealm(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun upsertEvent(event: ContraceptiveEventRealm) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction { it.insertOrUpdate(event) }
        } catch (e: Exception) {
            // Falha silenciosa: persistência local e best-effort
        }
    }

    suspend fun deleteEvent(id: String) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction {
                it.where(ContraceptiveEventRealm::class.java)
                    .equalTo("id", id)
                    .findFirst()
                    ?.deletedAt = System.currentTimeMillis()
            }
        } catch (e: Exception) {
            // Falha silenciosa
        }
    }

    /** Remove definitivamente todos os eventos da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction { tx ->
                tx.where(ContraceptiveEventRealm::class.java)
                    .equalTo("userId", userId)
                    .findAll()
                    .deleteAllFromRealm()
            }
        } catch (e: Exception) {
            // Falha silenciosa
        }
    }
}
