@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.seuapp.cycletrack.presentation.ui.contraceptive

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEventType
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptivePeriodStats
import com.seuapp.cycletrack.presentation.ui.logging.LoggingSection
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.ContraceptiveViewModel
import com.seuapp.cycletrack.util.AppLanguage
import com.seuapp.cycletrack.util.LocalizedDates
import java.time.LocalDate
import java.util.UUID

@Composable
fun ContraceptiveScreen(
    onBack: () -> Unit = {},
    onNavigateToAddMethod: (mode: String) -> Unit = {},
    onNavigateToLogging: (LoggingSection?) -> Unit = {},
    onNavigateToSubscription: () -> Unit = {},
    viewModel: ContraceptiveViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val locale = AppLanguage.current(context)
    val methods by viewModel.methods.collectAsStateWithLifecycle()
    val activeMethod by viewModel.activeMethod.collectAsStateWithLifecycle()
    val comparison by viewModel.comparison.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    var showEventSheet by remember { mutableStateOf(false) }
    var showEndDialog by remember { mutableStateOf(false) }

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
                    text = stringResource(R.string.contraceptive_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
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
            val active = activeMethod
            if (active == null) {
                item { EmptyMethodState(onAdd = { onNavigateToAddMethod("new") }) }
            } else {
                item {
                    ActiveMethodCard(
                        method = active,
                        locale = locale,
                        onEdit = { onNavigateToAddMethod("edit") },
                        onEndClick = { showEndDialog = true },
                        onSwitchClick = { onNavigateToAddMethod("new") },
                    )
                }
                item {
                    QuickActionsRow(
                        onLogSymptoms = { onNavigateToLogging(LoggingSection.SYMPTOMS) },
                        onLogBleeding = { onNavigateToLogging(null) },
                        onLogEvent = { showEventSheet = true },
                    )
                }
                comparison?.let { cmp ->
                    item { ComparisonCard(cmp.before, cmp.during) }
                }

                val history = methods.filterNot { it.id == active.id }
                if (history.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.contraceptive_history_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    items(history) { method ->
                        val unlocked = isPro || history.first().id == method.id
                        if (unlocked) {
                            HistoryRow(method, locale)
                        } else {
                            LockedHistoryRow(onUnlock = onNavigateToSubscription)
                        }
                    }
                }
            }
        }
    }

    if (showEndDialog) {
        activeMethod?.let { method ->
            EndMethodDialog(
                onDismiss = { showEndDialog = false },
                onConfirm = { endDate ->
                    viewModel.endMethod(method, endDate)
                    showEndDialog = false
                },
            )
        }
    }

    if (showEventSheet) {
        ContraceptiveEventSheet(
            methodId = activeMethod?.id,
            onDismiss = { showEventSheet = false },
            onSave = { event ->
                viewModel.addEvent(event)
                showEventSheet = false
            },
        )
    }
}

@Composable
private fun EmptyMethodState(onAdd: () -> Unit) {
    val colors = CycleTrackColors()
    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(CycleTrackDimens.spacingLg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.contraceptive_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(CycleTrackDimens.spacingXs))
            Text(
                text = stringResource(R.string.contraceptive_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(CycleTrackDimens.spacingMd))
            Button(
                onClick = onAdd,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
            ) {
                Text(stringResource(R.string.contraceptive_add_method_button))
            }
        }
    }
}

@Composable
private fun ActiveMethodCard(
    method: ContraceptiveMethod,
    locale: AppLocale,
    onEdit: () -> Unit,
    onEndClick: () -> Unit,
    onSwitchClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
            Text(
                text = method.commercialName.ifBlank { stringResource(method.type.labelRes) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (method.commercialName.isNotBlank()) {
                Text(
                    text = stringResource(method.type.labelRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(CycleTrackDimens.spacingSm))
            Text(
                text = stringResource(R.string.contraceptive_since, LocalizedDates.formatShort(method.startDate, locale)),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = pluralStringResource(
                    R.plurals.contraceptive_days_in_use,
                    method.daysInUse().toInt(),
                    method.daysInUse().toInt(),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            method.nextImportantDate?.let { date ->
                Text(
                    text = stringResource(R.string.contraceptive_next_important_date, LocalizedDates.formatShort(date, locale)),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(CycleTrackDimens.spacingMd))
            Row(horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm)) {
                OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.contraceptive_edit_button))
                }
                OutlinedButton(onClick = onSwitchClick, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.contraceptive_switch_method_button))
                }
            }
            Spacer(Modifier.height(CycleTrackDimens.spacingXs))
            TextButton(onClick = onEndClick, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.contraceptive_end_method_button), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun QuickActionsRow(onLogSymptoms: () -> Unit, onLogBleeding: () -> Unit, onLogEvent: () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm),
        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
    ) {
        OutlinedButton(onClick = onLogSymptoms) { Text(stringResource(R.string.contraceptive_log_symptoms)) }
        OutlinedButton(onClick = onLogBleeding) { Text(stringResource(R.string.contraceptive_log_bleeding)) }
        OutlinedButton(onClick = onLogEvent) { Text(stringResource(R.string.contraceptive_log_event)) }
    }
}

