package com.seuapp.cycletrack.domain.repository

import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEvent
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod

/** Acesso aos métodos contraceptivos e eventos relacionados. Local-first, como o resto do app. */
interface ContraceptiveRepository {

    suspend fun getMethods(userId: String): List<ContraceptiveMethod>

    suspend fun getActiveMethod(userId: String): ContraceptiveMethod?

    /**
     * Cadastra [newMethod] como ativo. Numa única transação: lê o método ativo atual direto
     * do banco (não de um estado em memória do chamador), encerra-o se houver e registra o
     * evento de troca correspondente, ou registra um evento de início se não havia nenhum
     * método ativo. Nunca deixa um estado parcial (método encerrado sem o novo persistido,
     * ou evento referenciando um método que não foi salvo).
     */
    suspend fun switchActiveMethod(newMethod: ContraceptiveMethod)

    suspend fun upsertMethod(method: ContraceptiveMethod)

    suspend fun deleteMethod(userId: String, id: String)

    suspend fun getEvents(userId: String): List<ContraceptiveEvent>

    suspend fun upsertEvent(event: ContraceptiveEvent)

    suspend fun deleteEvent(userId: String, id: String)

    /** Remove definitivamente métodos e eventos da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String)
}
