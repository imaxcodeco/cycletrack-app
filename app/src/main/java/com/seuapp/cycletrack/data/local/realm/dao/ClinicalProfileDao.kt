package com.seuapp.cycletrack.data.local.realm.dao

import com.seuapp.cycletrack.data.local.realm.entities.ClinicalProfileRealm
import io.realm.Realm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class ClinicalProfileDao @Inject constructor() {

    private val realm: Realm
        get() = Realm.getDefaultInstance()

    suspend fun getProfile(userId: String): ClinicalProfileRealm? = withContext(Dispatchers.IO) {
        try {
            val r = realm
            r.refresh()
            r.where(ClinicalProfileRealm::class.java)
                .equalTo("userId", userId)
                .findFirst()
                ?.let { r.copyFromRealm(it) }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun upsertProfile(profile: ClinicalProfileRealm) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction { it.insertOrUpdate(profile) }
        } catch (e: Exception) {
            // Falha silenciosa: persistencia local e best-effort
        }
    }

    /** Remove definitivamente o perfil clínico do Realm (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteProfile(userId: String) = withContext(Dispatchers.IO) {
        try {
            realm.executeTransaction {
                it.where(ClinicalProfileRealm::class.java)
                    .equalTo("userId", userId)
                    .findFirst()
                    ?.deleteFromRealm()
            }
        } catch (e: Exception) {
            // Falha silenciosa
        }
    }
}
