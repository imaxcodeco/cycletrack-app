package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.ContraceptiveEventRealm
import com.seuapp.cycletrack.data.session.UserSession
import io.realm.Realm
import io.realm.Sort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

class ContraceptiveEventDao @Inject constructor(
    private val userSession: UserSession,
) {

    suspend fun getEvents(userId: String): List<ContraceptiveEventRealm> = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(ContraceptiveEventRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .sort("date", Sort.DESCENDING)
                    .findAll()
                    .let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao listar os eventos contraceptivos")
            emptyList()
        }
    }

    suspend fun upsertEvent(event: ContraceptiveEventRealm) = withContext(Dispatchers.IO) {
        if (userSession.isWriteBlocked(event.userId)) {
            Timber.w("Gravação de evento contraceptivo bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    // Preserva o tombstone de exclusão: um upsert comum não deve ressuscitar
                    // um evento já apagado.
                    val existingDeletedAt = tx.where(ContraceptiveEventRealm::class.java)
                        .equalTo("id", event.id)
                        .findFirst()
                        ?.deletedAt
                    if (existingDeletedAt != null && existingDeletedAt != 0L) {
                        event.deletedAt = existingDeletedAt
                    }
                    tx.insertOrUpdate(event)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao salvar o evento contraceptivo")
        }
    }

    suspend fun deleteEvent(userId: String, id: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(ContraceptiveEventRealm::class.java)
                        .equalTo("id", id)
                        .equalTo("userId", userId)
                        .findFirst()
                        ?.deletedAt = System.currentTimeMillis()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir o evento contraceptivo")
        }
    }

    /** Remove definitivamente todos os eventos da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(ContraceptiveEventRealm::class.java)
                        .equalTo("userId", userId)
                        .findAll()
                        .deleteAllFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir definitivamente os eventos contraceptivos (LGPD)")
            throw e
        }
    }
}
