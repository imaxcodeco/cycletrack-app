package com.seuapp.cycletrack.domain.model.clinical

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClinicalProfileTest {

    @Test
    fun `suprime alertas de atraso para SOP, perimenopausa ou ciclo irregular`() {
        assertTrue(
            ClinicalProfile("u", conditions = listOf(ClinicalCondition.PCOS)).suppressLateCycleAlerts,
        )
        assertTrue(
            ClinicalProfile("u", conditions = listOf(ClinicalCondition.PERIMENOPAUSE_MENOPAUSE))
                .suppressLateCycleAlerts,
        )
        assertTrue(
            ClinicalProfile("u", irregularCycle = true).suppressLateCycleAlerts,
        )
    }

    @Test
    fun `nao suprime para ciclo regular`() {
        assertFalse(
            ClinicalProfile("u", conditions = listOf(ClinicalCondition.REGULAR_GENERAL))
                .suppressLateCycleAlerts,
        )
        assertFalse(
            ClinicalProfile("u", conditions = listOf(ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS))
                .suppressLateCycleAlerts,
        )
    }
}
