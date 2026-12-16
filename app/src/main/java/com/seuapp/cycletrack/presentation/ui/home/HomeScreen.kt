package com.seuapp.cycletrack.presentation.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness5
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.ui.platform.LocalContext
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.presentation.viewmodel.ContraceptiveViewModel
import com.seuapp.cycletrack.presentation.viewmodel.HomeViewModel
import com.seuapp.cycletrack.presentation.ui.logging.LoggingSection
import com.seuapp.cycletrack.presentation.ui.pregnancy.ActivePregnancyCard
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.util.AppLanguage
import com.seuapp.cycletrack.util.LocalizedDates
import java.time.LocalDate

@Composable
private fun cyclePhaseLabel(phase: com.seuapp.cycletrack.domain.usecase.CyclePhase): String =
    when (phase) {
        com.seuapp.cycletrack.domain.usecase.CyclePhase.MENSTRUAL -> stringResource(R.string.phase_menstrual)
        com.seuapp.cycletrack.domain.usecase.CyclePhase.FOLLICULAR -> stringResource(R.string.phase_follicular)
        com.seuapp.cycletrack.domain.usecase.CyclePhase.OVULATION -> stringResource(R.string.phase_ovulation)
        com.seuapp.cycletrack.domain.usecase.CyclePhase.LUTEAL -> stringResource(R.string.phase_luteal)
        com.seuapp.cycletrack.domain.usecase.CyclePhase.UNKNOWN -> stringResource(R.string.phase_unknown)
    }

/**
 * Confianca da previsao de ovulacao com base no numero real de ciclos registrados,
 * em vez de um percentual fixo que nao reflete nenhum calculo de fato.
 */
@Composable
private fun ovulationConfidenceLabel(cycleCount: Int): String =
    when {
        cycleCount == 0 -> stringResource(R.string.ovulation_confidence_no_data)
        cycleCount < 3 -> stringResource(R.string.ovulation_confidence_initial)
        else -> stringResource(R.string.ovulation_confidence_estimate)
    }

/**
 * Tela inicial com o resumo da gravidez ativa ou do ciclo e atalhos rápidos.
 */
