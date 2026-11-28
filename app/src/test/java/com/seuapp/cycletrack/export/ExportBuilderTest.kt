package com.seuapp.cycletrack.export

import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.model.UserProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Valida que o JSON de exportação inclui perfil, ciclos e sintomas com datas em ISO.
 */
class ExportBuilderTest {

    @Test
    fun `json inclui perfil, ciclos e sintomas com datas ISO`() {
        val profile = UserProfile(
            id = "u1",
            email = "ana@example.com",
            displayName = "Ana",
            goal = "track",
            averageCycleLength = 28,
            averagePeriodLength = 5,
        )
        val cycle = Cycle.createManual("u1", LocalDate.of(2026, 1, 1), periodLength = 5, previousCycleLength = 28)
        val symptom = Symptom(
            id = "s1",
            userId = "u1",
            date = LocalDate.of(2026, 1, 2),
            name = "Cólica",
            category = "Sintomas",
        )

        val json = ExportBuilder.build(profile, listOf(cycle), listOf(symptom), "2026-01-10T00:00:00Z")

        assertTrue(json.contains("ana@example.com"))
        assertTrue(json.contains("\"startDate\": \"2026-01-01\""))
        assertTrue(json.contains("Cólica"))
        assertTrue(json.contains("\"exportedAt\": \"2026-01-10T00:00:00Z\""))
        assertTrue(json.contains("CycleTrack"))
    }

    @Test
    fun `perfil nulo ainda produz json valido com ciclos e sintomas vazios`() {
        val json = ExportBuilder.build(null, emptyList(), emptyList(), "2026-01-10T00:00:00Z")

        assertTrue(json.contains("\"profile\": null"))
        assertTrue(json.contains("\"cycles\": ["))
        assertFalse(json.contains("startDate"))
    }
}
