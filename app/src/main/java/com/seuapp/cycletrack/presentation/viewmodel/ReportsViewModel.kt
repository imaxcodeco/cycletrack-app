package com.seuapp.cycletrack.presentation.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.billing.BillingManager
import com.seuapp.cycletrack.clinical.pdf.ClinicalPdfGenerator
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalReportFormatter
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalReportService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

enum class ReportPeriod(val label: String, val days: Long) {
    LAST_30("Últimos 30 dias", 30),
    LAST_90("Últimos 90 dias", 90),
    LAST_180("Últimos 6 meses", 180),
}

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val reportService: ClinicalReportService,
    private val pdfGenerator: ClinicalPdfGenerator,
    private val billingManager: BillingManager,
) : ViewModel() {

    val isPro = billingManager.isPro

    private val _period = MutableStateFlow(ReportPeriod.LAST_30)
    val period = _period.asStateFlow()

    private val _report = MutableStateFlow<ClinicalReport?>(null)
    val report = _report.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    init {
        billingManager.start()
        generate()
    }

    fun selectPeriod(period: ReportPeriod) {
        if (period == _period.value) return
        _period.value = period
        generate()
    }

    private fun generate() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                val end = LocalDate.now()
                val start = end.minusDays(_period.value.days - 1)
                _report.value = reportService.generate(start, end)
            } catch (e: Exception) {
                Timber.e(e, "Erro ao gerar relatório")
                _report.value = null
            } finally {
                _isLoading.value = false
            }
        }
    }

    /** Escreve o PDF do relatório atual no destino escolhido (chamado fora da main thread). */
    suspend fun writePdf(output: OutputStream) {
        val current = _report.value ?: return
        withContext(Dispatchers.IO) { pdfGenerator.write(current, output) }
    }

    fun csvContent(): String? = _report.value?.let { ClinicalReportFormatter.toCsv(it) }

    fun suggestedPdfName(): String = "relatorio-cycletrack-${Instant.now().epochSecond}.pdf"

    fun suggestedCsvName(): String = "relatorio-cycletrack-${Instant.now().epochSecond}.csv"

    /** Abre o fluxo de compra do Google Play (assinatura Pro). */
    fun startPurchase(activity: Activity) = billingManager.launchPurchase(activity)

    /** Somente debug: libera o Pro sem compra para testar a UI. */
    fun debugGrantPro() = billingManager.debugGrantPro()
}
