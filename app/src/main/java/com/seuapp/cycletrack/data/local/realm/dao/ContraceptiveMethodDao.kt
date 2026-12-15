package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.ContraceptiveMethodRealm
import io.realm.Realm
import io.realm.Sort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

class ContraceptiveMethodDao @Inject constructor() {

    /** Todos os métodos (histórico incluído), mais recente primeiro. */
    suspend fun getMethods(userId: String): List<ContraceptiveMethodRealm> = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(ContraceptiveMethodRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .sort("startDate", Sort.DESCENDING)
                    .findAll()
                    .let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao listar os métodos contraceptivos")
            emptyList()
        }
    }

    suspend fun getActiveMethod(userId: String): ContraceptiveMethodRealm? = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(ContraceptiveMethodRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("statusKey", "active")
                    .equalTo("deletedAt", 0L)
                    .sort("startDate", Sort.DESCENDING)
                    .findFirst()
                    ?.let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao ler o método contraceptivo ativo")
            null
        }
    }

    suspend fun upsertMethod(method: ContraceptiveMethodRealm) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx -> tx.insertOrUpdate(method) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao salvar o método contraceptivo")
        }
    }

    suspend fun deleteMethod(id: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(ContraceptiveMethodRealm::class.java)
                        .equalTo("id", id)
                        .findFirst()
                        ?.deletedAt = System.currentTimeMillis()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir o método contraceptivo")
        }
    }

    /** Remove definitivamente todos os métodos da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(ContraceptiveMethodRealm::class.java)
                        .equalTo("userId", userId)
                        .findAll()
                        .deleteAllFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir definitivamente os métodos contraceptivos (LGPD)")
            throw e
        }
    }
}
