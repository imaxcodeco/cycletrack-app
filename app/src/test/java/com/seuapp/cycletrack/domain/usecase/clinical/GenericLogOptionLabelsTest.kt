package com.seuapp.cycletrack.domain.usecase.clinical

import com.seuapp.cycletrack.domain.model.AppLocale
import org.junit.Assert.assertEquals
import org.junit.Test

class GenericLogOptionLabelsTest {

    @Test
    fun `locale PT devolve a propria chave`() {
        assertEquals("Cólicas", GenericLogOptionLabels.label("Cólicas", AppLocale.PT))
    }

    @Test
    fun `locale EN traduz chaves conhecidas`() {
        assertEquals("Cramps", GenericLogOptionLabels.label("Cólicas", AppLocale.EN))
        assertEquals("Yoga", GenericLogOptionLabels.label("Ioga", AppLocale.EN))
    }

    @Test
    fun `chave sem mapeamento nunca lanca erro`() {
        val legacyKey = "Opção removida do catálogo"
        assertEquals(legacyKey, GenericLogOptionLabels.label(legacyKey, AppLocale.EN))
    }
}
