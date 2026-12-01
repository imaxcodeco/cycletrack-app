package com.seuapp.cycletrack.data.local.realm.entities

import io.realm.RealmObject
import io.realm.annotations.Index
import io.realm.annotations.PrimaryKey
import io.realm.annotations.Required

/**
 * Método contraceptivo (uma linha por método cadastrado, histórico incluído). Entidade NOVA
 * (migração aditiva — ver [com.seuapp.cycletrack.CycleTrackApplication]). Datas são epochDay;
 * `0L` = não informada. Campos específicos por tipo ficam vazios/zerados quando não se
 * aplicam (mesmo estilo largo e plano de [MedicationRealm]/[ClinicalProfileRealm] — sem
 * relações Realm complexas).
 */
open class ContraceptiveMethodRealm : RealmObject() {
    @PrimaryKey
    @Required
    var id: String = ""

    @Index
    @Required
    var userId: String = ""

    /** Chave de [com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodType]. */
    var typeKey: String = ""

    var commercialName: String = ""

    var startDate: Long = 0L

    var endDate: Long = 0L

    /** Chave de [com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodStatus]. */
    var statusKey: String = "active"

    var notes: String = ""

    // ---- Implante ----
    /** Chave de [com.seuapp.cycletrack.domain.model.contraceptive.ArmSide], ou "" se não informado. */
    var armSideKey: String = ""
    var insertionProfessional: String = ""
    var insertionLocation: String = ""
    var expectedRemovalDate: Long = 0L

    // ---- Pílula ----
    var dosage: String = ""
    var regimen: String = ""

    // ---- Injetável ----
    var lastApplicationDate: Long = 0L

    /** Dias entre aplicações; 0 = não informado. Sempre vem da usuária, nunca de uma tabela fixa. */
    var intervalDays: Int = 0
    var nextApplicationDate: Long = 0L

    var createdAt: Long = System.currentTimeMillis()

    var deletedAt: Long = 0L
}
