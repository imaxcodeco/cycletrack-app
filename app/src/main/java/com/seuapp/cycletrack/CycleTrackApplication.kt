package com.seuapp.cycletrack

import android.app.Application
import android.content.Context
import com.seuapp.cycletrack.data.local.realm.RealmEncryption
import com.seuapp.cycletrack.util.AppLanguage
import dagger.hilt.android.HiltAndroidApp
import io.realm.Realm
import io.realm.RealmConfiguration
import timber.log.Timber

@HiltAndroidApp
class CycleTrackApplication : Application() {

    // Garante que o Context de aplicação (injetado via Hilt em singletons como o gerador
    // de PDF e os lembretes) já reflita o idioma ativo desde o início do processo.
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        Realm.init(this)
        val config = RealmConfiguration.Builder()
            .schemaVersion(REALM_SCHEMA_VERSION)
            // Dados sensíveis de saúde (ciclos, sintomas, perfil clínico, medicações)
            // criptografados em repouso. A chave (64 bytes, AES-256+HMAC) fica no
            // EncryptedSharedPreferences protegido pelo Android Keystore — nunca em
            // texto puro. Ver RealmEncryption.
            .encryptionKey(RealmEncryption.getOrCreateKey(this))
            // Migração aditiva: as entidades novas (ClinicalProfileRealm, MedicationRealm)
            // são criadas automaticamente pelo Realm. Nenhuma entidade existente muda, então
            // os registros antigos (ciclos, sintomas, perfil) são preservados.
            .migration { _, _, _ -> }
            .build()

        try {
            Realm.getInstance(config).close()
        } catch (e: Exception) {
            // Só pode ocorrer em instalações de desenvolvimento/teste anteriores a este
            // hardening (o app ainda não foi publicado): um banco já existente, sem
            // criptografia, não abre com a chave nova. Recria do zero — aceitável nesta
            // fase pré-lançamento; não há usuárias em produção para perder dados.
            Timber.e(e, "Falha ao abrir o Realm criptografado — recriando o banco")
            Realm.deleteRealm(config)
            Realm.getInstance(config).close()
        }

        Realm.setDefaultConfiguration(config)

        Timber.d("CycleTrack app initialized")
    }

    companion object {
        /**
         * Incrementar a cada mudança de schema do Realm, sempre com uma migração.
         * v2: adiciona ContraceptiveMethodRealm/ContraceptiveEventRealm (aditivo — nenhuma
         * entidade existente muda, migração continua no-op).
         * v3: adiciona PregnancyRealm com campos reais (aditivo — migração continua no-op).
         */
        private const val REALM_SCHEMA_VERSION = 3L
    }
}
