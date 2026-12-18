package com.seuapp.cycletrack.presentation.ui.pregnancy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.Pregnancy
import com.seuapp.cycletrack.domain.usecase.pregnancy.PregnancyMath
import com.seuapp.cycletrack.presentation.ui.contraceptive.DateField
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.PregnancyViewModel
import com.seuapp.cycletrack.util.AppLanguage
import com.seuapp.cycletrack.util.LocalizedDates
import java.time.LocalDate

/**
 * Acompanhamento de gravidez: escopo mínimo-completo (seção 13 do planejamento clínico) —
 * definir DUM/DPP, ver semana atual + progresso, encerrar. Nenhuma data é inventada: a DPP
 * é pré-calculada por Naegele só como estimativa inicial editável.
 */
@Composable
fun PregnancyScreen(
    onBack: () -> Unit = {},
    viewModel: PregnancyViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val locale = AppLanguage.current(context)
    val pregnancy by viewModel.activePregnancy.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    var showEndDialog by remember { mutableStateOf(false) }
    var showForm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = CycleTrackDimens.spacingMd, vertical = CycleTrackDimens.spacingLg),
        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingMd),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(
                    text = stringResource(R.string.pregnancy_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (isLoading) {
            item { CircularProgressIndicator() }
        } else {
            val active = pregnancy
            if (active == null || showForm) {
                item {
                    PregnancyForm(
                        locale = locale,
                        initial = active,
                        onSave = { start, due ->
                            if (active == null) viewModel.startPregnancy(start, due) else viewModel.updateDates(start, due)
                            showForm = false
                        },
                        onCancel = { showForm = false }.takeIf { active != null },
                    )
                }
            } else {
                item {
                    ActivePregnancyCard(pregnancy = active, locale = locale) {
                        Spacer(Modifier.height(CycleTrackDimens.spacingXs))
                        OutlinedButton(onClick = { showForm = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.pregnancy_edit_dates))
                        }
                        TextButton(
                            onClick = { showEndDialog = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.pregnancy_end_button))
                        }
                    }
                }
            }
        }
    }

    if (showEndDialog) {
        AlertDialog(
            onDismissRequest = { showEndDialog = false },
            title = { Text(stringResource(R.string.pregnancy_end_dialog_title)) },
            text = { Text(stringResource(R.string.pregnancy_end_dialog_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.endPregnancy()
                    showEndDialog = false
                }) { Text(stringResource(R.string.pregnancy_end_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showEndDialog = false }) {
                    Text(stringResource(R.string.reports_date_picker_cancel))
                }
            },
        )
    }
}

@Composable
private fun PregnancyForm(
    locale: com.seuapp.cycletrack.domain.model.AppLocale,
    initial: Pregnancy?,
    onSave: (LocalDate, LocalDate) -> Unit,
    onCancel: (() -> Unit)?,
) {
    var startDate by remember { mutableStateOf(initial?.startDate) }
    var dueDate by remember { mutableStateOf(initial?.dueDate) }
    var dueDateEditedManually by remember { mutableStateOf(initial != null) }

    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(CycleTrackDimens.spacingMd),
            verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm),
        ) {
            Text(
                text = stringResource(R.string.pregnancy_form_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.pregnancy_form_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DateField(
                label = stringResource(R.string.pregnancy_lmp_label),
                date = startDate,
                locale = locale,
                allowFutureDates = false,
                onDateSelected = { date ->
                    startDate = date
                    if (date != null && !dueDateEditedManually) {
                        dueDate = PregnancyMath.dueDateFromLmp(date)
                    }
                },
            )
            DateField(
                label = stringResource(R.string.pregnancy_due_date_label),
                date = dueDate,
                locale = locale,
                onDateSelected = { date ->
                    dueDate = date
                    dueDateEditedManually = true
                },
            )
            Text(
                text = stringResource(R.string.pregnancy_due_date_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm)) {
                if (onCancel != null) {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.reports_date_picker_cancel))
                    }
                }
                Button(
                    enabled = startDate != null && dueDate != null,
                    onClick = { onSave(startDate!!, dueDate!!) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.pregnancy_form_save))
                }
            }
        }
    }
}

@Composable
internal fun ActivePregnancyCard(
    pregnancy: Pregnancy,
    locale: com.seuapp.cycletrack.domain.model.AppLocale,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    val colors = CycleTrackColors()
    val today = LocalDate.now()
    val weeks = PregnancyMath.weeksPregnant(pregnancy.startDate, today)
    val days = PregnancyMath.daysIntoCurrentWeek(pregnancy.startDate, today)
    val progress = PregnancyMath.progress(pregnancy.startDate, today)

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(CycleTrackDimens.spacingMd),
            verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm),
        ) {
            Text(
                text = stringResource(R.string.pregnancy_week_label, weeks, days),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.primary,
            )
            if (weeks > 42) {
                Text(
                    text = stringResource(R.string.pregnancy_week_outside_range),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp),
            )
            Text(
                text = stringResource(
                    R.string.pregnancy_due_date_value,
                    LocalizedDates.formatLong(pregnancy.dueDate, locale),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            actions()
        }
    }
}
