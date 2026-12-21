@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.contraceptive.ArmSide
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodType
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.ContraceptiveViewModel
import com.seuapp.cycletrack.util.AppLanguage
import java.time.LocalDate
import java.util.UUID

@Composable
fun AddContraceptiveMethodScreen(
    isEditing: Boolean = false,
    onBack: () -> Unit = {},
    viewModel: ContraceptiveViewModel = hiltViewModel(),
    requireStartDate: Boolean = false,
) {
    val context = LocalContext.current
    val locale = AppLanguage.current(context)
    val activeMethod by viewModel.activeMethod.collectAsStateWithLifecycle()

    var initialized by remember { mutableStateOf(false) }
    var methodId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var type by remember { mutableStateOf<ContraceptiveMethodType?>(null) }
    var commercialName by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf(if (requireStartDate) null else LocalDate.now()) }
    var notes by remember { mutableStateOf("") }
    var armSide by remember { mutableStateOf<ArmSide?>(null) }
    var insertionProfessional by remember { mutableStateOf("") }
    var insertionLocation by remember { mutableStateOf("") }
    var expectedRemovalDate by remember { mutableStateOf<LocalDate?>(null) }
    var dosage by remember { mutableStateOf("") }
    var regimen by remember { mutableStateOf("") }
    var lastApplicationDate by remember { mutableStateOf<LocalDate?>(null) }
    var intervalDaysText by remember { mutableStateOf("") }

    LaunchedEffect(isEditing, activeMethod) {
        if (isEditing && !initialized) {
            activeMethod?.let { m ->
                methodId = m.id
                type = m.type
                commercialName = m.commercialName
                startDate = m.startDate
                notes = m.notes
                armSide = m.armSide
                insertionProfessional = m.insertionProfessional
                insertionLocation = m.insertionLocation
                expectedRemovalDate = m.expectedRemovalDate
                dosage = m.dosage
                regimen = m.regimen
                lastApplicationDate = m.lastApplicationDate
                intervalDaysText = m.intervalDays?.toString() ?: ""
                initialized = true
            }
        }
    }

    val selectedType = type
    // Achado V07 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): intervalo
    // vazio continua permitido (método sem agenda, dados desconhecidos), mas se preenchido
    // precisa ser positivo — intervalo 0 vira "próxima aplicação hoje" e pode cancelar o
    // lembrete por já ter passado do horário. Data da última aplicação, se preenchida, não
    // pode ser anterior ao início do método.
    val intervalValid = intervalDaysText.isBlank() || (intervalDaysText.toIntOrNull()?.let { it > 0 } ?: false)
    val lastApplicationValid = lastApplicationDate == null || startDate == null ||
        !lastApplicationDate!!.isBefore(startDate)
    val isValid = selectedType != null && startDate != null && intervalValid && lastApplicationValid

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
                    text = if (isEditing) {
                        stringResource(R.string.contraceptive_form_title_edit)
                    } else {
                        stringResource(R.string.contraceptive_form_title_new)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        item {
            Text(stringResource(R.string.contraceptive_form_type_label), style = MaterialTheme.typography.labelMedium)
        }
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
                verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
            ) {
                ContraceptiveMethodType.entries.forEach { methodType ->
                    TypeChip(
                        label = stringResource(methodType.labelRes),
                        selected = methodType == selectedType,
                        onClick = { type = methodType },
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = commercialName,
                onValueChange = { commercialName = it },
                label = { Text(stringResource(R.string.contraceptive_form_commercial_name_label)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            DateField(
                label = stringResource(R.string.contraceptive_form_start_date_label),
                date = startDate,
                locale = locale,
                onDateSelected = { startDate = it },
                allowFutureDates = false,
            )
        }

        selectedType?.let { t ->
            if (t.isImplant) {
                item {
                    Text(stringResource(R.string.contraceptive_form_arm_label), style = MaterialTheme.typography.labelMedium)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs)) {
                        ArmSide.entries.forEach { side ->
                            TypeChip(
                                label = stringResource(side.labelRes),
                                selected = side == armSide,
                                onClick = { armSide = side },
                            )
                        }
                    }
                }
            }
            if (t.isImplant || t.isIud) {
                item {
                    OutlinedTextField(
                        value = insertionProfessional,
                        onValueChange = { insertionProfessional = it },
                        label = { Text(stringResource(R.string.contraceptive_form_insertion_professional_label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    OutlinedTextField(
                        value = insertionLocation,
                        onValueChange = { insertionLocation = it },
                        label = { Text(stringResource(R.string.contraceptive_form_insertion_location_label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    DateField(
                        label = stringResource(R.string.contraceptive_form_expected_removal_date_label),
                        date = expectedRemovalDate,
                        locale = locale,
                        onDateSelected = { expectedRemovalDate = it },
                        allowClear = true,
                    )
                }
            }
            if (t.isPill) {
                item {
                    OutlinedTextField(
                        value = dosage,
                        onValueChange = { dosage = it },
                        label = { Text(stringResource(R.string.contraceptive_form_dosage_label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    OutlinedTextField(
                        value = regimen,
                        onValueChange = { regimen = it },
                        label = { Text(stringResource(R.string.contraceptive_form_regimen_label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (t.isInjectable || t.isPatch || t.isRing) {
                item {
                    DateField(
                        label = stringResource(R.string.contraceptive_form_last_application_date_label),
                        date = lastApplicationDate,
                        locale = locale,
                        onDateSelected = { lastApplicationDate = it },
                        allowFutureDates = false,
                        allowClear = true,
                    )
                }
                item {
                    OutlinedTextField(
                        value = intervalDaysText,
                        onValueChange = { value -> intervalDaysText = value.filter { it.isDigit() } },
                        label = { Text(stringResource(R.string.contraceptive_form_interval_days_label)) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.contraceptive_form_notes_label)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            Text(
                text = stringResource(R.string.contraceptive_form_safety_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            val colors = CycleTrackColors()
            Button(
                enabled = isValid,
                onClick = {
                    val t = selectedType ?: return@Button
                    val sDate = startDate ?: return@Button
                    val method = ContraceptiveMethod(
                        id = methodId,
                        userId = "",
                        type = t,
                        commercialName = commercialName.trim(),
                        startDate = sDate,
                        notes = notes.trim(),
                        armSide = armSide.takeIf { t.isImplant },
                        insertionProfessional = insertionProfessional.trim().takeIf { t.isImplant || t.isIud } ?: "",
                        insertionLocation = insertionLocation.trim().takeIf { t.isImplant || t.isIud } ?: "",
                        expectedRemovalDate = expectedRemovalDate.takeIf { t.isImplant || t.isIud },
                        dosage = dosage.trim().takeIf { t.isPill } ?: "",
                        regimen = regimen.trim().takeIf { t.isPill } ?: "",
                        lastApplicationDate = lastApplicationDate.takeIf { t.isInjectable || t.isPatch || t.isRing },
                        intervalDays = intervalDaysText.toIntOrNull().takeIf { t.isInjectable || t.isPatch || t.isRing },
                        nextApplicationDate = if (t.isInjectable || t.isPatch || t.isRing) {
                            val last = lastApplicationDate
                            val interval = intervalDaysText.toIntOrNull()
                            if (last != null && interval != null) last.plusDays(interval.toLong()) else null
                        } else {
                            null
                        },
                    )
                    if (isEditing) {
                        viewModel.saveMethod(method)
                    } else {
                        viewModel.switchMethod(method)
                    }
                    onBack()
                },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = colors.primary),
                modifier = Modifier.fillMaxWidth().height(CycleTrackDimens.buttonHeightLg),
            ) {
                Text(stringResource(R.string.contraceptive_form_save_button))
            }
            Spacer(Modifier.height(CycleTrackDimens.spacingMd))
        }
    }
}

@Composable
private fun TypeChip(label: String, selected: Boolean, onClick: () -> Unit) {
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
