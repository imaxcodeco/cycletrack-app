package com.seuapp.cycletrack.reminders

import android.content.Context
import com.seuapp.cycletrack.domain.model.Cycle
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orquestra os lembretes: lê as preferências e (re)agenda ou cancela cada tipo. Ponto
 * único de verdade, usado pela tela de Lembretes e após mudanças de ciclo.
 */
@Singleton
class CycleReminderManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val prefs: ReminderPrefs = ReminderPrefs(context)

    /** (Re)agenda lembretes de menstruação e ovulação a partir do ciclo mais recente. */
    fun rescheduleCycleReminders(latest: Cycle?) {
        if (prefs.isEnabled(ReminderType.PERIOD) && latest != null) {
            val nextPeriod = latest.startDate.plusDays(latest.cycleLength.toLong())
            ReminderScheduler.scheduleOneTimeAt(
                context,
                ReminderType.PERIOD,
                nextPeriod.minusDays(PERIOD_LEAD_DAYS),
                prefs.getTime(ReminderType.PERIOD),
            )
        } else {
            ReminderScheduler.cancel(context, ReminderType.PERIOD)
        }

        val fertileStart = latest?.fertileWindowStart
        if (prefs.isEnabled(ReminderType.OVULATION) && fertileStart != null) {
            ReminderScheduler.scheduleOneTimeAt(
                context,
                ReminderType.OVULATION,
                fertileStart,
                prefs.getTime(ReminderType.OVULATION),
            )
        } else {
            ReminderScheduler.cancel(context, ReminderType.OVULATION)
        }
    }

    fun rescheduleDailyTip() {
        if (prefs.isEnabled(ReminderType.DAILY_TIP)) {
            ReminderScheduler.scheduleDaily(context, ReminderType.DAILY_TIP, prefs.getTime(ReminderType.DAILY_TIP))
        } else {
            ReminderScheduler.cancel(context, ReminderType.DAILY_TIP)
        }
    }

    companion object {
        /** Antecedência (dias) do lembrete de menstruação em relação ao período previsto. */
        private const val PERIOD_LEAD_DAYS = 2L
    }
}
