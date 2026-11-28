package com.seuapp.cycletrack.domain.model.clinical

/**
 * Taxonomia canônica dos registros clínicos. A tela de registro e o serviço de estatística
 * usam estas constantes como fonte única de verdade: cada sintoma é um
 * [com.seuapp.cycletrack.domain.model.Symptom] com `category` igual a uma das categorias
 * abaixo e `name`/`value`/`severity`/`notes` conforme descrito.
 *
 * Reaproveitar o modelo genérico de Symptom evita alterações de schema para os sintomas
 * condicionais (só o Perfil Clínico e as Medicações precisam de entidades novas).
 */
object ClinicalCatalog {

    // ---- Bloco base (todas as usuárias) ----
    /** Fluxo menstrual do dia. `name` = um de [FLOW_VALUES]. */
    const val CAT_FLOW = "Fluxo menstrual"

    /** Escala de dor do dia (0 a 10) em `value`. */
    const val CAT_PAIN = "Dor"

    /** Uso de analgésico/anti-inflamatório no dia (presença do registro = usou). */
    const val CAT_MEDICATION_TODAY = "Medicação pontual"

    /** Nota livre da paciente no dia, texto em `notes`. */
    const val CAT_NOTE = "Nota"

    // ---- Blocos condicionais ----
    const val CAT_PAIN_LOCATION = "Localização da dor"
    const val CAT_GASTROINTESTINAL = "Gastrointestinal"
    const val CAT_ROUTINE_IMPACT = "Impacto na rotina"
    const val CAT_HORMONAL_SIGNS = "Sinais hormonais/metabólicos"
    const val CAT_CERVICAL_MUCUS = "Muco cervical"

    /** Temperatura basal do dia (°C) em `value`. */
    const val CAT_BASAL_TEMP = "Temperatura basal"

    /** Sintoma emocional; intensidade em `severity` (1 = Leve, 2 = Moderada, 3 = Intensa). */
    const val CAT_EMOTIONAL = "Emocional"

    /** Sintomas vasomotores; para fogachos, a contagem de episódios do dia vai em `value`. */
    const val CAT_VASOMOTOR = "Vasomotor"

    // ---- Valores de fluxo ----
    const val FLOW_NONE = "Nenhum"
    const val FLOW_SPOTTING = "Escape"
    const val FLOW_LIGHT = "Leve"
    const val FLOW_MODERATE = "Moderado"
    const val FLOW_HEAVY = "Intenso"
    const val FLOW_CLOTS = "Coágulos"

    val FLOW_VALUES = listOf(FLOW_NONE, FLOW_SPOTTING, FLOW_LIGHT, FLOW_MODERATE, FLOW_HEAVY, FLOW_CLOTS)

    /** Valores de fluxo que contam como sangramento (qualquer sangramento, inclusive escape). */
    val BLEEDING_FLOW = setOf(FLOW_SPOTTING, FLOW_LIGHT, FLOW_MODERATE, FLOW_HEAVY, FLOW_CLOTS)

    /** Valores de fluxo que contam como menstruação de fato (para duração média do fluxo). */
    val MENSTRUAL_FLOW = setOf(FLOW_LIGHT, FLOW_MODERATE, FLOW_HEAVY, FLOW_CLOTS)

    // ---- Impacto na rotina (valores que indicam crise grave) ----
    const val IMPACT_NORMAL = "Normal"
    const val IMPACT_DIFFICULTY = "Dificuldade para trabalhar/estudar"
    const val IMPACT_MISSED = "Faltei ao trabalho/aula"
    const val IMPACT_ER = "Fui ao pronto-socorro"

    val IMPACT_CRISIS = setOf(IMPACT_MISSED, IMPACT_ER)

    // ---- Limiares de dor ----
    /** Dor a partir da qual o dia entra na matriz de sangramento/dor do relatório. */
    const val PAIN_RELEVANT = 3

    /** Dor a partir da qual conta como dor moderada/intensa nos KPIs. */
    const val PAIN_MODERATE = 5

    /** Dor a partir da qual o dia entra no histórico de crises graves. */
    const val PAIN_CRISIS = 8

    const val PAIN_MIN = 0
    const val PAIN_MAX = 10

    /** Intensidades para sintomas emocionais (severity). */
    const val INTENSITY_MILD = 1
    const val INTENSITY_MODERATE = 2
    const val INTENSITY_SEVERE = 3

    /**
     * Categorias contadas na frequência de sintomas ("Top 5"). São sintomas discretos
     * (chips), não escalas numéricas (dor, temperatura) nem fluxo/notas.
     */
    val FREQUENCY_CATEGORIES = setOf(
        CAT_PAIN_LOCATION,
        CAT_GASTROINTESTINAL,
        CAT_ROUTINE_IMPACT,
        CAT_HORMONAL_SIGNS,
        CAT_CERVICAL_MUCUS,
        CAT_EMOTIONAL,
        CAT_VASOMOTOR,
    )

    /** Nomes neutros/informativos que não contam como "sintoma frequente". */
    val FREQUENCY_EXCLUDED_NAMES = setOf(IMPACT_NORMAL)
}
