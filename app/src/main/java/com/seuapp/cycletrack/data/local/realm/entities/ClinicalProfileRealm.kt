package com.seuapp.cycletrack.data.local.realm.entities

import io.realm.RealmObject
import io.realm.annotations.PrimaryKey
import io.realm.annotations.Required

/**
 * Perfil clínico (uma linha por usuário). Entidade NOVA — não altera o schema das
 * entidades existentes, então a migração do Realm é puramente aditiva.
 *
 * As condições são guardadas como CSV de chaves ([ClinicalCondition.key]) para evitar a
 * complexidade de listas primitivas na migração do Realm.
 */
open class ClinicalProfileRealm : RealmObject() {
    @PrimaryKey
    @Required
    var userId: String = ""

    var conditionsCsv: String = ""

    var irregularCycle: Boolean = false

    var updatedAt: Long = System.currentTimeMillis()
}
