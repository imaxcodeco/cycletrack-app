package com.seuapp.cycletrack.reminders

import androidx.annotation.StringRes
import com.seuapp.cycletrack.R

/**
 * Tipos de lembrete suportados. Cada um tem um id de notificação próprio, um nome único
 * de trabalho no WorkManager, e textos/horário padrão. O texto do lembrete é resolvido no
 * idioma ativo no momento do agendamento (ver [com.seuapp.cycletrack.reminders.ReminderScheduler]) —
 * fica "congelado" em WorkManager até o próximo reagendamento (comportamento aceitável: o
 * mesmo evento que muda o idioma, a troca manual em Configurações, já reinicia o app).
 */
enum class ReminderType(
    val key: String,
    val notificationId: Int,
    @StringRes val defaultTitleRes: Int,
    @StringRes val defaultTextRes: Int,
    val defaultTime: String,
) {
    PERIOD(
        key = "period",
        notificationId = 1001,
        defaultTitleRes = R.string.reminder_period_title,
        defaultTextRes = R.string.reminder_period_text,
        defaultTime = "09:00",
    ),
    OVULATION(
        key = "ovulation",
        notificationId = 1002,
        defaultTitleRes = R.string.reminder_ovulation_title,
        defaultTextRes = R.string.reminder_ovulation_text,
        defaultTime = "09:00",
    ),
    DAILY_TIP(
        key = "daily_tip",
        notificationId = 1003,
        defaultTitleRes = R.string.reminder_daily_tip_title,
        defaultTextRes = R.string.reminder_daily_tip_text,
        defaultTime = "09:00",
    ),
    CONTRACEPTIVE_INJECTION(
        key = "contraceptive_injection",
        notificationId = 1004,
        defaultTitleRes = R.string.reminder_contraceptive_injection_title,
        defaultTextRes = R.string.reminder_contraceptive_injection_text,
        defaultTime = "09:00",
    ),
    CONTRACEPTIVE_PATCH(
        key = "contraceptive_patch",
        notificationId = 1005,
        defaultTitleRes = R.string.reminder_contraceptive_patch_title,
        defaultTextRes = R.string.reminder_contraceptive_patch_text,
        defaultTime = "09:00",
    ),
    CONTRACEPTIVE_RING(
        key = "contraceptive_ring",
        notificationId = 1006,
        defaultTitleRes = R.string.reminder_contraceptive_ring_title,
        defaultTextRes = R.string.reminder_contraceptive_ring_text,
        defaultTime = "09:00",
    ),
    CONTRACEPTIVE_REMOVAL(
        key = "contraceptive_removal",
        notificationId = 1007,
        defaultTitleRes = R.string.reminder_contraceptive_removal_title,
        defaultTextRes = R.string.reminder_contraceptive_removal_text,
        defaultTime = "09:00",
    ),
    CONTRACEPTIVE_CONSULTATION(
        key = "contraceptive_consultation",
        notificationId = 1008,
        defaultTitleRes = R.string.reminder_contraceptive_consultation_title,
        defaultTextRes = R.string.reminder_contraceptive_consultation_text,
        defaultTime = "09:00",
    ),
    ;

    val uniqueWorkName: String get() = "reminder_$key"

    companion object {
        fun fromKey(key: String?): ReminderType? = entries.firstOrNull { it.key == key }
    }
}
