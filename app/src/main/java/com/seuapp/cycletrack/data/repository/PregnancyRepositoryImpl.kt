package com.seuapp.cycletrack.data.repository

import com.seuapp.cycletrack.data.local.realm.dao.PregnancyDao
import com.seuapp.cycletrack.data.local.realm.entities.PregnancyRealm
import com.seuapp.cycletrack.domain.model.Pregnancy
import com.seuapp.cycletrack.domain.model.PregnancyStatus
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import java.time.LocalDate
import javax.inject.Inject

class PregnancyRepositoryImpl @Inject constructor(
    private val dao: PregnancyDao,
) : PregnancyRepository {

    override suspend fun getActivePregnancy(userId: String): Pregnancy? =
        dao.getActivePregnancy(userId)?.toDomain()

    override suspend fun getPregnancies(userId: String): List<Pregnancy> =
        dao.getPregnancies(userId).map { it.toDomain() }

    override suspend fun getPregnancy(userId: String, id: String): Pregnancy? =
        dao.getPregnancy(userId, id)?.toDomain()

    override suspend fun upsertPregnancy(pregnancy: Pregnancy) {
        dao.upsertPregnancy(pregnancy.toRealm())
    }

    override suspend fun startPregnancy(pregnancy: Pregnancy) {
        dao.startPregnancy(pregnancy.toRealm())
    }

    override suspend fun endActivePregnancy(userId: String) {
        dao.endActivePregnancy(userId)
    }

    override suspend fun deletePregnancy(userId: String, id: String) {
        dao.deletePregnancy(userId, id)
    }

    override suspend fun hardDeleteAllForUser(userId: String) {
        dao.hardDeleteAllForUser(userId)
    }

    private fun PregnancyRealm.toDomain(): Pregnancy = Pregnancy(
        id = id,
        userId = userId,
        startDate = LocalDate.ofEpochDay(startDate),
        dueDate = LocalDate.ofEpochDay(dueDate),
        status = PregnancyStatus.fromKey(statusKey),
        createdAt = createdAt,
    )
}

internal fun Pregnancy.toRealm(): PregnancyRealm {
    val realm = PregnancyRealm()
    realm.id = id
    realm.userId = userId
    realm.startDate = startDate.toEpochDay()
    realm.dueDate = dueDate.toEpochDay()
    realm.statusKey = status.key
    realm.createdAt = createdAt
    return realm
}
