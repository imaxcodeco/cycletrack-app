package com.seuapp.cycletrack.presentation.viewmodel

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.billing.BillingManager
import com.seuapp.cycletrack.clinical.pdf.ClinicalPdfGenerator
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalReportFormatter
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalReportService
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.util.AppLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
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

enum class ReportPeriod(@StringRes val labelRes: Int, val days: Long) {
    LAST_30(R.string.report_period_last_30, 30),
    LAST_90(R.string.report_period_last_90, 90),
    LAST_180(R.string.report_period_last_180, 180),
}

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val reportService: ClinicalReportService,
    private val pdfGenerator: ClinicalPdfGenerator,
    private val billingManager: BillingManager,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val isPro = billingManager.isPro

    private val _period = MutableStateFlow(ReportPeriod.LAST_30)
    val period = _period.asStateFlow()

    /** Intervalo personalizado (início, fim) quando a usuária escolhe "Personalizado". */
    private val _customRange = MutableStateFlow<Pair<LocalDate, LocalDate>?>(null)
    val customRange = _customRange.asStateFlow()

    private val _report = MutableStateFlow<ClinicalReport?>(null)
    val report = _report.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    // Achado E03 [CRÍTICO] da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): a
    // tela não tinha nenhum estado de erro para exportação — uma falha de I/O (SAF revogado,
    // sem espaço) saía sem tratamento da coroutine da UI e derrubava o processo.
    private val _exportError = MutableStateFlow(false)
    val exportError = _exportError.asStateFlow()

    fun consumeExportError() {
        _exportError.value = false
    }

    init {
        billingManager.start()
        generate()
    }

    fun selectPeriod(period: ReportPeriod) {
        if (period == _period.value && _customRange.value == null) return
        _customRange.value = null
        _period.value = period
        generate()
    }

    /** Define um intervalo personalizado. Normaliza a ordem e ignora datas futuras. */
    fun selectCustomRange(first: LocalDate, second: LocalDate) {
        val today = LocalDate.now()
        val start = minOf(first, second)
        val end = minOf(maxOf(first, second), today)
        _customRange.value = start to end
        generate()
    }

    private fun generate() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                val (start, end) = _customRange.value ?: run {
                    val e = LocalDate.now()
                    e.minusDays(_period.value.days - 1) to e
                }
                _report.value = reportService.generate(start, end)
            } catch (e: Exception) {
                Timber.e(e, "Erro ao gerar relatório")
                _report.value = null
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Escreve o PDF do relatório atual no [output] escolhido pela usuária via SAF. [output]
     * nulo (provedor recusou abrir o destino) é tratado como falha explícita, não como
     * no-op silencioso — e qualquer exceção de I/O ou geração é capturada aqui, nunca
     * propagada para a coroutine da UI que chama esta função (achado E03).
     */
    suspend fun writePdf(output: OutputStream?) {
        val current = _report.value
        if (output == null || current == null) {
            _exportError.value = true
            return
        }
        try {
            withContext(Dispatchers.IO) { pdfGenerator.write(current, output) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Erro ao escrever o PDF do relatório")
            _exportError.value = true
        }
    }

    /** Mesmo tratamento de [writePdf], para a exportação em CSV. */
    suspend fun writeCsv(output: OutputStream?) {
        val content = csvContent()
        if (output == null || content == null) {
            _exportError.value = true
            return
        }
        try {
            withContext(Dispatchers.IO) { output.write(content.toByteArray()) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Erro ao escrever o CSV do relatório")
            _exportError.value = true
        }
    }

    fun csvContent(): String? =
        _report.value?.let { ClinicalReportFormatter.toCsv(it, AppLanguage.current(context)) }

    fun suggestedPdfName(): String = "relatorio-cycletrack-${Instant.now().epochSecond}.pdf"

    fun suggestedCsvName(): String = "relatorio-cycletrack-${Instant.now().epochSecond}.csv"
}
