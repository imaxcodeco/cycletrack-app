package com.seuapp.cycletrack.domain.model.contraceptive

import java.time.LocalDate

/**
 * Método contraceptivo cadastrado pela usuária. Campos comuns a todos os tipos +
 * campos específicos por tipo (nulos/vazios quando não se aplicam — ver
 * [ContraceptiveMethodType]). Nenhuma data futura aqui é inventada pelo app: datas previstas
 * (retirada, próxima aplicação) são sempre informadas ou confirmadas pela usuária.
 */
data class ContraceptiveMethod(
    val id: String,
    val userId: String,
    val type: ContraceptiveMethodType,
    val commercialName: String = "",
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val status: ContraceptiveMethodStatus = ContraceptiveMethodStatus.ACTIVE,
    val notes: String = "",

    // ---- Implante ----
    val armSide: ArmSide? = null,
    val insertionProfessional: String = "",
    val insertionLocation: String = "",
    /** Data prevista de retirada/substituição (implante ou DIU) — sempre manual. */
    val expectedRemovalDate: LocalDate? = null,

    // ---- Pílula ----
    val dosage: String = "",
    val regimen: String = "",

    // ---- Injetável ----
    val lastApplicationDate: LocalDate? = null,
    /** Intervalo em dias entre aplicações, informado pela usuária (nunca um valor fixo embutido). */
    val intervalDays: Int? = null,
    /** = lastApplicationDate + intervalDays, recalculado a cada aplicação registrada. */
    val nextApplicationDate: LocalDate? = null,

    val createdAt: Long = System.currentTimeMillis(),
) {
    val isActive: Boolean get() = status == ContraceptiveMethodStatus.ACTIVE

    /** Dias de uso até hoje (ou até [endDate], se encerrado). */
    fun daysInUse(today: LocalDate = LocalDate.now()): Long {
        val until = endDate ?: today
        return java.time.temporal.ChronoUnit.DAYS.between(startDate, until).coerceAtLeast(0)
    }

    /**
     * Próxima data relevante a destacar na tela principal (retirada prevista ou próxima
     * aplicação) — null se não houver nenhuma informada.
     */
    val nextImportantDate: LocalDate?
        get() = when {
            type.isInjectable -> nextApplicationDate
            type.isImplant || type.isIud -> expectedRemovalDate
            else -> null
        }
}
