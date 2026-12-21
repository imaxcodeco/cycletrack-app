package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.PartnerRealm
import com.seuapp.cycletrack.data.session.UserSession
import io.realm.Realm
import io.realm.Sort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

class PartnerDao @Inject constructor(
    private val userSession: UserSession,
) {

    suspend fun getActivePartner(userId: String): PartnerRealm? = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(PartnerRealm::class.java)
                    .equalTo("userId", userId)
                    .sort("createdAt", Sort.DESCENDING)
                    .findFirst()
                    ?.let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao ler o parceiro ativo")
            null
        }
    }

    suspend fun getPartners(userId: String): List<PartnerRealm> = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(PartnerRealm::class.java)
                    .equalTo("userId", userId)
                    .sort("createdAt", Sort.DESCENDING)
                    .findAll()
                    .let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao listar os parceiros")
            emptyList()
        }
    }

    suspend fun getPartner(userId: String, partnerId: String): PartnerRealm? = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(PartnerRealm::class.java)
                    .equalTo("id", partnerId)
                    .equalTo("userId", userId)
                    .findFirst()
                    ?.let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao ler o parceiro")
            null
        }
    }

    suspend fun upsertPartner(partner: PartnerRealm) = withContext(Dispatchers.IO) {
        if (userSession.isWriteBlocked(partner.userId)) {
            Timber.w("Gravação de parceiro bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx -> tx.insertOrUpdate(partner) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao salvar o parceiro")
        }
    }

    /**
     * Achado V11 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): cria o convite
     * numa transação que primeiro apaga qualquer conexão existente da usuária — getPartner
     * ativo sempre pega "a mais recente de qualquer status" sem filtro, então um toque duplo
     * em generateInvite (ou qualquer retomada) que deixasse duas conexões para trás fazia a
     * mais antiga "reaparecer" depois de desconectar a mais recente.
     */
    suspend fun startInvite(connection: PartnerRealm) = withContext(Dispatchers.IO) {
        if (userSession.isWriteBlocked(connection.userId)) {
            Timber.w("Gravação de parceiro bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(PartnerRealm::class.java)
                        .equalTo("userId", connection.userId)
                        .findAll()
                        .deleteAllFromRealm()
                    tx.insertOrUpdate(connection)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao gerar o convite de parceiro")
        }
    }

    suspend fun deletePartner(userId: String, partnerId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(PartnerRealm::class.java)
                        .equalTo("id", partnerId)
                        .equalTo("userId", userId)
                        .findFirst()
                        ?.deleteFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir o parceiro")
        }
    }

    suspend fun hardDeletePartner(userId: String, partnerId: String) = deletePartner(userId, partnerId)

    /** Remove definitivamente todas as conexões de parceiro (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(PartnerRealm::class.java)
                        .equalTo("userId", userId)
                        .findAll()
                        .deleteAllFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir definitivamente as conexões de parceiro (LGPD)")
            throw e
        }
    }
}
