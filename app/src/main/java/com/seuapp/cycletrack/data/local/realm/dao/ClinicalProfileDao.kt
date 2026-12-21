package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.ClinicalProfileRealm
import com.seuapp.cycletrack.data.session.UserSession
import io.realm.Realm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

class ClinicalProfileDao @Inject constructor(
    private val userSession: UserSession,
) {

    suspend fun getProfile(userId: String): ClinicalProfileRealm? = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(ClinicalProfileRealm::class.java)
                    .equalTo("userId", userId)
                    .findFirst()
                    ?.let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao ler o perfil clínico")
            null
        }
    }

    suspend fun upsertProfile(profile: ClinicalProfileRealm) = withContext(Dispatchers.IO) {
        if (userSession.isWriteBlocked(profile.userId)) {
            Timber.w("Gravação de perfil clínico bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx -> tx.insertOrUpdate(profile) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao salvar o perfil clínico")
        }
    }

    /** Remove definitivamente o perfil clínico do Realm (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteProfile(userId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(ClinicalProfileRealm::class.java)
                        .equalTo("userId", userId)
                        .findFirst()
                        ?.deleteFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir definitivamente o perfil clínico (LGPD)")
            throw e
        }
    }
}
