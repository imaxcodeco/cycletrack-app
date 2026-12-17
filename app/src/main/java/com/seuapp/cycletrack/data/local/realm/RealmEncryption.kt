package com.seuapp.cycletrack.data.local.realm

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.SecureRandom

/**
 * Gera e guarda a chave de criptografia do banco Realm local (ciclos, sintomas, perfil
 * clínico, medicações — dados sensíveis de saúde sob a LGPD). A chave em si fica dentro de
 * um `EncryptedSharedPreferences` protegido pelo Android Keystore (nunca em texto puro, nem
 * em código), gerada uma única vez por instalação e reaproveitada nas aberturas seguintes.
 */
object RealmEncryption {
    private const val PREFS_NAME = "cycletrack_realm_key_prefs"
    private const val KEY_ENCRYPTION_KEY = "realm_encryption_key"

    /** Realm exige exatamente 64 bytes (AES-256 + HMAC SHA-256). */
    private const val KEY_SIZE_BYTES = 64

    fun getOrCreateKey(context: Context): ByteArray {
        val prefs = encryptedPrefs(context)
        prefs.getString(KEY_ENCRYPTION_KEY, null)?.let { stored ->
            return Base64.decode(stored, Base64.NO_WRAP)
        }

        val newKey = ByteArray(KEY_SIZE_BYTES)
        SecureRandom().nextBytes(newKey)
        val saved = prefs.edit()
            .putString(KEY_ENCRYPTION_KEY, Base64.encodeToString(newKey, Base64.NO_WRAP))
            .commit()
        check(saved) { "Falha ao persistir a chave do banco local" }
        return newKey
    }

    private fun encryptedPrefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        PREFS_NAME,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
}
