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
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import io.realm.Realm
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

class ContraceptiveRepositoryImpl @Inject constructor(
    private val methodDao: ContraceptiveMethodDao,
    private val eventDao: ContraceptiveEventDao,
    private val userSession: UserSession,
) : ContraceptiveRepository {

    override suspend fun getMethods(userId: String): List<ContraceptiveMethod> =
        methodDao.getMethods(userId).mapNotNull { it.toDomain() }

    override suspend fun getActiveMethod(userId: String): ContraceptiveMethod? =
        methodDao.getActiveMethod(userId)?.toDomain()

    override suspend fun switchActiveMethod(newMethod: ContraceptiveMethod) = withContext(Dispatchers.IO) {
        if (userSession.isWriteBlocked(newMethod.userId)) {
            Timber.w("Troca de método contraceptivo bloqueada: usuária em exclusão/logout")
            return@withContext
        }
        try {
            Realm.getDefaultInstance().use { r ->
                r.executeTransaction { tx ->
                    val previous = tx.where(ContraceptiveMethodRealm::class.java)
                        .equalTo("userId", newMethod.userId)
                        .equalTo("statusKey", ContraceptiveMethodStatus.ACTIVE.key)
                        .equalTo("deletedAt", 0L)
                        .notEqualTo("id", newMethod.id)
                        .findFirst()
                    val eventType = if (previous != null) {
                        previous.statusKey = ContraceptiveMethodStatus.ENDED.key
                        previous.endDate = newMethod.startDate.toEpochDay()
                        ContraceptiveEventType.SWITCH
                    } else {
                        ContraceptiveEventType.START
                    }
                    tx.insertOrUpdate(newMethod.toRealm())
                    tx.insertOrUpdate(
                        ContraceptiveEvent(
                            id = UUID.randomUUID().toString(),
                            userId = newMethod.userId,
                            methodId = newMethod.id,
                            type = eventType,
                            date = newMethod.startDate,
                        ).toRealm(),
                    )
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao trocar o método contraceptivo")
            throw e
        }
    }

    override suspend fun upsertMethod(method: ContraceptiveMethod) {
        methodDao.upsertMethod(method.toRealm())
    }

    override suspend fun deleteMethod(userId: String, id: String) {
        methodDao.deleteMethod(userId, id)
    }

    override suspend fun getEvents(userId: String): List<ContraceptiveEvent> =
        eventDao.getEvents(userId).mapNotNull { it.toDomain() }

    override suspend fun upsertEvent(event: ContraceptiveEvent) {
        eventDao.upsertEvent(event.toRealm())
    }

    override suspend fun deleteEvent(userId: String, id: String) {
        eventDao.deleteEvent(userId, id)
    }

    /**
     * Tenta excluir métodos e eventos de forma independente: uma falha num deles não deve
     * impedir a tentativa no outro — ambos são dados sensíveis sob a LGPD.
     */
    override suspend fun hardDeleteAllForUser(userId: String) {
        var firstError: Exception? = null
        try {
            methodDao.hardDeleteAllForUser(userId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            firstError = e
        }
        try {
            eventDao.hardDeleteAllForUser(userId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (firstError == null) firstError = e
        }
        firstError?.let { throw it }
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