@Composable
fun HomeScreen(
    onNavigateToLogging: (LoggingSection?) -> Unit = {},
    onNavigateToReports: () -> Unit = {},
    onNavigateToContraceptive: () -> Unit = {},
    onNavigateToPregnancy: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
    clinicalProfileViewModel: com.seuapp.cycletrack.presentation.viewmodel.ClinicalProfileViewModel = hiltViewModel(),
    contraceptiveViewModel: ContraceptiveViewModel = hiltViewModel(),
) {
    val colors = CycleTrackColors()
    val locale = AppLanguage.current(LocalContext.current)
    val currentCycle by viewModel.currentCycle.collectAsStateWithLifecycle()
    val activePregnancy = viewModel.activePregnancy.collectAsStateWithLifecycle().value
    val activeContraceptiveMethod by contraceptiveViewModel.activeMethod.collectAsStateWithLifecycle()
    val conditions by clinicalProfileViewModel.conditions.collectAsStateWithLifecycle()
    val irregularCycle by clinicalProfileViewModel.irregularCycle.collectAsStateWithLifecycle()
    val dayOfCycle by viewModel.dayOfCycle.collectAsStateWithLifecycle()
    val cyclePhase by viewModel.cyclePhase.collectAsStateWithLifecycle()
    val nextPeriodDate by viewModel.nextPeriod.collectAsStateWithLifecycle()
    val ovulationDate by viewModel.ovulationDate.collectAsStateWithLifecycle()
    val fertileWindow by viewModel.fertileWindow.collectAsStateWithLifecycle()
    val cycleCount by viewModel.cycleCount.collectAsStateWithLifecycle()
    val isInitialized by viewModel.isInitialized.collectAsStateWithLifecycle()

    // Recarrega o ciclo sempre que a Home volta ao primeiro plano (ex.: depois de
    // registrar uma menstruação na aba Registrar), não só na primeira composição.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshCurrentCycle()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Até o primeiro carregamento terminar, mostra um loading em vez de valores vazios.
    if (!isInitialized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val today = LocalDate.now()
    var selectedDay by remember { mutableStateOf(today) }
    val cycleLength = currentCycle?.cycleLength ?: 28
    val progress = (dayOfCycle.toFloat() / cycleLength).coerceIn(0f, 1f)

    val suppressLateAlert = activePregnancy != null || irregularCycle ||
        com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition.PCOS in conditions ||
        com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition.PERIMENOPAUSE_MENOPAUSE in conditions
    val lateDays = nextPeriodDate?.let {
        java.time.temporal.ChronoUnit.DAYS.between(it, today).toInt()
    }?.takeIf { it > 0 } ?: 0
    val showLateAlert = lateDays > 0 && !suppressLateAlert
    // Atalho de crise: relevante para Endometriose e TDPM.
    val showCrisisShortcut =
        com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS in conditions ||
            com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition.PMDD_SEVERE_PMS in conditions

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = CycleTrackDimens.spacingMd,
            vertical = CycleTrackDimens.spacingLg
        ),
        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingMd)
    ) {
        item {
            Column {
                Text(
                    text = stringResource(R.string.home_greeting),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = LocalizedDates.formatLong(today, locale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            WeeklyDateStrip(
                today = today,
                cycle = if (activePregnancy == null) currentCycle else null,
                selected = selectedDay,
                onSelect = { selectedDay = it }
            )
        }

        item {
            if (activePregnancy != null) {
                ActivePregnancyCard(
                    pregnancy = activePregnancy,
                    locale = locale,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onNavigateToPregnancy),
                )
                return@item
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CycleTrackDimens.radiusLg))
                    .background(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(colors.primaryContainer, colors.primary.copy(alpha = 0.18f))
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(CycleTrackDimens.spacingMd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val phaseColor = when (cyclePhase) {
                        com.seuapp.cycletrack.domain.usecase.CyclePhase.MENSTRUAL -> colors.phaseMenstrual
                        com.seuapp.cycletrack.domain.usecase.CyclePhase.FOLLICULAR -> colors.primary
                        com.seuapp.cycletrack.domain.usecase.CyclePhase.OVULATION -> colors.phaseOvulation
                        com.seuapp.cycletrack.domain.usecase.CyclePhase.LUTEAL -> colors.phaseLuteal
                        else -> colors.onSurfaceVariant
                    }

                    CycleRing(
                        day = dayOfCycle,
                        progress = progress,
                        phaseColor = phaseColor
                    )
                    Spacer(Modifier.width(CycleTrackDimens.spacingMd))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_day_of_cycle, dayOfCycle),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onPrimaryContainer
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            color = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            shape = RoundedCornerShape(CycleTrackDimens.radiusFull)
                        ) {
                            Text(
                                text = cyclePhaseLabel(cyclePhase),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onPrimaryContainer,
                                modifier = Modifier.padding(
                                    horizontal = CycleTrackDimens.spacingSm,
                                    vertical = CycleTrackDimens.spacingXxs
                                )
                            )
                        }
                        Spacer(Modifier.height(CycleTrackDimens.spacingXs))
                        Text(
                            text = stringResource(
                                R.string.home_next_period_in,
                                nextPeriodDate?.let { LocalizedDates.formatMonthDay(it, locale) } ?: "—",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onPrimaryContainer
                        )
                    }
                }
            }
        }

        item {
            QuickActionsRow(onAction = onNavigateToLogging)
        }

        if (showLateAlert) {
            item {
                Card(
                    shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                    colors = CardDefaults.cardColors(containerColor = colors.secondaryContainer)
                ) {
                    Text(
                        text = pluralStringResource(R.plurals.home_late_alert, lateDays, lateDays),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSecondaryContainer,
                        modifier = Modifier.padding(CycleTrackDimens.spacingMd)
                    )
                }
            }
        }

        if (showCrisisShortcut) {
            item {
                Card(
                    shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                    colors = CardDefaults.cardColors(containerColor = colors.phaseMenstrual),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToLogging(null) }
                ) {
                    Row(
                        modifier = Modifier.padding(CycleTrackDimens.spacingMd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(CycleTrackDimens.spacingSm))
                        Text(
                            text = stringResource(R.string.home_crisis_shortcut),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToReports() }
            ) {
                Row(
                    modifier = Modifier.padding(CycleTrackDimens.spacingMd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Description, contentDescription = null, tint = colors.primary)
                    Spacer(Modifier.width(CycleTrackDimens.spacingSm))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_reports_card_title),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.home_reports_card_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToContraceptive() }
            ) {
                Row(
                    modifier = Modifier.padding(CycleTrackDimens.spacingMd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.MedicalServices, contentDescription = null, tint = colors.primary)
                    Spacer(Modifier.width(CycleTrackDimens.spacingSm))
                    Column(Modifier.weight(1f)) {
                        val method = activeContraceptiveMethod
                        Text(
                            text = stringResource(R.string.home_contraceptive_card_title),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (method != null) {
                                method.commercialName.ifBlank { stringResource(method.type.labelRes) }
                            } else {
                                stringResource(R.string.home_contraceptive_card_empty_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Os itens restantes são previsões e incentivos ao registro de ciclos.
        if (activePregnancy != null) return@LazyColumn

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm)) {
                InfoTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.Brightness5,
                    title = stringResource(R.string.home_ovulation_tile_title),
                    value = ovulationDate?.let { LocalizedDates.formatMonthDay(it, locale) } ?: "—",
                    tint = colors.tertiary
                )
                InfoTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.Spa,
                    title = stringResource(R.string.home_fertile_window_tile_title),
                    value = fertileWindow?.let { fw ->
                        "${LocalizedDates.formatMonthDay(fw.start, locale)} - ${LocalizedDates.formatMonthDay(fw.end, locale)}"
                    } ?: "—",
                    tint = colors.success
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.home_predictions_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(CycleTrackDimens.spacingMd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Brightness5,
                        contentDescription = null,
                        tint = colors.primary
                    )
                    Spacer(Modifier.width(CycleTrackDimens.spacingSm))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_ovulation_tile_title),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = ovulationDate?.let { LocalizedDates.formatLong(it, locale) } ?: "—",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = ovulationConfidenceLabel(cycleCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary
                    )
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.home_predictions_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (cycleCount < 2) {
            item {
                EmptyCycleDataCard(
                    cycleCount = cycleCount,
                    onRegisterPastCycles = { onNavigateToLogging(null) }
                )
            }
        } else {
            item {
                Card(
                    shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                    colors = CardDefaults.cardColors(containerColor = colors.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(CycleTrackDimens.spacingMd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Favorite, contentDescription = null, tint = colors.secondary)
                        Spacer(Modifier.width(CycleTrackDimens.spacingSm))
                        Column {
                            Text(
                                text = stringResource(R.string.home_cycles_registered, cycleCount),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(R.string.home_keep_logging),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleRing(day: Int, progress: Float, phaseColor: Color) {
    val colors = CycleTrackColors()
    Box(
        modifier = Modifier.size(104.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = colors.onPrimaryContainer.copy(alpha = 0.18f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = phaseColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$day",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.home_day_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InfoTile(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    value: String,
    tint: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(tint.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(CycleTrackDimens.iconSm))
            }
            Spacer(Modifier.height(CycleTrackDimens.spacingSm))
            Text(text = title, style = MaterialTheme.typography.labelMedium)
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
