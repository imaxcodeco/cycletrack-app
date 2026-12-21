package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.PregnancyRealm
import com.seuapp.cycletrack.data.session.UserSession
import io.realm.Realm
import io.realm.Sort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

class PregnancyDao @Inject constructor(
    private val userSession: UserSession,
) {

    /** Todas as gravidezes (histórico incluído), mais recente primeiro. */
    suspend fun getPregnancies(userId: String): List<PregnancyRealm> = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(PregnancyRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .sort("startDate", Sort.DESCENDING)
                    .findAll()
                    .let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao listar as gestações")
            emptyList()
        }
    }

    suspend fun getActivePregnancy(userId: String): PregnancyRealm? = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(PregnancyRealm::class.java)
                    .equalTo("userId", userId)
                    .equalTo("statusKey", "active")
                    .equalTo("deletedAt", 0L)
                    .sort("startDate", Sort.DESCENDING)
                    .findFirst()
                    ?.let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao ler a gestação ativa")
            throw e
        }
    }

    suspend fun getPregnancy(userId: String, pregnancyId: String): PregnancyRealm? = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(PregnancyRealm::class.java)
                    .equalTo("id", pregnancyId)
                    .equalTo("userId", userId)
                    .equalTo("deletedAt", 0L)
                    .findFirst()
                    ?.let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao ler a gestação")
            null
        }
    }

    suspend fun upsertPregnancy(pregnancy: PregnancyRealm) = withContext(Dispatchers.IO) {
        if (userSession.isWriteBlocked(pregnancy.userId)) {
            Timber.w("Gravação de gestação bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    // Preserva o tombstone de exclusão: um upsert comum não deve ressuscitar
                    // uma gestação já apagada.
                    val existingDeletedAt = tx.where(PregnancyRealm::class.java)
                        .equalTo("id", pregnancy.id)
                        .findFirst()
                        ?.deletedAt
                    if (existingDeletedAt != null && existingDeletedAt != 0L) {
                        pregnancy.deletedAt = existingDeletedAt
                    }
                    tx.insertOrUpdate(pregnancy)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao salvar a gestação")
            throw e
        }
    }

    /**
     * Achado V02 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): início/troca de
     * gravidez numa única transação atômica — encerra qualquer gravidez ACTIVE já existente
     * da usuária (inclusive duplicatas de um toque duplo anterior a este fix) antes de
     * inserir a nova, em vez de simplesmente inserir mais uma ACTIVE ao lado da existente.
     */
    suspend fun startPregnancy(pregnancy: PregnancyRealm) = withContext(Dispatchers.IO) {
        if (userSession.isWriteBlocked(pregnancy.userId)) {
            Timber.w("Gravação de gestação bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(PregnancyRealm::class.java)
                        .equalTo("userId", pregnancy.userId)
                        .equalTo("statusKey", "active")
                        .equalTo("deletedAt", 0L)
                        .findAll()
                        .forEach { it.statusKey = "ended" }
                    tx.insertOrUpdate(pregnancy)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao iniciar a gestação")
            throw e
        }
    }

    /**
     * Achado V02: encerra TODAS as gravidezes ACTIVE da usuária (não só uma por id) — assim
     * uma duplicata esquecida não "reaparece" como ativa depois de encerrar a que a tela
     * mostrava.
     */
    suspend fun endActivePregnancy(userId: String) = withContext(Dispatchers.IO) {
        if (userSession.isWriteBlocked(userId)) {
            Timber.w("Gravação de gestação bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(PregnancyRealm::class.java)
                        .equalTo("userId", userId)
                        .equalTo("statusKey", "active")
                        .equalTo("deletedAt", 0L)
                        .findAll()
                        .forEach { it.statusKey = "ended" }
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao encerrar a gestação")
            throw e
        }
    }

    suspend fun deletePregnancy(userId: String, id: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(PregnancyRealm::class.java)
                        .equalTo("id", id)
                        .equalTo("userId", userId)
                        .findFirst()
                        ?.deletedAt = System.currentTimeMillis()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir a gestação")
        }
    }

    /** Remove definitivamente todas as gravidezes da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(PregnancyRealm::class.java)
                        .equalTo("userId", userId)
                        .findAll()
                        .deleteAllFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir definitivamente as gestações (LGPD)")
            throw e
        }
    }
}
