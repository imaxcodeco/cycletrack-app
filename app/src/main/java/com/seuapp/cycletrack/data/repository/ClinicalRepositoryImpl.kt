package com.seuapp.cycletrack.data.repository

import com.seuapp.cycletrack.data.local.realm.dao.ClinicalProfileDao
import com.seuapp.cycletrack.data.local.realm.dao.MedicationDao
import com.seuapp.cycletrack.data.local.realm.entities.ClinicalProfileRealm
import com.seuapp.cycletrack.data.local.realm.entities.MedicationRealm
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.domain.model.clinical.ClinicalProfile
import com.seuapp.cycletrack.domain.model.clinical.Medication
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
import java.time.LocalDate
import javax.inject.Inject

class ClinicalRepositoryImpl @Inject constructor(
    private val clinicalProfileDao: ClinicalProfileDao,
    private val medicationDao: MedicationDao,
) : ClinicalRepository {

    override suspend fun getClinicalProfile(userId: String): ClinicalProfile? =
        clinicalProfileDao.getProfile(userId)?.toDomain()

    override suspend fun upsertClinicalProfile(profile: ClinicalProfile) {
        clinicalProfileDao.upsertProfile(profile.toRealm())
    }

    override suspend fun getMedications(userId: String): List<Medication> =
        medicationDao.getMedications(userId).map { it.toDomain() }

    override suspend fun upsertMedication(medication: Medication) {
        medicationDao.upsertMedication(medication.toRealm())
    }

    override suspend fun deleteMedication(id: String) {
        medicationDao.deleteMedication(id)
    }

    override suspend fun hardDeleteAllForUser(userId: String) {
        clinicalProfileDao.hardDeleteProfile(userId)
        medicationDao.hardDeleteAllForUser(userId)
    }

    // ---- Mapeamentos ----

    private fun ClinicalProfile.toRealm(): ClinicalProfileRealm {
        val realm = ClinicalProfileRealm()
        realm.userId = this.userId
        realm.conditionsCsv = this.conditions.joinToString(",") { it.key }
        realm.irregularCycle = this.irregularCycle
        realm.updatedAt = this.updatedAt
        return realm
    }

    private fun ClinicalProfileRealm.toDomain(): ClinicalProfile = ClinicalProfile(
        userId = this.userId,
        conditions = this.conditionsCsv
            .split(",")
            .mapNotNull { key -> ClinicalCondition.fromKey(key.trim()) },
        irregularCycle = this.irregularCycle,
        updatedAt = this.updatedAt,
    )

    private fun Medication.toRealm(): MedicationRealm {
        val realm = MedicationRealm()
        realm.id = this.id
        realm.userId = this.userId
        realm.name = this.name
        realm.dosage = this.dosage
        realm.startDate = this.startDate?.toEpochDay() ?: 0L
        realm.createdAt = this.createdAt
        return realm
    }

    private fun MedicationRealm.toDomain(): Medication = Medication(
        id = this.id,
        userId = this.userId,
        name = this.name,
        dosage = this.dosage,
        startDate = if (this.startDate != 0L) LocalDate.ofEpochDay(this.startDate) else null,
        createdAt = this.createdAt,
    )
}
