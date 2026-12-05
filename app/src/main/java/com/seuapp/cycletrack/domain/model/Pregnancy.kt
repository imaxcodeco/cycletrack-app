package com.seuapp.cycletrack.domain.model

import androidx.annotation.StringRes
import com.seuapp.cycletrack.R
import java.time.LocalDate

/**
 * Gravidez acompanhada pela usuária. As datas são sempre informadas (ou confirmadas) pela
 * própria usuária: [startDate] é a DUM (data da última menstruação) e [dueDate] é a data
 * provável do parto (DPP). A DPP é pré-preenchida pela regra de Naegele (DUM + 280 dias) como
 * estimativa editável — quem tem data por ultrassom pode sobrescrever. A semana gestacional
 * NÃO é persistida (ficaria desatualizada): é calculada na leitura a partir de [startDate].
 */
data class Pregnancy(
    val id: String,
    val userId: String,
    val startDate: LocalDate,
    val dueDate: LocalDate,
    val status: PregnancyStatus = PregnancyStatus.ACTIVE,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Situação da gravidez. Mantida neutra de propósito: uma gravidez pode terminar de várias
 * formas (parto, perda), então [ENDED] não carrega nenhuma conotação — sem comemoração nem
 * alarme. Espelha o padrão de ContraceptiveMethodStatus.
 */
enum class PregnancyStatus(val key: String, @StringRes val labelRes: Int) {
    ACTIVE("active", R.string.pregnancy_status_active),
    ENDED("ended", R.string.pregnancy_status_ended),
    ;

    companion object {
        fun fromKey(key: String?): PregnancyStatus = entries.firstOrNull { it.key == key } ?: ACTIVE
    }
}

data class PartnerConnection(
    val id: String,
    val userId: String,
    val partnerId: String? = null,
    val partnerName: String = "",
    val inviteCode: String = "",
    val status: String = STATUS_PENDING,
    val shareLevel: String = "none",
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_CONNECTED = "connected"
    }
}