@Composable
private fun ComparisonCard(before: ContraceptivePeriodStats?, during: ContraceptivePeriodStats) {
    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
            Text(stringResource(R.string.contraceptive_comparison_title), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(CycleTrackDimens.spacingSm))
            Row(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.contraceptive_comparison_before),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.contraceptive_comparison_during),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (before == null) {
                Text(
                    stringResource(R.string.contraceptive_comparison_no_before_data),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ComparisonRow(stringResource(R.string.contraceptive_comparison_bleeding_days), before?.bleedingDays, during.bleedingDays)
            ComparisonRow(stringResource(R.string.contraceptive_comparison_spotting_days), before?.spottingDays, during.spottingDays)
            ComparisonRow(stringResource(R.string.contraceptive_comparison_cramp_days), before?.crampDays, during.crampDays)
            ComparisonRow(
                stringResource(R.string.contraceptive_comparison_avg_pain),
                before?.averagePainScore?.let { "%.1f".format(it) },
                during.averagePainScore?.let { "%.1f".format(it) },
            )
            Spacer(Modifier.height(CycleTrackDimens.spacingXs))
            Text(
                stringResource(R.string.contraceptive_comparison_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ComparisonRow(label: String, beforeValue: Any?, duringValue: Any?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(2f))
        Text((beforeValue ?: "—").toString(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text((duringValue ?: "—").toString(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun HistoryRow(method: ContraceptiveMethod, locale: AppLocale) {
    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
            Text(method.commercialName.ifBlank { stringResource(method.type.labelRes) }, fontWeight = FontWeight.SemiBold)
            val endText = method.endDate?.let { LocalizedDates.formatShort(it, locale) } ?: "—"
            Text(
                "${LocalizedDates.formatShort(method.startDate, locale)} – $endText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LockedHistoryRow(onUnlock: () -> Unit) {
    val colors = CycleTrackColors()
    Box {
        Card(
            shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().blur(8.dp),
        ) {
            Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
                Text("•••••••••", fontWeight = FontWeight.SemiBold)
                Text("•• •••• ••••", style = MaterialTheme.typography.bodySmall)
            }
        }
        Box(
            modifier = Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.04f)).clickable(onClick = onUnlock),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.primary, modifier = Modifier.size(CycleTrackDimens.iconXs))
                Spacer(Modifier.width(CycleTrackDimens.spacingXs))
                Text(stringResource(R.string.contraceptive_history_locked), style = MaterialTheme.typography.labelSmall, color = colors.primary)
            }
        }
    }
}

@Composable
private fun EndMethodDialog(onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    val locale = AppLanguage.current(LocalContext.current)
    var endDate by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.contraceptive_end_dialog_title)) },
        text = {
            DateField(
                label = stringResource(R.string.contraceptive_end_dialog_date_label),
                date = endDate,
                locale = locale,
                onDateSelected = { endDate = it },
                allowFutureDates = false,
            )
        },
        confirmButton = {
            TextButton(enabled = endDate != null, onClick = { endDate?.let(onConfirm) }) {
                Text(stringResource(R.string.contraceptive_end_dialog_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.reports_date_picker_cancel)) } },
    )
}

@Composable
private fun ContraceptiveEventSheet(
    methodId: String?,
    onDismiss: () -> Unit,
    onSave: (com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEvent) -> Unit,
) {
    val context = LocalContext.current
    val locale = AppLanguage.current(context)
    val sheetState = rememberModalBottomSheetState()
    var selectedType by remember { mutableStateOf(ContraceptiveEventType.OTHER) }
    var date by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    var description by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(CycleTrackDimens.spacingMd)
        ) {
            Text(
                stringResource(R.string.contraceptive_event_sheet_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(CycleTrackDimens.spacingSm))
            Text(stringResource(R.string.contraceptive_event_type_label), style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
                verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
            ) {
                ContraceptiveEventType.entries.forEach { type ->
                    EventTypeChip(
                        label = stringResource(type.labelRes),
                        selected = type == selectedType,
                        onClick = { selectedType = type },
                    )
                }
            }
            Spacer(Modifier.height(CycleTrackDimens.spacingSm))
            DateField(
                label = stringResource(R.string.contraceptive_event_date_label),
                date = date,
                locale = locale,
                onDateSelected = { date = it },
                allowFutureDates = false,
            )
            Spacer(Modifier.height(CycleTrackDimens.spacingSm))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.contraceptive_event_description_label)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(CycleTrackDimens.spacingSm))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.contraceptive_event_notes_label)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(CycleTrackDimens.spacingMd))
            Button(
                onClick = {
                    val d = date ?: return@Button
                    onSave(
                        com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEvent(
                            id = UUID.randomUUID().toString(),
                            userId = "", // preenchido pelo ViewModel antes de persistir
                            methodId = methodId,
                            type = selectedType,
                            date = d,
                            description = description.trim(),
                            notes = notes.trim(),
                        ),
                    )
                },
                enabled = date != null,
                modifier = Modifier.fillMaxWidth().height(CycleTrackDimens.buttonHeightLg),
            ) {
                Text(stringResource(R.string.contraceptive_event_save_button))
            }
            Spacer(Modifier.height(CycleTrackDimens.spacingMd))
        }
    }
}

@Composable
private fun EventTypeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = CycleTrackColors()
    Box(
        modifier = Modifier
            .background(if (selected) colors.primary else colors.surfaceVariant, RoundedCornerShape(CycleTrackDimens.radiusSm))
            .clickable { onClick() }
            .padding(horizontal = CycleTrackDimens.spacingSm, vertical = CycleTrackDimens.spacingXs),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
