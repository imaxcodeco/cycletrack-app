package com.seuapp.cycletrack.domain.repository

import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEvent
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod

/** Acesso aos métodos contraceptivos e eventos relacionados. Local-first, como o resto do app. */
interface ContraceptiveRepository {

    suspend fun getMethods(userId: String): List<ContraceptiveMethod>

    suspend fun getActiveMethod(userId: String): ContraceptiveMethod?

    suspend fun upsertMethod(method: ContraceptiveMethod)

    suspend fun deleteMethod(id: String)

    suspend fun getEvents(userId: String): List<ContraceptiveEvent>

    suspend fun upsertEvent(event: ContraceptiveEvent)

    suspend fun deleteEvent(id: String)

    /** Remove definitivamente métodos e eventos da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String)
}
