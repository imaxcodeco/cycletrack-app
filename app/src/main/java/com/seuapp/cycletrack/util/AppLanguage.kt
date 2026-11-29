package com.seuapp.cycletrack.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.LocaleList
import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.presentation.MainActivity
import java.util.Locale

/** Preferência de idioma salva pela usuária em Configurações; [SYSTEM] segue o idioma do aparelho. */
enum class LanguagePreference(val prefValue: String) {
    SYSTEM("system"),
    PORTUGUESE("pt"),
    ENGLISH("en"),
    ;

    companion object {
        fun fromPref(value: String?): LanguagePreference = entries.firstOrNull { it.prefValue == value } ?: SYSTEM
    }
}

/**
 * Resolve e aplica o idioma ativo do app. Suporta apenas pt-BR e en-US: qualquer idioma de
 * sistema fora desses dois cai em en-US (fallback para o resto do mundo). O override manual
 * (Configurações) é independente do idioma do sistema e persiste entre sessões.
 */
object AppLanguage {
    private const val PREFS_NAME = "cycletrack_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun preference(context: Context): LanguagePreference =
        LanguagePreference.fromPref(prefs(context).getString(KEY_LANGUAGE, null))

    /** Salva a preferência. A tela de Configurações deve chamar [restart] depois. */
    fun setPreference(context: Context, preference: LanguagePreference) {
        prefs(context).edit().putString(KEY_LANGUAGE, preference.prefValue).apply()
    }

    /** Idioma ativo resolvido (preferência manual, ou idioma do sistema com fallback para EN). */
    fun current(context: Context): AppLocale {
        val pref = preference(context)
        if (pref == LanguagePreference.PORTUGUESE) return AppLocale.PT
        if (pref == LanguagePreference.ENGLISH) return AppLocale.EN
        val systemLanguage = context.resources.configuration.locales.get(0)?.language
            ?: Locale.getDefault().language
        return if (systemLanguage.startsWith("pt")) AppLocale.PT else AppLocale.EN
    }

    fun javaLocale(context: Context): Locale = LocalizedDates.javaLocale(current(context))

    /** Envolve [base] com a Configuration do idioma ativo. Chamar em `attachBaseContext`. */
    fun wrapContext(base: Context): Context {
        val locale = LocalizedDates.javaLocale(current(base))
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    /**
     * Reinicia o app para que singletons de longa duração (notificações, PdfGenerator) que
     * guardam o Context original passem a refletir a nova preferência — trocar de idioma
     * em tempo de execução sem reiniciar deixaria esses componentes com o idioma antigo.
     */
    fun restart(activity: Activity) {
        val intent = Intent(activity, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        activity.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
