package com.seuapp.cycletrack

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import com.seuapp.cycletrack.data.local.realm.RealmEncryption
import com.seuapp.cycletrack.util.AppLanguage
import dagger.hilt.android.HiltAndroidApp
import io.realm.Realm
import io.realm.RealmConfiguration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

@HiltAndroidApp
class CycleTrackApplication : Application(), Configuration.Provider {

    // Achado L01 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): o manifest
    // removia o inicializador automático do WorkManager sem nenhuma inicialização manual
    // equivalente, então WorkManager.getInstance(context) lançava exceção em runtime em
    // qualquer tentativa de agendar um lembrete (dica diária, menstruação, ovulação,
    // contraceptivos). ReminderWorker é um CoroutineWorker simples sem dependências
    // injetadas (ver comentário na própria classe), então a configuração padrão do
    // WorkManager basta — não precisa de um WorkerFactory customizado para Hilt.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()
    private val storageLock = Mutex()
    private var storageReady = false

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
    }

    suspend fun openLocalStorage(): Boolean = withContext(Dispatchers.IO) {
        storageLock.withLock {
            if (storageReady) return@withLock true

            tryOpenLocalStorage {
                val config = localStorageConfiguration()
                Realm.getInstance(config).close()
                Realm.setDefaultConfiguration(config)
                storageReady = true
            }
        }
    }

    private fun localStorageConfiguration() =
        RealmConfiguration.Builder()
            .schemaVersion(REALM_SCHEMA_VERSION)
            // Dados sensíveis de saúde (ciclos, sintomas, perfil clínico, medicações)
            // criptografados em repouso. A chave (64 bytes, AES-256+HMAC) fica no
            // EncryptedSharedPreferences protegido pelo Android Keystore — nunca em
            // texto puro. Ver RealmEncryption.
            .encryptionKey(RealmEncryption.getOrCreateKey(this))
            // Migração aditiva: as entidades novas (ClinicalProfileRealm, MedicationRealm)
            // são criadas automaticamente pelo Realm. Nenhuma entidade existente muda, então
            // os registros antigos (ciclos, sintomas, perfil) são preservados.
            //
            // NOTA (achados D02/D04 da auditoria, docs/reviews/2026-12-18-codex-full-audit.md):
            // D02 — a migração v2→v3 não transformou PregnancyRealm (que teria existido antes
            // com só id+userId). Pelo histórico do git, o commit que expandiu o schema é o
            // MESMO que desbloqueou o primeiro envio ao Play Console — ou seja, a forma antiga
            // provavelmente nunca chegou a uma instalação real publicada (só builds de dev
            // bloqueados de envio). Risco residual: dispositivos de teste do próprio
            // desenvolvedor que não foram reinstalados desde então.
            // D04 — PartnerRealm.userId/UserProfileRealm.email sem índice; Realm local é por
            // usuário (uma linha cada), então o ganho de indexar é praticamente nulo.
            // Ambos ficaram de fora desta leva: exigem teste de migração em dispositivo real
            // (emulador/fixture de banco antigo), que não está disponível nesta sessão —
            // erro de schema numa migração só aparece em runtime (crash ao abrir o banco),
            // não em tempo de compilação, e atinge 100% das usuárias que atualizarem o app.
            .migration { _, _, _ -> }
            .build()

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

internal fun tryOpenLocalStorage(open: () -> Unit): Boolean = try {
    open()
    true
} catch (e: Exception) {
    Timber.e(e, "Falha ao abrir o banco local")
    false
}
