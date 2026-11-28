package com.seuapp.cycletrack.reminders

import android.content.Context

/**
 * Persiste as preferências de lembrete (ativado + horário) por tipo. Opt-in: tudo começa
 * desativado, então nenhuma notificação é agendada sem a usuária pedir.
 */
class ReminderPrefs(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(type: ReminderType): Boolean =
        prefs.getBoolean(enabledKey(type), false)

    fun setEnabled(type: ReminderType, enabled: Boolean) {
        prefs.edit().putBoolean(enabledKey(type), enabled).apply()
    }

    fun getTime(type: ReminderType): String =
        prefs.getString(timeKey(type), type.defaultTime) ?: type.defaultTime

    fun setTime(type: ReminderType, time: String) {
        prefs.edit().putString(timeKey(type), time).apply()
    }

    private fun enabledKey(type: ReminderType) = "enabled_${type.key}"
    private fun timeKey(type: ReminderType) = "time_${type.key}"

    companion object {
        private const val PREFS_NAME = "cycletrack_reminders"
    }
}
