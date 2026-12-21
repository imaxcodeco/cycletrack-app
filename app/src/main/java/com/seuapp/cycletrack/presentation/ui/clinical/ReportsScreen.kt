@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.seuapp.cycletrack.presentation.ui.clinical

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalReportFormatter
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.ReportPeriod
import com.seuapp.cycletrack.presentation.viewmodel.ReportsViewModel
import com.seuapp.cycletrack.util.AppLanguage
import com.seuapp.cycletrack.util.LocalizedDates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun ReportsScreen(
    onBack: () -> Unit = {},
    onNavigateToSubscription: () -> Unit = {},
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val colors = CycleTrackColors()
    val context = LocalContext.current
    val locale = AppLanguage.current(context)
    val scope = rememberCoroutineScope()

    val period by viewModel.period.collectAsStateWithLifecycle()
    val customRange by viewModel.customRange.collectAsStateWithLifecycle()
    val report by viewModel.report.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()

    var showDatePicker by remember { mutableStateOf(false) }
    if (showDatePicker) {
        CustomRangePickerDialog(
            onDismiss = { showDatePicker = false },
            onConfirm = { start, end ->
                showDatePicker = false
                viewModel.selectCustomRange(start, end)
            },
        )
    }

    // Achado E03 [CRÍTICO] da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): a
    // escrita agora é feita inteiramente dentro do ViewModel (writePdf/writeCsv), que
    // captura qualquer exceção de I/O/geração e expõe exportError — nada aqui pode mais
    // propagar para esta coroutine de UI sem tratamento. openOutputStream(uri) == null
    // (provedor recusou abrir o destino) também vira falha explícita, não um no-op silencioso.
    val exportError by viewModel.exportError.collectAsStateWithLifecycle()
    // Achado V05 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): capturado no
    // clique do botão, antes de abrir o SAF — a usuária pode trocar de período enquanto o
    // seletor de destino está aberto, e a escrita deve usar o relatório que ela via ao
    // pedir a exportação, não o que estiver em memória quando o SAF retornar.
    var exportSnapshot by remember { mutableStateOf<ClinicalReport?>(null) }
    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) {
            viewModel.consumeExportError()
            val snapshot = exportSnapshot
            scope.launch {
                val output = withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri) }
                try {
                    viewModel.writePdf(output, snapshot)
                } finally {
                    withContext(Dispatchers.IO) { runCatching { output?.close() } }
                }
            }
        }
    }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            viewModel.consumeExportError()
            val snapshot = exportSnapshot
            scope.launch {
                val output = withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri) }
                try {
                    viewModel.writeCsv(output, snapshot)
                } finally {
                    withContext(Dispatchers.IO) { runCatching { output?.close() } }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            horizontal = CycleTrackDimens.spacingMd,
            vertical = CycleTrackDimens.spacingLg,
        ),
        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingMd),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(
                    text = stringResource(R.string.reports_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
                verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
            ) {
                ReportPeriod.entries.forEach { p ->
                    // Grátis: só "Últimos 30 dias". Períodos maiores são Pro.
                    val locked = !isPro && p != ReportPeriod.LAST_30
                    PeriodChip(
                        label = stringResource(p.labelRes),
                        selected = p == period && customRange == null,
                        locked = locked,
                        colors = colors,
                        onClick = {
                            if (locked) onNavigateToSubscription() else viewModel.selectPeriod(p)
                        },
                    )
                }
                // "Personalizado": sempre Pro (intervalo livre).
                PeriodChip(
                    label = customRange?.let { (s, e) ->
                        "${LocalizedDates.formatCompact(s, locale)} – ${LocalizedDates.formatCompact(e, locale)}"
                    } ?: stringResource(R.string.reports_period_custom_chip),
                    selected = customRange != null,
                    locked = !isPro,
                    colors = colors,
                    onClick = {
                        if (!isPro) onNavigateToSubscription() else showDatePicker = true
                    },
                )
            }
            if (!isPro) {
                Text(
                    text = stringResource(R.string.reports_pro_period_footer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (isLoading) {
            item {
                Box(Modifier.fillMaxWidth().padding(CycleTrackDimens.spacingLg), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else {
            val current = report
            if (current == null) {
                item { Text(stringResource(R.string.reports_unavailable)) }
            } else {
                item { SummaryCard(current, locale) }
                item {
                    DetailPreview(
                        report = current,
                        isPro = isPro,
                        colors = colors,
                        locale = locale,
                        onUnlock = onNavigateToSubscription,
                    )
                }
                if (isPro) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm)) {
                            Button(
                                onClick = {
                                    exportSnapshot = viewModel.snapshotReportForExport()
                                    pdfLauncher.launch(viewModel.suggestedPdfName())
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.reports_generate_pdf_button)) }
                            OutlinedButton(
                                onClick = {
                                    exportSnapshot = viewModel.snapshotReportForExport()
                                    csvLauncher.launch(viewModel.suggestedCsvName())
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.reports_export_csv_button)) }
                            if (exportError) {
                                Text(
                                    text = stringResource(R.string.reports_export_error),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
                item {
                    Text(
                        text = ClinicalReportFormatter.disclaimer(locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(report: ClinicalReport, locale: AppLocale) {
    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
            Text(stringResource(R.string.reports_summary_card_title), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(CycleTrackDimens.spacingXs))
            ClinicalReportFormatter.summaryLines(report, locale).forEach { (label, value) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DetailPreview(
    report: ClinicalReport,
    isPro: Boolean,
    colors: CycleTrackColors,
    locale: AppLocale,
    onUnlock: () -> Unit,
) {
    Box {
        Card(
            shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isPro) Modifier else Modifier.blur(12.dp)),
        ) {
            Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
                Text(stringResource(R.string.reports_detail_card_title), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(CycleTrackDimens.spacingXs))
                Text(
                    stringResource(R.string.reports_relevant_days, report.bleedingPainTimeline.size),
                    style = MaterialTheme.typography.bodySmall,
                )
                report.topSymptoms.take(5).forEachIndexed { i, s ->
                    val label = ClinicalReportFormatter.reasonLabel(s.name, locale)
                    val daysText = pluralStringResource(R.plurals.reports_top_symptom_days, s.days, s.days)
                    Text("${i + 1}. $label: $daysText", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    stringResource(R.string.reports_crisis_count, report.crisisEvents.size),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        if (!isPro) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.04f))
                    .padding(CycleTrackDimens.spacingMd),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.primary)
                    Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                    Button(onClick = onUnlock) {
                        Text(stringResource(R.string.reports_unlock_button))
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodChip(
    label: String,
    selected: Boolean,
    colors: CycleTrackColors,
    onClick: () -> Unit,
    locked: Boolean = false,
) {
    Row(
        modifier = Modifier
            .background(
                if (selected) colors.primary else colors.surfaceVariant,
                RoundedCornerShape(CycleTrackDimens.radiusSm),
            )
            .clickable { onClick() }
            .padding(horizontal = CycleTrackDimens.spacingSm, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (locked) {
            Spacer(Modifier.width(4.dp))
            ProBadge(colors)
        }
    }
}

/**
 * Dialog de seleção de intervalo personalizado. As datas do Material3 DatePicker são
 * millis à meia-noite UTC; a conversão usa [ZoneOffset.UTC] para evitar o erro de ±1 dia.
 */
@Composable
private fun CustomRangePickerDialog(
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalDate) -> Unit,
) {
    val todayUtcMillis = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDateRangePickerState(
        selectableDates = object : androidx.compose.material3.SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayUtcMillis
        },
    )
    val startMillis = state.selectedStartDateMillis
    val endMillis = state.selectedEndDateMillis

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = startMillis != null && endMillis != null,
                onClick = {
                    if (startMillis != null && endMillis != null) {
                        onConfirm(millisToLocalDate(startMillis), millisToLocalDate(endMillis))
                    }
                },
            ) { Text(stringResource(R.string.reports_date_picker_apply)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.reports_date_picker_cancel)) } },
    ) {
        DateRangePicker(state = state, showModeToggle = false)
    }
}

private fun millisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** Selo "PRO" para marcar recursos premium. */
@Composable
private fun ProBadge(colors: CycleTrackColors) {
    Box(
        modifier = Modifier
            .background(colors.primary, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = "PRO",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colors.onPrimary,
        )
    }
}
