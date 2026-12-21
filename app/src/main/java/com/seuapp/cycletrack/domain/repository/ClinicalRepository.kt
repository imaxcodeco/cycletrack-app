package com.seuapp.cycletrack.domain.repository

import com.seuapp.cycletrack.domain.model.clinical.ClinicalProfile
import com.seuapp.cycletrack.domain.model.clinical.Medication

/**
 * Acesso ao perfil clínico e às medicações de uso contínuo (camada clínica). Local-first,
 * como o restante do app.
 */
interface ClinicalRepository {

    suspend fun getClinicalProfile(userId: String): ClinicalProfile?

    suspend fun upsertClinicalProfile(profile: ClinicalProfile)

    suspend fun getMedications(userId: String): List<Medication>

    suspend fun upsertMedication(medication: Medication)

    suspend fun deleteMedication(userId: String, id: String)

    /** Remove definitivamente perfil clínico e medicações (exclusão de conta/dados — LGPD). */
    suspend fun hardDeleteAllForUser(userId: String)
}
