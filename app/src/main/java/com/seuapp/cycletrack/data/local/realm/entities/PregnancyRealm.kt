package com.seuapp.cycletrack.data.local.realm.entities

import io.realm.RealmObject
import io.realm.annotations.Index
import io.realm.annotations.PrimaryKey
import io.realm.annotations.Required

/**
 * Gravidez acompanhada (uma linha por gravidez, histórico incluído). Entidade NOVA (migração
 * aditiva — ver [com.seuapp.cycletrack.CycleTrackApplication]). Datas são epochDay; `0L` = não
 * informada. Mesmo estilo largo e plano de [ContraceptiveMethodRealm] — sem relações Realm
 * complexas.
 */
open class PregnancyRealm : RealmObject() {
    @PrimaryKey
    @Required
    var id: String = ""

    @Index
    @Required
    var userId: String = ""

    /** DUM (data da última menstruação). */
    var startDate: Long = 0L

    /** DPP (data provável do parto) — estimativa editável, nunca recalculada à força. */
    var dueDate: Long = 0L

    /** Chave de [com.seuapp.cycletrack.domain.model.PregnancyStatus]. */
    var statusKey: String = "active"

    var createdAt: Long = System.currentTimeMillis()

    var deletedAt: Long = 0L
}
