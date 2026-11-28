package com.seuapp.cycletrack.reminders

/**
 * Tipos de lembrete suportados. Cada um tem um id de notificação próprio, um nome único
 * de trabalho no WorkManager, e textos/horário padrão.
 */
enum class ReminderType(
    val key: String,
    val notificationId: Int,
    val defaultTitle: String,
    val defaultText: String,
    val defaultTime: String,
) {
    PERIOD(
        key = "period",
        notificationId = 1001,
        defaultTitle = "Sua menstruação se aproxima",
        defaultText = "Pelas suas estimativas, o período deve começar em breve.",
        defaultTime = "09:00",
    ),
    OVULATION(
        key = "ovulation",
        notificationId = 1002,
        defaultTitle = "Janela fértil começando",
        defaultText = "Segundo suas estimativas, sua janela fértil está começando.",
        defaultTime = "09:00",
    ),
    DAILY_TIP(
        key = "daily_tip",
        notificationId = 1003,
        defaultTitle = "Dica do dia",
        defaultText = "Abra o CycleTrack para o conteúdo de hoje sobre seu ciclo.",
        defaultTime = "09:00",
    ),
    ;

    val uniqueWorkName: String get() = "reminder_$key"

    companion object {
        fun fromKey(key: String?): ReminderType? = entries.firstOrNull { it.key == key }
    }
}
