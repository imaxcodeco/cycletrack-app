package com.seuapp.cycletrack.presentation.viewmodel

import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.PartnerRepository
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import com.seuapp.cycletrack.domain.repository.UserProfileRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ExportViewModelTest {
    private val userId = "uid_exportacao"
    private val cycles = mockk<CycleRepository>()
    private val symptoms = mockk<SymptomRepository>()
    private val profiles = mockk<UserProfileRepository>()
    private val clinical = mockk<ClinicalRepository>()
    private val contraceptives = mockk<ContraceptiveRepository>()
    private val pregnancies = mockk<PregnancyRepository>()
    private val partners = mockk<PartnerRepository>()
    private val session = mockk<UserSession>()
    private val viewModel = ExportViewModel(cycles, symptoms, profiles, clinical, contraceptives, pregnancies, partners, session)

    @Before
    fun setup() {
        every { session.currentUserId() } returns userId
        coEvery { cycles.getAllCycles(userId) } returns emptyList()
        coEvery { symptoms.getAllSymptoms(userId) } returns emptyList()
        coEvery { profiles.getProfile(userId) } returns null
        coEvery { clinical.getClinicalProfile(userId) } returns null
        coEvery { clinical.getMedications(userId) } returns emptyList()
        coEvery { contraceptives.getMethods(userId) } returns emptyList()
        coEvery { contraceptives.getEvents(userId) } returns emptyList()
        coEvery { pregnancies.getPregnancies(userId) } returns emptyList()
        coEvery { partners.getPartners(userId) } returns emptyList()
    }

    @Test
    fun `exporta todas as familias de dados usando o mesmo UID e sem limitar ciclos`() = runTest {
        val history = (0..1000).map { index ->
            Cycle.createManual(userId, LocalDate.of(2026, 1, 1).minusDays(index * 28L), 5)
        }
        coEvery { cycles.getAllCycles(userId) } returns history

        val data = Json.parseToJsonElement(viewModel.generateJson()).jsonObject

        assertEquals(1001, data.getValue("cycles").jsonArray.size)
        assertTrue(data.keys.containsAll(listOf(
            "profile", "cycles", "symptoms", "clinicalProfile", "medications", "pregnancies",
            "contraceptiveMethods", "contraceptiveEvents", "partners",
        )))
        verify(exactly = 1) { session.currentUserId() }
        coVerify(exactly = 1) {
            cycles.getAllCycles(userId)
            symptoms.getAllSymptoms(userId)
            profiles.getProfile(userId)
            clinical.getClinicalProfile(userId)
            clinical.getMedications(userId)
            contraceptives.getMethods(userId)
            contraceptives.getEvents(userId)
            pregnancies.getPregnancies(userId)
            partners.getPartners(userId)
        }
    }

    @Test
    fun `falha de uma fonte interrompe a exportacao e propaga a excecao`() = runTest {
        val failure = IllegalStateException("falha clinica")
        coEvery { clinical.getClinicalProfile(userId) } throws failure

        val result = runCatching { viewModel.generateJson() }

        assertSame(failure, result.exceptionOrNull())
        coVerify(exactly = 0) { partners.getPartners(any()) }
    }
}
