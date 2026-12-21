package com.seuapp.cycletrack.data.repository

import com.seuapp.cycletrack.data.local.realm.dao.SymptomDao
import com.seuapp.cycletrack.data.local.realm.entities.SymptomRealm
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class SymptomRepositoryImpl @Inject constructor(
    private val symptomDao: SymptomDao
) : SymptomRepository {

    override fun getSymptoms(userId: String): Flow<List<Symptom>> = flow {
        emit(symptomDao.getSymptoms(userId).map { it.toDomain() })
    }

    override suspend fun getAllSymptoms(userId: String): List<Symptom> =
        symptomDao.getSymptoms(userId).map { it.toDomain() }

    override suspend fun getSymptom(userId: String, id: String): Symptom? {
        return symptomDao.getSymptom(userId, id)?.toDomain()
    }

    override suspend fun getSymptomsForDate(userId: String, date: Long): List<Symptom> {
        return symptomDao.getSymptomsForDate(userId, date).map { it.toDomain() }
    }

    override suspend fun getSymptomsInRange(userId: String, startEpochDay: Long, endEpochDay: Long): List<Symptom> =
        symptomDao.getSymptomsInRange(userId, startEpochDay, endEpochDay).map { it.toDomain() }

    override suspend fun upsertSymptom(symptom: Symptom) {
        symptomDao.upsertSymptom(symptom.toRealm())
    }

    override suspend fun upsertSymptoms(symptoms: List<Symptom>) {
        symptomDao.upsertSymptoms(symptoms.map { it.toRealm() })
    }

    override suspend fun deleteSymptom(userId: String, id: String) {
        symptomDao.deleteSymptom(userId, id)
    }

    override suspend fun getSymptomCount(userId: String): Int {
        return symptomDao.getSymptomCount(userId)
    }

    override suspend fun hardDeleteAllForUser(userId: String) {
        symptomDao.hardDeleteAllForUser(userId)
    }

    private fun Symptom.toRealm(): SymptomRealm = SymptomRealm().apply {
        this.id = this@toRealm.id
        this.userId = this@toRealm.userId
        this.date = this@toRealm.date.toEpochDay()
        this.category = this@toRealm.category
        this.name = this@toRealm.name
        this.severity = this@toRealm.severity
        this.notes = this@toRealm.notes
        this.value = this@toRealm.value
        this.createdAt = this@toRealm.createdAt
    }

    private fun SymptomRealm.toDomain(): Symptom = Symptom(
        id = this.id,
        userId = this.userId,
        date = LocalDate.ofEpochDay(this.date),
        name = this.name,
        category = this.category,
        severity = this.severity,
        notes = this.notes,
        value = this.value,
        createdAt = this.createdAt
    )
}
