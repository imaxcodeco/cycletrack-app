package com.seuapp.cycletrack.data.local.realm.entities

import io.realm.RealmObject
import io.realm.annotations.Index
import io.realm.annotations.PrimaryKey
import io.realm.annotations.Required

/**
 * Evento contraceptivo pontual (troca, aplicação, esquecimento, consulta...). Entidade NOVA
 * (migração aditiva). [date] é epochDay.
 */
open class ContraceptiveEventRealm : RealmObject() {
    @PrimaryKey
    @Required
    var id: String = ""

    @Index
    @Required
    var userId: String = ""

    /** Id do [ContraceptiveMethodRealm] relacionado, ou "" se não houver. */
    var methodId: String = ""

    /** Chave de [com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEventType]. */
    var typeKey: String = ""

    var date: Long = 0L

    var description: String = ""

    var notes: String = ""

    var createdAt: Long = System.currentTimeMillis()

    var deletedAt: Long = 0L
}
