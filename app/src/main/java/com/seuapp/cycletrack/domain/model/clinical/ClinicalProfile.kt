package com.seuapp.cycletrack.domain.model.clinical

/**
 * Perfil clínico da usuária: condições em foco (múltipla escolha) e marcação de ciclo
 * irregular. Mantido separado de [com.seuapp.cycletrack.domain.model.UserProfile] para
 * não alterar o schema existente.
 */
data class ClinicalProfile(
    val userId: String,
    val conditions: List<ClinicalCondition> = emptyList(),
    val irregularCycle: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    /**
     * Quando verdadeiro, o app deve suprimir alertas de "menstruação atrasada" e exibir
     * apenas a contagem neutra do dia do ciclo (regra de negócio para SOP, perimenopausa
     * e ciclos irregulares).
     */
    val suppressLateCycleAlerts: Boolean
        get() = irregularCycle ||
            conditions.contains(ClinicalCondition.PCOS) ||
            conditions.contains(ClinicalCondition.PERIMENOPAUSE_MENOPAUSE)
}
