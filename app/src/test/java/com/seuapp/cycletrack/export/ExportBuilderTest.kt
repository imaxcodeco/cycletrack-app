package com.seuapp.cycletrack.export

import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.model.PartnerConnection
import com.seuapp.cycletrack.domain.model.Symptom
import com.seuapp.cycletrack.domain.model.UserProfile
import com.seuapp.cycletrack.domain.model.Pregnancy
import com.seuapp.cycletrack.domain.model.PregnancyStatus
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.domain.model.clinical.ClinicalProfile
import com.seuapp.cycletrack.domain.model.clinical.Medication
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEvent
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEventType
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodStatus
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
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
        val data = Json.parseToJsonElement(json).jsonObject
        assertEquals(JsonNull, data.getValue("clinicalProfile"))
        for (key in listOf("medications", "pregnancies", "contraceptiveMethods", "contraceptiveEvents", "partners")) {
            assertTrue(data.getValue(key).jsonArray.isEmpty())
        }
    }
    @Test
    fun exportsClinicalRecordsAndLinksHistoricalContraceptiveEvents() {
        val date = LocalDate.of(2026, 1, 1)
        val json = ExportBuilder.build(
            profile = null,
            cycles = emptyList(),
            symptoms = emptyList(),
            exportedAt = "2026-02-01T00:00:00Z",
            clinicalProfile = ClinicalProfile("u1", listOf(ClinicalCondition.PCOS), irregularCycle = true),
            medications = listOf(Medication("m1", "u1", "Medication", startDate = date)),
            pregnancies = listOf(Pregnancy("p1", "u1", date, date.plusDays(280), PregnancyStatus.ENDED)),
            contraceptiveMethods = listOf(ContraceptiveMethod(
                "c1", "u1", ContraceptiveMethodType.PILL_COMBINED, startDate = date,
                status = ContraceptiveMethodStatus.ENDED,
            )),
            contraceptiveEvents = listOf(ContraceptiveEvent("e1", "u1", "c1", ContraceptiveEventType.PILL_TAKEN, date)),
            partners = listOf(PartnerConnection("pt1", "u1", partnerName = "João", status = PartnerConnection.STATUS_CONNECTED)),
        )
        val data = Json.parseToJsonElement(json).jsonObject
        val clinical = data.getValue("clinicalProfile").jsonObject
        assertEquals(ClinicalCondition.PCOS.key, clinical.getValue("conditions").jsonArray.single().jsonPrimitive.content)
        assertEquals(date.toString(), data.getValue("medications").jsonArray.single().jsonObject.getValue("startDate").jsonPrimitive.content)
        assertEquals("ended", data.getValue("pregnancies").jsonArray.single().jsonObject.getValue("status").jsonPrimitive.content)
        val method = data.getValue("contraceptiveMethods").jsonArray.single().jsonObject
        val event = data.getValue("contraceptiveEvents").jsonArray.single().jsonObject
        assertEquals("ended", method.getValue("status").jsonPrimitive.content)
        assertEquals(method.getValue("id"), event.getValue("methodId"))
        // Achado E01 da auditoria: parceiro não podia ficar de fora da exportação completa.
        val partner = data.getValue("partners").jsonArray.single().jsonObject
        assertEquals("João", partner.getValue("partnerName").jsonPrimitive.content)
        assertEquals(PartnerConnection.STATUS_CONNECTED, partner.getValue("status").jsonPrimitive.content)
    }

    @Test
    fun `ciclo exporta notas, origem e sinalizacao de previsao`() {
        val cycle = Cycle.createManual("u1", LocalDate.of(2026, 1, 1), periodLength = 5, previousCycleLength = 28)
            .copy(notes = "Fluxo intenso", isPredicted = true, source = "prediction")

        val json = ExportBuilder.build(null, listOf(cycle), emptyList(), "2026-01-10T00:00:00Z")

        val data = Json.parseToJsonElement(json).jsonObject
        val exported = data.getValue("cycles").jsonArray.single().jsonObject
        assertEquals("Fluxo intenso", exported.getValue("notes").jsonPrimitive.content)
        assertEquals("prediction", exported.getValue("source").jsonPrimitive.content)
        assertTrue(exported.getValue("isPredicted").jsonPrimitive.content.toBoolean())
    }
}
