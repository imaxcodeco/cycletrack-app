package com.seuapp.cycletrack.reminders

import android.content.Context
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import com.seuapp.cycletrack.domain.usecase.FORECAST_HISTORY_SIZE
import com.seuapp.cycletrack.domain.usecase.forecastCycle
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

/**
 * Orquestra os lembretes: lê as preferências e (re)agenda ou cancela cada tipo. Ponto
 * único de verdade, usado pela tela de Lembretes e após mudanças de ciclo.
 */
@Singleton
class CycleReminderManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clinicalRepository: ClinicalRepository,
    private val userSession: UserSession,
    private val cycleRepository: CycleRepository,
    private val pregnancyRepository: PregnancyRepository,
) {
    val prefs: ReminderPrefs = ReminderPrefs(context)

    private val scheduling = Mutex()

    suspend fun rescheduleCycleReminders() = scheduling.withLock {
        val userId = userSession.authenticatedUserId()
        val dates = try {
            if (userId == null || pregnancyRepository.getActivePregnancy(userId) != null) {
                cycleReminderDates(null, hidePeriod = false)
            } else {
                val cycle = forecastCycle(cycleRepository.getRecentCycles(userId, FORECAST_HISTORY_SIZE))
                val hidePeriod = clinicalRepository.getClinicalProfile(userId)?.suppressLateCycleAlerts == true
                cycleReminderDates(cycle, hidePeriod)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Could not read current cycle reminder dates")
            cycleReminderDates(null, hidePeriod = false)
        }
        try {
            scheduleOrCancel(ReminderType.PERIOD, dates.period)
            scheduleOrCancel(ReminderType.OVULATION, dates.fertileWindow)
        } catch (e: Exception) {
            Timber.e(e, "Could not update cycle reminders")
        }
    }

    private fun scheduleOrCancel(type: ReminderType, date: LocalDate?) {
        if (date != null && prefs.isEnabled(type)) {
            ReminderScheduler.scheduleOneTimeAt(context, type, date, prefs.getTime(type))
        } else {
            ReminderScheduler.cancel(context, type)
        }
    }

    fun rescheduleDailyTip() {
        if (prefs.isEnabled(ReminderType.DAILY_TIP)) {
            ReminderScheduler.scheduleDaily(context, ReminderType.DAILY_TIP, prefs.getTime(ReminderType.DAILY_TIP))
        } else {
            ReminderScheduler.cancel(context, ReminderType.DAILY_TIP)
        }
    }
}

internal data class CycleReminderDates(val period: LocalDate?, val fertileWindow: LocalDate?)

internal fun cycleReminderDates(forecast: Cycle?, hidePeriod: Boolean): CycleReminderDates =
    CycleReminderDates(
        period = if (hidePeriod) null else forecast?.nextPeriodRange()?.start?.minusDays(2),
        fertileWindow = forecast?.fertileWindowStart,
    )
