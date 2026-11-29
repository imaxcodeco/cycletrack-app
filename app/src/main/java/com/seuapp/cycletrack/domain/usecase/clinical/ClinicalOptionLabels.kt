package com.seuapp.cycletrack.domain.usecase.clinical

import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCatalog

/**
 * Traduz para exibição as chaves estáveis persistidas no Realm (fluxo, impacto na rotina e
 * opções dos blocos condicionais de [ClinicalCatalog]/`LoggingScreen`). As chaves em si
 * **nunca** mudam — permanecem em português como identificador interno — apenas o texto
 * mostrado na UI e no PDF/CSV é traduzido. Isso preserva dados já salvos e a lógica de
 * [ClinicalReportCalculator], que compara contra essas mesmas chaves.
 *
 * Uma chave sem entrada no mapa (dado legado ou uma das categorias genéricas de registro
 * ainda não mapeadas) é devolvida sem alteração — nunca lança erro.
 */
object ClinicalOptionLabels {

    fun label(key: String, locale: AppLocale): String {
        if (locale == AppLocale.PT) return key
        return enToPt.entries.firstOrNull { it.value == key }?.key ?: key
    }

    /** Lista já traduzida, preservando a ordem original. */
    fun labels(keys: List<String>, locale: AppLocale): List<String> = keys.map { label(it, locale) }

    // Mapa único inglês -> português (chave persistida). `label` busca por valor para EN.
    private val enToPt: Map<String, String> = buildMap {
        // ---- Fluxo menstrual ----
        put("None", ClinicalCatalog.FLOW_NONE)
        put("Spotting", ClinicalCatalog.FLOW_SPOTTING)
        put("Light", ClinicalCatalog.FLOW_LIGHT)
        put("Moderate", ClinicalCatalog.FLOW_MODERATE)
        put("Heavy", ClinicalCatalog.FLOW_HEAVY)
        put("Clots", ClinicalCatalog.FLOW_CLOTS)

        // ---- Impacto na rotina ----
        put("Normal", ClinicalCatalog.IMPACT_NORMAL)
        put("Difficulty working/studying", ClinicalCatalog.IMPACT_DIFFICULTY)
        put("Missed work/school", ClinicalCatalog.IMPACT_MISSED)
        put("Went to the ER", ClinicalCatalog.IMPACT_ER)

        // ---- Localização da dor (Endometriose) ----
        put("Pelvic", "Pélvica")
        put("Lower back", "Lombar")
        put("Intestinal / with bowel movements", "Intestinal / ao evacuar")
        put("Urinary / when urinating", "Urinária / ao urinar")
        put("During/after sex (dyspareunia)", "Durante/após relação (dispareunia)")

        // ---- Gastrointestinal (Endometriose) ----
        put("Severe abdominal bloating (Endo belly)", "Inchaço abdominal severo (Endo belly)")
        put("Nausea", "Náusea")
        put("Diarrhea", "Diarreia")
        put("Constipation", "Constipação")

        // ---- Sinais hormonais/metabólicos (SOP/PCOS) ----
        put("Inflammatory acne", "Acne inflamatória")
        put("Hair loss", "Queda de cabelo")
        put("Excess oiliness", "Oleosidade excessiva")
        put("Extreme fatigue", "Fadiga extrema")
        put("Sugar cravings", "Compulsão por doces")

        // ---- Muco cervical (SOP/PCOS) ----
        put("Dry", "Seco")
        put("Sticky", "Pegajoso")
        put("Creamy", "Cremoso")
        put("Egg white", "Clara de ovo")

        // ---- Sintomas emocionais (TDPM/PMDD) ----
        put("Acute anxiety", "Ansiedade aguda")
        put("Irritability / Anger", "Irritabilidade / Raiva")
        put("Deep sadness / Easy crying", "Tristeza profunda / Choro fácil")
        put("Insomnia", "Insônia")
        put("Brain fog", "Névoa mental (brain fog)")

        // ---- Sintomas vasomotores (Perimenopausa) ----
        put("Hot flashes", "Fogachos / Ondas de calor")
        put("Night sweats", "Suores noturnos")
        put("Vaginal dryness", "Secura vaginal")
        put("Palpitations", "Palpitações")
    }
}
