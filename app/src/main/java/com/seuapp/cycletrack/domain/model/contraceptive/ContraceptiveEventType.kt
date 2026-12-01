package com.seuapp.cycletrack.domain.model.contraceptive

import androidx.annotation.StringRes
import com.seuapp.cycletrack.R

/** Tipos de evento contraceptivo (seção "Registro de eventos"). */
enum class ContraceptiveEventType(val key: String, @StringRes val labelRes: Int) {
    START("start", R.string.contraceptive_event_start),
    SWITCH("switch", R.string.contraceptive_event_switch),
    INJECTION("injection", R.string.contraceptive_event_injection),
    IUD_INSERTION("iud_insertion", R.string.contraceptive_event_iud_insertion),
    IMPLANT_INSERTION("implant_insertion", R.string.contraceptive_event_implant_insertion),
    IUD_REMOVAL("iud_removal", R.string.contraceptive_event_iud_removal),
    IMPLANT_REMOVAL("implant_removal", R.string.contraceptive_event_implant_removal),
    PILL_TAKEN("pill_taken", R.string.contraceptive_event_pill_taken),
    PILL_MISSED("pill_missed", R.string.contraceptive_event_pill_missed),
    PILL_INTERRUPTION("pill_interruption", R.string.contraceptive_event_pill_interruption),
    CONSULTATION("consultation", R.string.contraceptive_event_consultation),
    OTHER("other", R.string.contraceptive_event_other),
    ;

    companion object {
        fun fromKey(key: String?): ContraceptiveEventType? = entries.firstOrNull { it.key == key }
    }
}
