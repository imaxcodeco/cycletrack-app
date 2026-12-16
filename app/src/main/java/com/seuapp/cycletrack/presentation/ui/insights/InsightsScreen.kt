package com.seuapp.cycletrack.presentation.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalOptionLabels
import com.seuapp.cycletrack.domain.usecase.clinical.GenericLogOptionLabels
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.CycleRegularity
import com.seuapp.cycletrack.presentation.viewmodel.InsightsViewModel
import com.seuapp.cycletrack.util.AppLanguage
import java.time.format.TextStyle

/**
 * Tela de insights: medias do ciclo, regularidade e distribuicao de sintomas.
 */
@Composable
fun InsightsScreen(
    viewModel: InsightsViewModel = hiltViewModel()
) {
    val colors = CycleTrackColors()
    val context = LocalContext.current
    val locale = AppLanguage.current(context)
    val javaLocale = AppLanguage.javaLocale(context)
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh()
    }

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
            Text(
                text = stringResource(R.string.insights_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.insights_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.isLoading || !state.hasData) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when {
                        state.isLoading -> CircularProgressIndicator()
                        state.error != null -> Text(stringResource(R.string.insights_load_error))
                        else -> Text(stringResource(R.string.insights_insufficient_data))
                    }
                }
            }
            return@LazyColumn
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm)) {
                MetricCard(
                    modifier = Modifier.weight(1f),
                    value = state.averageCycleLength.toString(),
                    label = stringResource(R.string.insights_average_cycle),
                    suffix = stringResource(R.string.cycle_settings_unit_days),
                    tint = colors.primary
                )
                MetricCard(
                    modifier = Modifier.weight(1f),
                    value = state.averagePeriodLength.toString(),
                    label = stringResource(R.string.insights_average_period),
                    suffix = stringResource(R.string.cycle_settings_unit_days),
                    tint = colors.primary
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm)) {
                MetricCard(
                    modifier = Modifier.weight(1f),
                    value = state.loggedDays.toString(),
                    label = stringResource(R.string.insights_logged_days),
                    suffix = "",
                    tint = colors.success
                )
                MetricCard(
                    modifier = Modifier.weight(1f),
                    value = state.totalSymptoms.toString(),
                    label = stringResource(R.string.insights_logged_symptoms),
                    suffix = "",
                    tint = colors.secondary
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = colors.primaryContainer)
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(CycleTrackDimens.spacingMd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(colors.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = colors.onPrimary,
                            modifier = Modifier.size(CycleTrackDimens.iconXs)
                        )
                    }
                    Spacer(Modifier.width(CycleTrackDimens.spacingSm))
                    Column {
                        Text(
                            text = stringResource(
                                when (state.cycleRegularity) {
                                    CycleRegularity.REGULAR -> R.string.insights_regular
                                    CycleRegularity.IRREGULAR -> R.string.insights_irregular
                                    CycleRegularity.INSUFFICIENT_DATA -> R.string.insights_insufficient_data
                                }
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(R.string.insights_regularity_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onPrimaryContainer
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
                    Text(
                        text = stringResource(R.string.insights_recent_cycles_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(CycleTrackDimens.spacingMd))
                    CycleLengthChart(state.realCycles.map { it.cycleLength })
                    Spacer(Modifier.height(CycleTrackDimens.spacingXs))
                    Row(Modifier.fillMaxWidth()) {
                        state.realCycles.forEach { cycle ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = cycle.startDate.month.getDisplayName(TextStyle.SHORT, javaLocale)
                                        .replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
                    Text(
                        text = stringResource(R.string.insights_top_symptoms_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                    if (state.topSymptoms.isEmpty()) {
                        Text(
                            text = stringResource(R.string.insights_no_symptoms),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.topSymptoms.forEach { (name, count) ->
                            val label = ClinicalOptionLabels.label(name, locale)
                                .takeUnless { it == name } ?: GenericLogOptionLabels.label(name, locale)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.width(110.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(10.dp)
                                        .background(colors.surfaceVariant, CircleShape)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(count.toFloat() / state.maxSymptomCount)
                                            .height(10.dp)
                                            .background(colors.secondary, CircleShape)
                                    )
                                }
                                Spacer(Modifier.width(CycleTrackDimens.spacingSm))
                                Text(
                                    text = "${count}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.insights_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MetricCard(
    modifier: Modifier,
    value: String,
    label: String,
    suffix: String,
    tint: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = tint
            )
            if (suffix.isNotEmpty()) {
                Text(
                    text = suffix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(CycleTrackDimens.spacingXs))
            Text(text = label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CycleLengthChart(lengths: List<Int>) {
    val colors = CycleTrackColors()
    if (lengths.isEmpty()) {
        Text(
            text = stringResource(R.string.insights_no_cycles),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val maxValue = (lengths.maxOrNull() ?: 28) + 4
    val minValue = (lengths.minOrNull() ?: 21) - 4

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        val count = lengths.size
        val slot = size.width / count
        val barWidth = slot * 0.5f
        lengths.forEachIndexed { index, value ->
            val ratio = ((value - minValue).toFloat() / (maxValue - minValue)).coerceIn(0.08f, 1f)
            val barHeight = size.height * ratio
            val left = index * slot + (slot - barWidth) / 2
            drawRoundRect(
                color = colors.primary,
                topLeft = Offset(left, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
            )
        }
    }
}
