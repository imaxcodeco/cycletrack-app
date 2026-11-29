package com.seuapp.cycletrack

import android.app.Application
import android.content.Context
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
            // Migração aditiva: as entidades novas (ClinicalProfileRealm, MedicationRealm)
            // são criadas automaticamente pelo Realm. Nenhuma entidade existente muda, então
            // os registros antigos (ciclos, sintomas, perfil) são preservados.
            .migration { _, _, _ -> }
            .build()
        Realm.setDefaultConfiguration(config)

        Timber.d("CycleTrack app initialized")
    }

    companion object {
        /** Incrementar a cada mudança de schema do Realm, sempre com uma migração. */
        private const val REALM_SCHEMA_VERSION = 1L
    }
}
