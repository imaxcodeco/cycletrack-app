package com.seuapp.cycletrack.domain.repository

import com.seuapp.cycletrack.domain.model.PartnerConnection

interface PartnerRepository {
    suspend fun getActivePartner(userId: String): PartnerConnection?
    suspend fun getPartners(userId: String): List<PartnerConnection>
    suspend fun getPartner(userId: String, id: String): PartnerConnection?
    suspend fun upsertPartner(partner: PartnerConnection)

    /** Apaga qualquer conexão existente da usuária e cria [connection], atomicamente
     * (achado V11 da auditoria). */
    suspend fun startInvite(connection: PartnerConnection)

    suspend fun deletePartner(userId: String, id: String)

    /** Remove definitivamente todas as conexões de parceiro (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String)
}
