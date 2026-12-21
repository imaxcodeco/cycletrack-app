package com.seuapp.cycletrack.domain.repository

import com.seuapp.cycletrack.domain.model.Pregnancy

interface PregnancyRepository {
    suspend fun getActivePregnancy(userId: String): Pregnancy?
    suspend fun getPregnancies(userId: String): List<Pregnancy>
    suspend fun getPregnancy(userId: String, id: String): Pregnancy?
    suspend fun upsertPregnancy(pregnancy: Pregnancy)

    /** Encerra qualquer gravidez ACTIVE da usuária e insere [pregnancy] como a nova ativa,
     * atomicamente (achado V02 da auditoria). */
    suspend fun startPregnancy(pregnancy: Pregnancy)

    /** Encerra TODAS as gravidezes ACTIVE da usuária, não só uma por id (achado V02). */
    suspend fun endActivePregnancy(userId: String)

    suspend fun deletePregnancy(userId: String, id: String)

    /** Remove definitivamente todas as gravidezes da usuária (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String)
}
