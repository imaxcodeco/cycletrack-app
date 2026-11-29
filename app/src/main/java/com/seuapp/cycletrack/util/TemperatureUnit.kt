package com.seuapp.cycletrack.util

import android.content.Context
import com.seuapp.cycletrack.domain.model.AppLocale
import kotlin.math.round

/** Preferência de unidade salva pela usuária; [AUTO] segue o idioma ativo (°C em PT, °F em EN). */
enum class TemperaturePreference(val prefValue: String) {
    AUTO("auto"),
    CELSIUS("celsius"),
    FAHRENHEIT("fahrenheit"),
    ;

    companion object {
        fun fromPref(value: String?): TemperaturePreference = entries.firstOrNull { it.prefValue == value } ?: AUTO
    }
}

/** Unidade de temperatura resolvida (nunca AUTO) — o que de fato é mostrado/digitado na tela. */
enum class ResolvedTemperatureUnit(val symbol: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F"),
}

/**
 * Converte temperatura entre °C/°F para exibição e entrada do usuário. O valor é sempre
 * **persistido em °C** no Realm (não altera o schema/dado já salvo); a conversão acontece
 * só na borda de UI, então o cálculo clínico (quando existir) sempre recebe °C.
 */
object TemperatureUnit {
    private const val PREFS_NAME = "cycletrack_prefs"
    private const val KEY_UNIT = "temperature_unit"

    fun preference(context: Context): TemperaturePreference =
        TemperaturePreference.fromPref(prefs(context).getString(KEY_UNIT, null))

    fun setPreference(context: Context, preference: TemperaturePreference) {
        prefs(context).edit().putString(KEY_UNIT, preference.prefValue).apply()
    }

    fun resolved(context: Context): ResolvedTemperatureUnit = when (preference(context)) {
        TemperaturePreference.CELSIUS -> ResolvedTemperatureUnit.CELSIUS
        TemperaturePreference.FAHRENHEIT -> ResolvedTemperatureUnit.FAHRENHEIT
        TemperaturePreference.AUTO -> if (AppLanguage.current(context) == AppLocale.PT) {
            ResolvedTemperatureUnit.CELSIUS
        } else {
            ResolvedTemperatureUnit.FAHRENHEIT
        }
    }

    fun celsiusToFahrenheit(celsius: Double): Double = celsius * 9.0 / 5.0 + 32.0

    fun fahrenheitToCelsius(fahrenheit: Double): Double = (fahrenheit - 32.0) * 5.0 / 9.0

    /** Valor armazenado (°C) convertido para a unidade resolvida, arredondado a 1 decimal. */
    fun fromCelsiusForDisplay(celsius: Double, context: Context): Double {
        val value = when (resolved(context)) {
            ResolvedTemperatureUnit.CELSIUS -> celsius
            ResolvedTemperatureUnit.FAHRENHEIT -> celsiusToFahrenheit(celsius)
        }
        return round(value * 10.0) / 10.0
    }

    /** Valor digitado pela usuária (na unidade resolvida) convertido para °C, para persistir. */
    fun toCelsiusForStorage(displayValue: Double, context: Context): Double = when (resolved(context)) {
        ResolvedTemperatureUnit.CELSIUS -> displayValue
        ResolvedTemperatureUnit.FAHRENHEIT -> fahrenheitToCelsius(displayValue)
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
