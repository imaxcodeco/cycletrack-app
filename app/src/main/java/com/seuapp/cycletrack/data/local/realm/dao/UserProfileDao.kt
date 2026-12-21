package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.UserProfileRealm
import com.seuapp.cycletrack.data.session.UserSession
import io.realm.Realm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

class UserProfileDao @Inject constructor(
    private val userSession: UserSession,
) {

    suspend fun getProfile(userId: String): UserProfileRealm? = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(UserProfileRealm::class.java)
                    .equalTo("id", userId)
                    .equalTo("deletedAt", 0L)
                    .findFirst()
                    ?.let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao ler o perfil da usuária")
            null
        }
    }

    suspend fun getProfileByEmail(email: String): UserProfileRealm? = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.refresh()
                r.where(UserProfileRealm::class.java)
                    .equalTo("email", email)
                    .equalTo("deletedAt", 0L)
                    .findFirst()
                    ?.let { r.copyFromRealm(it) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao buscar o perfil por e-mail")
            null
        }
    }

    suspend fun upsertProfile(profile: UserProfileRealm) = withContext(Dispatchers.IO) {
        if (userSession.isWriteBlocked(profile.id)) {
            Timber.w("Gravação de perfil bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    // Preserva o tombstone de exclusão: um upsert comum não deve ressuscitar
                    // um perfil já apagado.
                    val existingDeletedAt = tx.where(UserProfileRealm::class.java)
                        .equalTo("id", profile.id)
                        .findFirst()
                        ?.deletedAt
                    if (existingDeletedAt != null && existingDeletedAt != 0L) {
                        profile.deletedAt = existingDeletedAt
                    }
                    tx.insertOrUpdate(profile)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao salvar o perfil da usuária")
        }
    }

    suspend fun updateProfile(userId: String, block: suspend (UserProfileRealm) -> Unit) {
        val profile = getProfile(userId) ?: return
        block(profile)
    }

    suspend fun deleteProfile(userId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(UserProfileRealm::class.java)
                        .equalTo("id", userId)
                        .findFirst()
                        ?.deletedAt = System.currentTimeMillis()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir o perfil da usuária")
        }
    }

    suspend fun hardDeleteProfile(userId: String) = withContext(Dispatchers.IO) {
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    tx.where(UserProfileRealm::class.java)
                        .equalTo("id", userId)
                        .findFirst()
                        ?.deleteFromRealm()
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao excluir definitivamente o perfil da usuária (LGPD)")
            throw e
        }
    }

    suspend fun profileExists(userId: String): Boolean = getProfile(userId) != null

    suspend fun emailExists(email: String): Boolean = getProfileByEmail(email) != null
}
