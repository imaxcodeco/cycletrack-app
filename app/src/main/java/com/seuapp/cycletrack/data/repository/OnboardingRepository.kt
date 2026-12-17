package com.seuapp.cycletrack.data.repository

import com.seuapp.cycletrack.data.local.realm.entities.ClinicalProfileRealm
import com.seuapp.cycletrack.data.local.realm.entities.CycleRealm
import com.seuapp.cycletrack.data.local.realm.entities.PregnancyRealm
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Pregnancy
import com.seuapp.cycletrack.domain.model.PregnancyStatus
import com.seuapp.cycletrack.domain.model.UserProfile
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import io.realm.Realm
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OnboardingRepository @Inject constructor() {
    suspend fun save(
        profile: UserProfile,
        cycle: Cycle,
        condition: ClinicalCondition?,
        pregnancy: Pregnancy?,
    ) = withContext(Dispatchers.IO) {
        Realm.getDefaultInstance().use { realm ->
            realm.executeTransaction { transaction ->
                val existingCycle = transaction.where(CycleRealm::class.java)
                    .equalTo("userId", profile.id)
                    .equalTo("startDate", cycle.startDate.toEpochDay())
                    .equalTo("deletedAt", 0L)
                    .findFirst()
                if (existingCycle == null) transaction.insert(cycle.toRealm())

                if (condition != null) {
                    val clinical = transaction.where(ClinicalProfileRealm::class.java)
                        .equalTo("userId", profile.id)
                        .findFirst()
                        ?: transaction.createObject(ClinicalProfileRealm::class.java, profile.id)
                    clinical.conditionsCsv = (clinical.conditionsCsv.split(',').filter { it.isNotEmpty() } + condition.key)
                        .distinct()
                        .joinToString(",")
                    clinical.updatedAt = System.currentTimeMillis()
                }

                if (pregnancy != null) {
                    val activePregnancy = transaction.where(PregnancyRealm::class.java)
                        .equalTo("userId", profile.id)
                        .equalTo("statusKey", PregnancyStatus.ACTIVE.key)
                        .equalTo("deletedAt", 0L)
                        .findFirst()
                    if (activePregnancy == null) transaction.insert(pregnancy.toRealm())
                }

                transaction.insertOrUpdate(profile.toRealm())
            }
        }
    }
}
