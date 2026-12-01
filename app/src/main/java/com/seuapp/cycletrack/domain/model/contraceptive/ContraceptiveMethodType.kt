package com.seuapp.cycletrack.domain.model.contraceptive

import androidx.annotation.StringRes
import com.seuapp.cycletrack.R

/**
 * Tipos de método contraceptivo suportados. [key] é a chave estável persistida no Realm —
 * nunca muda, mesmo que o rótulo (`labelRes`) seja retraduzido.
 */
enum class ContraceptiveMethodType(val key: String, @StringRes val labelRes: Int) {
    IMPLANT("implant", R.string.contraceptive_method_implant),
    IUD_COPPER("iud_copper", R.string.contraceptive_method_iud_copper),
    IUD_HORMONAL("iud_hormonal", R.string.contraceptive_method_iud_hormonal),
    PILL_COMBINED("pill_combined", R.string.contraceptive_method_pill_combined),
    PILL_PROGESTIN_ONLY("pill_progestin_only", R.string.contraceptive_method_pill_progestin_only),
    INJECTABLE_MONTHLY("injectable_monthly", R.string.contraceptive_method_injectable_monthly),
    INJECTABLE_QUARTERLY("injectable_quarterly", R.string.contraceptive_method_injectable_quarterly),
    PATCH("patch", R.string.contraceptive_method_patch),
    RING("ring", R.string.contraceptive_method_ring),
    CONDOM("condom", R.string.contraceptive_method_condom),
    DIAPHRAGM("diaphragm", R.string.contraceptive_method_diaphragm),
    NON_HORMONAL_OTHER("non_hormonal_other", R.string.contraceptive_method_non_hormonal_other),
    TUBAL_LIGATION("tubal_ligation", R.string.contraceptive_method_tubal_ligation),
    PARTNER_VASECTOMY("partner_vasectomy", R.string.contraceptive_method_partner_vasectomy),
    OTHER("other", R.string.contraceptive_method_other),
    ;

    /** Grupos usados para decidir quais campos específicos mostrar no formulário/registro. */
    val isImplant: Boolean get() = this == IMPLANT
    val isIud: Boolean get() = this == IUD_COPPER || this == IUD_HORMONAL
    val isPill: Boolean get() = this == PILL_COMBINED || this == PILL_PROGESTIN_ONLY
    val isInjectable: Boolean get() = this == INJECTABLE_MONTHLY || this == INJECTABLE_QUARTERLY
    val isPatch: Boolean get() = this == PATCH
    val isRing: Boolean get() = this == RING

    companion object {
        fun fromKey(key: String?): ContraceptiveMethodType? = entries.firstOrNull { it.key == key }
    }
}

/** Braço de inserção do implante hormonal. */
enum class ArmSide(val key: String, @StringRes val labelRes: Int) {
    LEFT("left", R.string.contraceptive_arm_left),
    RIGHT("right", R.string.contraceptive_arm_right),
    ;

    companion object {
        fun fromKey(key: String?): ArmSide? = entries.firstOrNull { it.key == key }
    }
}

/** Situação atual do método. */
enum class ContraceptiveMethodStatus(val key: String, @StringRes val labelRes: Int) {
    ACTIVE("active", R.string.contraceptive_status_active),
    SUSPENDED("suspended", R.string.contraceptive_status_suspended),
    ENDED("ended", R.string.contraceptive_status_ended),
    ;

    companion object {
        fun fromKey(key: String?): ContraceptiveMethodStatus = entries.firstOrNull { it.key == key } ?: ACTIVE
    }
}
