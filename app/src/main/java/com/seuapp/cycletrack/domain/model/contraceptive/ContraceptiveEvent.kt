package com.seuapp.cycletrack.domain.model.contraceptive

import java.time.LocalDate

/** Evento contraceptivo pontual (troca, aplicação, esquecimento, consulta, etc.). */
data class ContraceptiveEvent(
    val id: String,
    val userId: String,
    /** Método relacionado, se houver (alguns eventos, ex. "Outros", podem não ter). */
    val methodId: String? = null,
    val type: ContraceptiveEventType,
    val date: LocalDate,
    val description: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)
