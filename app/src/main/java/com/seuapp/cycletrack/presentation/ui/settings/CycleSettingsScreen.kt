package com.seuapp.cycletrack.presentation.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.HomeViewModel
import com.seuapp.cycletrack.util.AppLanguage
import com.seuapp.cycletrack.util.LocalizedDates

private const val MIN_CYCLE_LENGTH = 21
private const val MAX_CYCLE_LENGTH = 40
private const val MIN_PERIOD_LENGTH = 2
private const val MAX_PERIOD_LENGTH = 10

/**
 * Tela de ajustes de ciclo e ovulacao com previa ao vivo, recalculada a
 * partir do startDate do ciclo atual (Fase 4).
 */
@Composable
fun CycleSettingsScreen(onBack: () -> Unit = {}, viewModel: HomeViewModel = hiltViewModel()) {
    val colors = CycleTrackColors()
    val locale = AppLanguage.current(LocalContext.current)
    val currentCycle by viewModel.currentCycle.collectAsStateWithLifecycle()

    var cycleLength by remember { mutableIntStateOf(28) }
    var periodLength by remember { mutableIntStateOf(5) }
    var initialized by remember { mutableIntStateOf(0) }

    LaunchedEffect(currentCycle) {
        val cycle = currentCycle
        if (cycle != null && initialized == 0) {
            cycleLength = cycle.cycleLength
            periodLength = cycle.periodLength
            initialized = 1
        }
    }

    val preview: Cycle? = currentCycle?.let { cycle ->
        Cycle.createManual(
            userId = cycle.userId,
            startDate = cycle.startDate,
            periodLength = periodLength,
            previousCycleLength = cycleLength
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            horizontal = CycleTrackDimens.spacingMd,
            vertical = CycleTrackDimens.spacingLg
        ),
        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingMd)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(
                    text = stringResource(R.string.cycle_settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        item {
            SettingsCard(
                title = stringResource(R.string.cycle_settings_length_title),
                subtitle = stringResource(R.string.cycle_settings_length_subtitle),
            ) {
                Stepper(
                    label = stringResource(R.string.cycle_settings_length_title).lowercase(),
                    value = cycleLength,
                    unit = stringResource(R.string.cycle_settings_unit_days),
                    onDecrement = { cycleLength = (cycleLength - 1).coerceAtLeast(MIN_CYCLE_LENGTH) },
                    onIncrement = { cycleLength = (cycleLength + 1).coerceAtMost(MAX_CYCLE_LENGTH) }
                )
            }
        }

        item {
            SettingsCard(
                title = stringResource(R.string.cycle_settings_period_title),
                subtitle = stringResource(R.string.cycle_settings_period_subtitle),
            ) {
                Stepper(
                    label = stringResource(R.string.cycle_settings_period_title).lowercase(),
                    value = periodLength,
                    unit = stringResource(R.string.cycle_settings_unit_days),
                    onDecrement = { periodLength = (periodLength - 1).coerceAtLeast(MIN_PERIOD_LENGTH) },
                    onIncrement = { periodLength = (periodLength + 1).coerceAtMost(MAX_PERIOD_LENGTH) }
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = colors.primaryContainer)
            ) {
                Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
                    Text(
                        text = stringResource(R.string.cycle_settings_preview_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onPrimaryContainer
                    )
                    Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                    PreviewRow(
                        stringResource(R.string.cycle_settings_next_period),
                        preview?.let { LocalizedDates.formatLong(it.startDate.plusDays(it.cycleLength.toLong()), locale) }
                    )
                    PreviewRow(
                        stringResource(R.string.cycle_settings_estimated_ovulation),
                        preview?.ovulationDate?.let { LocalizedDates.formatLong(it, locale) },
                    )
                    PreviewRow(
                        stringResource(R.string.cycle_settings_fertile_window),
                        if (preview?.fertileWindowStart != null && preview.fertileWindowEnd != null) {
                            "${LocalizedDates.formatLong(preview.fertileWindowStart, locale)} - " +
                                LocalizedDates.formatLong(preview.fertileWindowEnd, locale)
                        } else {
                            null
                        }
                    )
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.primary, RoundedCornerShape(CycleTrackDimens.radiusLg))
                    .clickable {
                        viewModel.updateCycleSettings(cycleLength, periodLength)
                        onBack()
                    }
                    .padding(vertical = CycleTrackDimens.spacingMd),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.cycle_settings_save), color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(CycleTrackDimens.spacingSm))
            content()
        }
    }
}

@Composable
private fun Stepper(
    label: String,
    value: Int,
    unit: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val colors = CycleTrackColors()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingMd)) {
        StepperButton(
            icon = Icons.Filled.Remove,
            contentDescription = stringResource(R.string.cycle_settings_decrease, label),
            onClick = onDecrement,
        )
        Text(
            text = "$value $unit",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            color = colors.primary
        )
        StepperButton(
            icon = Icons.Filled.Add,
            contentDescription = stringResource(R.string.cycle_settings_increase, label),
            onClick = onIncrement,
        )
    }
}

@Composable
private fun StepperButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    val colors = CycleTrackColors()
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(colors.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = contentDescription, tint = colors.primary)
        }
    }
}

@Composable
private fun PreviewRow(label: String, value: String?) {
    val colors = CycleTrackColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onPrimaryContainer
        )
        Spacer(Modifier.width(CycleTrackDimens.spacingSm))
        Text(
            text = value ?: "-",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onPrimaryContainer
        )
    }
}
