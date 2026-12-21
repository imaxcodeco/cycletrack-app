package com.seuapp.cycletrack.reminders

import android.content.Context

/**
 * Persiste as preferências de lembrete (ativado + horário) por tipo e por usuária. Opt-in:
 * tudo começa desativado, então nenhuma notificação é agendada sem a usuária pedir.
 *
 * Achado L03 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): antes, o arquivo de
 * preferências era global (mesmo nome para qualquer usuária no aparelho) — se A ativasse um
 * lembrete e saísse, B herdaria essa preferência ao entrar. Agora o arquivo é por [userId].
 */
class ReminderPrefs(context: Context, userId: String) {

    private val prefs = context.getSharedPreferences("$PREFS_NAME.$userId", Context.MODE_PRIVATE)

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
