package com.seuapp.cycletrack.reminders

import android.content.Context
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * (Re)agenda os lembretes de método contraceptivo a partir dos dados que a própria usuária
 * informou (próxima aplicação, data prevista de retirada) — nunca uma data inventada pelo
 * app. Mesmo papel de [CycleReminderManager], mas para os eventos do método contraceptivo.
 */
@Singleton
class ContraceptiveReminderManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val prefs: ReminderPrefs = ReminderPrefs(context)

    private val allTypes = listOf(
        ReminderType.CONTRACEPTIVE_INJECTION,
        ReminderType.CONTRACEPTIVE_PATCH,
        ReminderType.CONTRACEPTIVE_RING,
        ReminderType.CONTRACEPTIVE_REMOVAL,
    )

    /** Reagenda (ou cancela, se desligado/sem data) os lembretes aplicáveis ao [method]. */
    fun rescheduleForMethod(method: ContraceptiveMethod?) {
        if (method == null || !method.isActive) {
            cancelAll()
            return
        }

        scheduleOrCancel(ReminderType.CONTRACEPTIVE_INJECTION, method.type.isInjectable, method.nextApplicationDate)
        scheduleOrCancel(ReminderType.CONTRACEPTIVE_PATCH, method.type.isPatch, method.nextApplicationDate)
        scheduleOrCancel(ReminderType.CONTRACEPTIVE_RING, method.type.isRing, method.nextApplicationDate)
        scheduleOrCancel(
            ReminderType.CONTRACEPTIVE_REMOVAL,
            method.type.isImplant || method.type.isIud,
            method.expectedRemovalDate,
        )
    }

    private fun scheduleOrCancel(type: ReminderType, applicable: Boolean, date: java.time.LocalDate?) {
        if (applicable && prefs.isEnabled(type) && date != null) {
            ReminderScheduler.scheduleOneTimeAt(context, type, date, prefs.getTime(type))
        } else {
            ReminderScheduler.cancel(context, type)
        }
    }

    fun cancelAll() {
        allTypes.forEach { ReminderScheduler.cancel(context, it) }
    }

    /** Consulta agendada manualmente pela usuária (data livre, não derivada do método). */
    fun scheduleConsultation(date: java.time.LocalDate) {
        if (prefs.isEnabled(ReminderType.CONTRACEPTIVE_CONSULTATION)) {
            ReminderScheduler.scheduleOneTimeAt(
                context,
                ReminderType.CONTRACEPTIVE_CONSULTATION,
                date,
                prefs.getTime(ReminderType.CONTRACEPTIVE_CONSULTATION),
            )
        }
    }

    fun cancelConsultation() {
        ReminderScheduler.cancel(context, ReminderType.CONTRACEPTIVE_CONSULTATION)
    }
}
