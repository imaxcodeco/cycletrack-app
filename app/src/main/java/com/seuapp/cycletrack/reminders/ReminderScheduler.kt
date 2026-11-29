package com.seuapp.cycletrack.reminders

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Agenda e cancela lembretes via WorkManager. Usa trabalho periódico diário para a dica
 * do dia e trabalho único para lembretes baseados no ciclo (menstruação/ovulação).
 *
 * Não usa alarme exato: lembretes de saúde toleram a folga do WorkManager, e isso evita
 * a permissão restrita SCHEDULE_EXACT_ALARM/USE_EXACT_ALARM na Play Store.
 */
object ReminderScheduler {

    /** Parseia "HH:mm"; retorna null se inválido. */
    fun parseTime(time: String): LocalTime? = runCatching { LocalTime.parse(time) }.getOrNull()

    /**
     * Delay em ms até a próxima ocorrência de [target] a partir de [nowMillis]: hoje se o
     * horário ainda não passou, senão amanhã.
     */
    fun nextDailyDelayMillis(
        nowMillis: Long,
        zone: ZoneId,
        target: LocalTime,
    ): Long {
        val now = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone)
        var next = now.toLocalDate().atTime(target).atZone(zone)
        if (!next.toInstant().isAfter(now.toInstant())) {
            next = next.plusDays(1)
        }
        return next.toInstant().toEpochMilli() - nowMillis
    }

    /**
     * Delay em ms até [date] no horário [target]. Pode ser negativo se já passou — o
     * chamador deve tratar (não agendar / cancelar).
     */
    fun delayUntilDateMillis(
        nowMillis: Long,
        zone: ZoneId,
        date: LocalDate,
        target: LocalTime,
    ): Long {
        val instant = date.atTime(target).atZone(zone).toInstant()
        return instant.toEpochMilli() - nowMillis
    }

    fun scheduleDaily(context: Context, type: ReminderType, time: String) {
        val target = parseTime(time) ?: return
        val delay = nextDailyDelayMillis(System.currentTimeMillis(), ZoneId.systemDefault(), target)
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(dataFor(type, context.getString(type.defaultTitleRes), context.getString(type.defaultTextRes)))
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            type.uniqueWorkName,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    /**
     * Agenda uma notificação única em [date] no horário [time]. Se já passou, cancela
     * qualquer agendamento existente deste tipo e não agenda nada.
     */
    fun scheduleOneTimeAt(
        context: Context,
        type: ReminderType,
        date: LocalDate,
        time: String,
        title: String = context.getString(type.defaultTitleRes),
        text: String = context.getString(type.defaultTextRes),
    ) {
        val target = parseTime(time) ?: return
        val delay = delayUntilDateMillis(System.currentTimeMillis(), ZoneId.systemDefault(), date, target)
        if (delay <= 0) {
            cancel(context, type)
            return
        }
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(dataFor(type, title, text))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            type.uniqueWorkName,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancel(context: Context, type: ReminderType) {
        WorkManager.getInstance(context).cancelUniqueWork(type.uniqueWorkName)
    }

    private fun dataFor(type: ReminderType, title: String, text: String) = workDataOf(
        ReminderWorker.KEY_TYPE to type.key,
        ReminderWorker.KEY_TITLE to title,
        ReminderWorker.KEY_TEXT to text,
    )
}
