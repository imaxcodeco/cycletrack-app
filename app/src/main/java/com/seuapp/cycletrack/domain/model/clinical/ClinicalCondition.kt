package com.seuapp.cycletrack.domain.model.clinical

/**
 * Foco clínico da usuária (múltipla escolha). Adapta a tela de registro e o relatório.
 * O [key] é o identificador estável persistido (não traduzir/alterar).
 */
enum class ClinicalCondition(val key: String) {
    REGULAR_GENERAL("regular"),
    ENDOMETRIOSIS_ADENOMYOSIS("endo"),
    PCOS("pcos"),
    PMDD_SEVERE_PMS("pmdd"),
    PERIMENOPAUSE_MENOPAUSE("perimenopause"),
    ;

    companion object {
        fun fromKey(key: String): ClinicalCondition? = entries.firstOrNull { it.key == key }
    }
}
