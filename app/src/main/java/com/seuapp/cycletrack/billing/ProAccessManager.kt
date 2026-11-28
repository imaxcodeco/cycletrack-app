package com.seuapp.cycletrack.billing

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Controla o acesso ao conteúdo Pro (ex.: relatório clínico completo em PDF).
 *
 * IMPORTANTE: esta é a *costura* de entitlement, não um sistema de cobrança real. O Play
 * Billing foi removido do v1; quando for reintroduzido, [grantPro]/[isPro] devem passar a
 * refletir a compra verificada pelo Google Play. Por enquanto o estado fica em um flag
 * local — [grantProLocally] serve apenas para testar o fluxo (desbloqueio sem pagamento).
 */
@Singleton
class ProAccessManager @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _isPro = MutableStateFlow(prefs.getBoolean(KEY_PRO, false))
    val isPro: StateFlow<Boolean> = _isPro.asStateFlow()

    fun isProNow(): Boolean = _isPro.value

    /** Placeholder de compra (sem pagamento). Substituir por Play Billing verificado. */
    fun grantProLocally() = setPro(true)

    fun revokePro() = setPro(false)

    private fun setPro(value: Boolean) {
        prefs.edit().putBoolean(KEY_PRO, value).apply()
        _isPro.value = value
    }

    companion object {
        private const val PREFS = "cycletrack_pro"
        private const val KEY_PRO = "is_pro"
    }
}
