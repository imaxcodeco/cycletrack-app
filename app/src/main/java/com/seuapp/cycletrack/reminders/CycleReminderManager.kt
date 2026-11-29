package com.seuapp.cycletrack.reminders

import android.content.Context
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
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
    private val clinicalRepository: ClinicalRepository,
    private val userSession: UserSession,
) {
    val prefs: ReminderPrefs = ReminderPrefs(context)

    /**
     * (Re)agenda lembretes de menstruação e ovulação a partir do ciclo mais recente.
     *
     * Regra clínica: para SOP, perimenopausa ou ciclo irregular, a previsão de "próxima
     * menstruação" não é confiável, então o push de aproximação do período é suprimido —
     * coerente com a Home, que também oculta o alerta de atraso nesses perfis.
     */
    suspend fun rescheduleCycleReminders(latest: Cycle?) {
        val suppressPeriodPrediction = runCatching {
            clinicalRepository.getClinicalProfile(userSession.currentUserId())?.suppressLateCycleAlerts
        }.getOrNull() ?: false

        if (prefs.isEnabled(ReminderType.PERIOD) && latest != null && !suppressPeriodPrediction) {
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
