package com.seuapp.cycletrack.domain.usecase.clinical

import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * A invariante central desta classe: a chave estável persistida (sempre em português)
 * nunca muda — só o texto exibido é traduzido em EN, e some_label(key, PT) é sempre a
 * própria chave. Uma chave desconhecida (dado legado) não deve lançar erro.
 */
class ClinicalOptionLabelsTest {

    @Test
    fun `locale PT devolve a propria chave`() {
        assertEquals(ClinicalCatalog.FLOW_SPOTTING, ClinicalOptionLabels.label(ClinicalCatalog.FLOW_SPOTTING, AppLocale.PT))
        assertEquals(ClinicalCatalog.IMPACT_ER, ClinicalOptionLabels.label(ClinicalCatalog.IMPACT_ER, AppLocale.PT))
    }

    @Test
    fun `locale EN traduz as chaves do catalogo`() {
        assertEquals("Spotting", ClinicalOptionLabels.label(ClinicalCatalog.FLOW_SPOTTING, AppLocale.EN))
        assertEquals("Went to the ER", ClinicalOptionLabels.label(ClinicalCatalog.IMPACT_ER, AppLocale.EN))
        assertEquals("Hot flashes", ClinicalOptionLabels.label("Fogachos / Ondas de calor", AppLocale.EN))
    }

    @Test
    fun `chave sem mapeamento (dado legado) nunca lanca erro, devolve a propria chave`() {
        val legacyKey = "Categoria antiga removida"
        assertEquals(legacyKey, ClinicalOptionLabels.label(legacyKey, AppLocale.PT))
        assertEquals(legacyKey, ClinicalOptionLabels.label(legacyKey, AppLocale.EN))
    }

    @Test
    fun `cada entrada do catalogo de fluxo traduz para um rotulo diferente em EN`() {
        ClinicalCatalog.FLOW_VALUES.forEach { key ->
            assertNotEquals(key, ClinicalOptionLabels.label(key, AppLocale.EN))
        }
    }
}
