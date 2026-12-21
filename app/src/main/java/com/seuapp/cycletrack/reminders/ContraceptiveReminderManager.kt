package com.seuapp.cycletrack.reminders

import android.content.Context
import com.seuapp.cycletrack.data.session.UserSession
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
    private val userSession: UserSession,
) {
    // Achado L03 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): por UID, e
    // computado por acesso — ver comentário equivalente em CycleReminderManager.
    val prefs: ReminderPrefs get() = ReminderPrefs(context, userSession.currentUserId())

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
        val userId = userSession.currentUserId()
        if (applicable && prefs.isEnabled(type) && date != null) {
            ReminderScheduler.scheduleOneTimeAt(context, userId, type, date, prefs.getTime(type))
        } else {
            ReminderScheduler.cancel(context, userId, type)
        }
    }

    fun cancelAll() {
        val userId = userSession.currentUserId()
        allTypes.forEach { ReminderScheduler.cancel(context, userId, it) }
    }

    /** Consulta agendada manualmente pela usuária (data livre, não derivada do método). */
    fun scheduleConsultation(date: java.time.LocalDate) {
        if (prefs.isEnabled(ReminderType.CONTRACEPTIVE_CONSULTATION)) {
            ReminderScheduler.scheduleOneTimeAt(
                context,
                userSession.currentUserId(),
                ReminderType.CONTRACEPTIVE_CONSULTATION,
                date,
                prefs.getTime(ReminderType.CONTRACEPTIVE_CONSULTATION),
            )
        }
    }

    fun cancelConsultation() {
        ReminderScheduler.cancel(context, userSession.currentUserId(), ReminderType.CONTRACEPTIVE_CONSULTATION)
    }
}
