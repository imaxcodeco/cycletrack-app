package com.seuapp.cycletrack.presentation.viewmodel

import android.content.Context
import android.content.SharedPreferences
import com.seuapp.cycletrack.billing.BillingManager
import com.seuapp.cycletrack.clinical.pdf.ClinicalPdfGenerator
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReportInput
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalReportCalculator
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalReportService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val service = mockk<ClinicalReportService>()
    private val pdf = mockk<ClinicalPdfGenerator>()
    private val pro = MutableStateFlow(true)
    private val billing = mockk<BillingManager>(relaxed = true)
    private val context = mockk<Context>()
    private lateinit var viewModel: ReportsViewModel
    private val today = LocalDate.now()

    private fun report(start: LocalDate, end: LocalDate): ClinicalReport = ClinicalReportCalculator.build(
        ClinicalReportInput(start, end, emptyList(), false, emptyList(), emptyList(), emptyList()),
        today = today,
    )

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        every { billing.isPro } returns pro.asStateFlow()
        val prefs = mockk<SharedPreferences>()
        every { prefs.getString("app_language", null) } returns "pt"
        every { context.getSharedPreferences("cycletrack_prefs", Context.MODE_PRIVATE) } returns prefs
        coEvery { service.generate(any(), any()) } coAnswers { report(firstArg(), secondArg()) }
        viewModel = ReportsViewModel(service, pdf, billing, context)
    }

    @After
    fun cleanup() {
        Dispatchers.resetMain()
    }

    @Test
    fun `selecao mais recente cancela a geracao anterior ainda em andamento`() = runTest(dispatcher) {
        advanceUntilIdle()
        val oldStart = today.minusDays(89)
        val latestStart = today.minusDays(179)
        coEvery { service.generate(oldStart, today) } coAnswers {
            delay(1000)
            report(oldStart, today)
        }
        viewModel.selectPeriod(ReportPeriod.LAST_90)
        runCurrent()
        assertTrue(viewModel.isLoading.value)
        viewModel.selectPeriod(ReportPeriod.LAST_180)
        advanceUntilIdle()

        assertEquals(ReportPeriod.LAST_180, viewModel.period.value)
        assertEquals(latestStart, viewModel.report.value?.periodStart)
        assertEquals(today, viewModel.report.value?.periodEnd)
        assertFalse(viewModel.isLoading.value)
        coVerify(exactly = 1) { service.generate(oldStart, today) }
        coVerify(exactly = 1) { service.generate(latestStart, today) }
    }

    @Test
    fun `duas selecoes personalizadas futuras ficam limitadas a hoje`() = runTest(dispatcher) {
        advanceUntilIdle()
        viewModel.selectCustomRange(today.minusDays(20), today.minusDays(10))
        viewModel.selectCustomRange(today.plusDays(3), today.plusDays(1))
        advanceUntilIdle()

        assertEquals(today to today, viewModel.customRange.value)
        assertEquals(today, viewModel.report.value?.periodStart)
        assertEquals(today, viewModel.report.value?.periodEnd)
        coVerify(exactly = 1) { service.generate(today, today) }
        coVerify(exactly = 0) { service.generate(today.minusDays(20), today.minusDays(10)) }
    }

    @Test
    fun `snapshot permanece no periodo escolhido e novas exportacoes exigem Pro`() = runTest(dispatcher) {
        advanceUntilIdle()
        val loaded = checkNotNull(viewModel.report.value)
        val snapshot = viewModel.snapshotReportForExport()
        assertSame(loaded, snapshot)
        viewModel.selectPeriod(ReportPeriod.LAST_90)
        advanceUntilIdle()
        assertEquals(today.minusDays(29), snapshot?.periodStart)
        assertEquals(today.minusDays(89), viewModel.report.value?.periodStart)

        pro.value = false
        assertNull(viewModel.snapshotReportForExport())
        assertEquals(today.minusDays(89), viewModel.report.value?.periodStart)
    }

    @Test
    fun `falha na fonte limpa relatorio anterior e impede novo snapshot`() = runTest(dispatcher) {
        advanceUntilIdle()
        checkNotNull(viewModel.report.value)
        coEvery { service.generate(any(), any()) } throws IllegalStateException("fonte indisponivel")
        viewModel.selectPeriod(ReportPeriod.LAST_90)
        advanceUntilIdle()
        assertNull(viewModel.report.value)
        assertNull(viewModel.snapshotReportForExport())
        assertFalse(viewModel.isLoading.value)
    }

    @Test
    fun `PDF sinaliza erro com destino ou snapshot nulo`() = runTest(dispatcher) {
        advanceUntilIdle()
        viewModel.writePdf(null, checkNotNull(viewModel.snapshotReportForExport()))
        assertTrue(viewModel.exportError.value)
        viewModel.consumeExportError()
        assertFalse(viewModel.exportError.value)
        viewModel.writePdf(ByteArrayOutputStream(), null)
        assertTrue(viewModel.exportError.value)
        verify(exactly = 0) { pdf.write(any(), any()) }
    }

    @Test
    fun `CSV sinaliza erro com destino ou snapshot nulo`() = runTest(dispatcher) {
        advanceUntilIdle()
        viewModel.writeCsv(null, checkNotNull(viewModel.snapshotReportForExport()))
        assertTrue(viewModel.exportError.value)
        viewModel.consumeExportError()
        assertFalse(viewModel.exportError.value)
        val output = ByteArrayOutputStream()
        viewModel.writeCsv(output, null)
        assertTrue(viewModel.exportError.value)
        assertEquals(0, output.size())
    }

    @Test
    fun `falhas de escrita PDF e CSV ficam visiveis sem propagar excecao`() = runTest(dispatcher) {
        advanceUntilIdle()
        val snapshot = checkNotNull(viewModel.snapshotReportForExport())
        every { pdf.write(any(), any()) } throws IOException("sem espaco")
        viewModel.writePdf(ByteArrayOutputStream(), snapshot)
        assertTrue(viewModel.exportError.value)

        viewModel.consumeExportError()
        val output = object : OutputStream() {
            override fun write(b: Int) { throw IOException("sem espaco") }
        }
        viewModel.writeCsv(output, snapshot)
        assertTrue(viewModel.exportError.value)
    }
}
