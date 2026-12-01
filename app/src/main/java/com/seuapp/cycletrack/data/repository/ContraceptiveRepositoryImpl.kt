package com.seuapp.cycletrack.data.repository

import com.seuapp.cycletrack.data.local.realm.dao.ContraceptiveEventDao
import com.seuapp.cycletrack.data.local.realm.dao.ContraceptiveMethodDao
import com.seuapp.cycletrack.data.local.realm.entities.ContraceptiveEventRealm
import com.seuapp.cycletrack.data.local.realm.entities.ContraceptiveMethodRealm
import com.seuapp.cycletrack.domain.model.contraceptive.ArmSide
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEvent
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEventType
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodStatus
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodType
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import java.time.LocalDate
import javax.inject.Inject

class ContraceptiveRepositoryImpl @Inject constructor(
    private val methodDao: ContraceptiveMethodDao,
    private val eventDao: ContraceptiveEventDao,
) : ContraceptiveRepository {

    override suspend fun getMethods(userId: String): List<ContraceptiveMethod> =
        methodDao.getMethods(userId).mapNotNull { it.toDomain() }

    override suspend fun getActiveMethod(userId: String): ContraceptiveMethod? =
        methodDao.getActiveMethod(userId)?.toDomain()

    override suspend fun upsertMethod(method: ContraceptiveMethod) {
        methodDao.upsertMethod(method.toRealm())
    }

    override suspend fun deleteMethod(id: String) {
        methodDao.deleteMethod(id)
    }

    override suspend fun getEvents(userId: String): List<ContraceptiveEvent> =
        eventDao.getEvents(userId).mapNotNull { it.toDomain() }

    override suspend fun upsertEvent(event: ContraceptiveEvent) {
        eventDao.upsertEvent(event.toRealm())
    }

    override suspend fun deleteEvent(id: String) {
        eventDao.deleteEvent(id)
    }

    override suspend fun hardDeleteAllForUser(userId: String) {
        methodDao.hardDeleteAllForUser(userId)
        eventDao.hardDeleteAllForUser(userId)
    }

    // ---- Mapeamentos ----

    private fun ContraceptiveMethod.toRealm(): ContraceptiveMethodRealm {
        val realm = ContraceptiveMethodRealm()
        realm.id = id
        realm.userId = userId
        realm.typeKey = type.key
        realm.commercialName = commercialName
        realm.startDate = startDate.toEpochDay()
        realm.endDate = endDate?.toEpochDay() ?: 0L
        realm.statusKey = status.key
        realm.notes = notes
        realm.armSideKey = armSide?.key ?: ""
        realm.insertionProfessional = insertionProfessional
        realm.insertionLocation = insertionLocation
        realm.expectedRemovalDate = expectedRemovalDate?.toEpochDay() ?: 0L
        realm.dosage = dosage
        realm.regimen = regimen
        realm.lastApplicationDate = lastApplicationDate?.toEpochDay() ?: 0L
        realm.intervalDays = intervalDays ?: 0
        realm.nextApplicationDate = nextApplicationDate?.toEpochDay() ?: 0L
        realm.createdAt = createdAt
        return realm
    }

    /** Null se o typeKey persistido não corresponder a nenhum tipo conhecido (dado corrompido). */
    private fun ContraceptiveMethodRealm.toDomain(): ContraceptiveMethod? {
        val type = ContraceptiveMethodType.fromKey(typeKey) ?: return null
        return ContraceptiveMethod(
            id = id,
            userId = userId,
            type = type,
            commercialName = commercialName,
            startDate = LocalDate.ofEpochDay(startDate),
            endDate = endDate.takeIf { it != 0L }?.let { LocalDate.ofEpochDay(it) },
            status = ContraceptiveMethodStatus.fromKey(statusKey),
            notes = notes,
            armSide = ArmSide.fromKey(armSideKey),
            insertionProfessional = insertionProfessional,
            insertionLocation = insertionLocation,
            expectedRemovalDate = expectedRemovalDate.takeIf { it != 0L }?.let { LocalDate.ofEpochDay(it) },
            dosage = dosage,
            regimen = regimen,
            lastApplicationDate = lastApplicationDate.takeIf { it != 0L }?.let { LocalDate.ofEpochDay(it) },
            intervalDays = intervalDays.takeIf { it != 0 },
            nextApplicationDate = nextApplicationDate.takeIf { it != 0L }?.let { LocalDate.ofEpochDay(it) },
            createdAt = createdAt,
        )
    }

    private fun ContraceptiveEvent.toRealm(): ContraceptiveEventRealm {
        val realm = ContraceptiveEventRealm()
        realm.id = id
        realm.userId = userId
        realm.methodId = methodId ?: ""
        realm.typeKey = type.key
        realm.date = date.toEpochDay()
        realm.description = description
        realm.notes = notes
        realm.createdAt = createdAt
        return realm
    }

    private fun ContraceptiveEventRealm.toDomain(): ContraceptiveEvent? {
        val type = ContraceptiveEventType.fromKey(typeKey) ?: return null
        return ContraceptiveEvent(
            id = id,
            userId = userId,
            methodId = methodId.takeIf { it.isNotBlank() },
            type = type,
            date = LocalDate.ofEpochDay(date),
            description = description,
            notes = notes,
            createdAt = createdAt,
        )
    }
}
