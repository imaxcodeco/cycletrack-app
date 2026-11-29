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
import androidx.compose.material.icons.filled.ArrowBack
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalReportFormatter
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.ReportPeriod
import com.seuapp.cycletrack.presentation.viewmodel.ReportsViewModel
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

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { viewModel.writePdf(it) }
                }
            }
        }
    }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            val content = viewModel.csvContent()
            if (content != null) {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                    }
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
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Voltar")
                }
                Text(
                    text = "Relatórios clínicos",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs)) {
                ReportPeriod.entries.forEach { p ->
                    // Grátis: só "Últimos 30 dias". Períodos maiores são Pro.
                    val locked = !isPro && p != ReportPeriod.LAST_30
                    PeriodChip(
                        label = p.label,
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
                        "${ClinicalReportFormatter.shortDate(s)} – ${ClinicalReportFormatter.shortDate(e)}"
                    } ?: "Personalizado",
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
                    text = "Períodos maiores que 30 dias e intervalo personalizado fazem parte do Pro.",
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
                item { Text("Não foi possível gerar o relatório.") }
            } else {
                item { SummaryCard(current) }
                item {
                    DetailPreview(
                        report = current,
                        isPro = isPro,
                        colors = colors,
                        onUnlock = onNavigateToSubscription,
                    )
                }
                if (isPro) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm)) {
                            Button(
                                onClick = { pdfLauncher.launch(viewModel.suggestedPdfName()) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Gerar e compartilhar PDF") }
                            OutlinedButton(
                                onClick = { csvLauncher.launch(viewModel.suggestedCsvName()) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Exportar CSV") }
                        }
                    }
                }
                item {
                    Text(
                        text = ClinicalReportFormatter.DISCLAIMER,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(report: ClinicalReport) {
    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
            Text("Resumo do período", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(CycleTrackDimens.spacingXs))
            ClinicalReportFormatter.summaryLines(report).forEach { (label, value) ->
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
                Text("Documento detalhado", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(CycleTrackDimens.spacingXs))
                Text(
                    "Dias relevantes (sangramento/dor): ${report.bleedingPainTimeline.size}",
                    style = MaterialTheme.typography.bodySmall,
                )
                report.topSymptoms.take(5).forEachIndexed { i, s ->
                    Text("${i + 1}. ${s.name}: ${s.days} dias", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Crises graves registradas: ${report.crisisEvents.size}",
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
                        Text("Desbloquear Relatório Médico Completo (PDF)")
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
            ) { Text("Aplicar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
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
