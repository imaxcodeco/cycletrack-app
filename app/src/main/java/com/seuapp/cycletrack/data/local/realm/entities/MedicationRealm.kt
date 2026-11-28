package com.seuapp.cycletrack.data.local.realm.entities

import io.realm.RealmObject
import io.realm.annotations.Index
import io.realm.annotations.PrimaryKey
import io.realm.annotations.Required

/**
 * Medicação/anticoncepcional de uso contínuo. Entidade NOVA (migração aditiva).
 * [startDate] é epochDay; 0 = não informada.
 */
open class MedicationRealm : RealmObject() {
    @PrimaryKey
    @Required
    var id: String = ""

    @Index
    @Required
    var userId: String = ""

    var name: String = ""

    var dosage: String = ""

    var startDate: Long = 0L

    var createdAt: Long = System.currentTimeMillis()

    var deletedAt: Long = 0L
}
