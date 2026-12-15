package com.seuapp.cycletrack.presentation.ui.clinical

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.ClinicalProfileViewModel

private data class ConditionDisplay(
    val condition: ClinicalCondition,
    @androidx.annotation.StringRes val titleRes: Int,
    @androidx.annotation.StringRes val subtitleRes: Int,
)

private val conditionDisplays = listOf(
    ConditionDisplay(ClinicalCondition.REGULAR_GENERAL, R.string.condition_regular_title, R.string.condition_regular_subtitle),
    ConditionDisplay(ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS, R.string.condition_endo_title, R.string.condition_endo_subtitle),
    ConditionDisplay(ClinicalCondition.PCOS, R.string.condition_pcos_title, R.string.condition_pcos_subtitle),
    ConditionDisplay(ClinicalCondition.PMDD_SEVERE_PMS, R.string.condition_pmdd_title, R.string.condition_pmdd_subtitle),
    ConditionDisplay(
        ClinicalCondition.PERIMENOPAUSE_MENOPAUSE,
        R.string.condition_perimenopause_title,
        R.string.condition_perimenopause_subtitle,
    ),
)

@Composable
fun ClinicalProfileScreen(
    onBack: () -> Unit = {},
    viewModel: ClinicalProfileViewModel = hiltViewModel(),
) {
    val colors = CycleTrackColors()
    val selectedConditions by viewModel.conditions.collectAsStateWithLifecycle()
    val irregularCycle by viewModel.irregularCycle.collectAsStateWithLifecycle()
    val medications by viewModel.medications.collectAsStateWithLifecycle()

    var medName by remember { mutableStateOf("") }
    var medDosage by remember { mutableStateOf("") }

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
                    text = stringResource(R.string.clinical_profile_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.clinical_profile_conditions_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.clinical_profile_conditions_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(conditionDisplays) { display ->
            ConditionCard(
                title = stringResource(display.titleRes),
                subtitle = stringResource(display.subtitleRes),
                selected = display.condition in selectedConditions,
                colors = colors,
                onClick = { viewModel.toggleCondition(display.condition) },
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.padding(CycleTrackDimens.spacingMd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.clinical_profile_irregular_title), fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.clinical_profile_irregular_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = irregularCycle, onCheckedChange = { viewModel.setIrregularCycle(it) })
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.clinical_profile_medications_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.clinical_profile_medications_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(medications) { medication ->
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.padding(CycleTrackDimens.spacingMd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(medication.name, fontWeight = FontWeight.SemiBold)
                        if (medication.dosage.isNotBlank()) {
                            Text(
                                medication.dosage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.removeMedication(medication.id) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.clinical_profile_remove_medication),
                            tint = colors.phaseMenstrual,
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    Modifier.padding(CycleTrackDimens.spacingMd),
                    verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm),
                ) {
                    OutlinedTextField(
                        value = medName,
                        onValueChange = { medName = it },
                        label = { Text(stringResource(R.string.clinical_profile_medication_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = medDosage,
                        onValueChange = { medDosage = it },
                        label = { Text(stringResource(R.string.clinical_profile_medication_dosage_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            viewModel.addMedication(medName, medDosage, null)
                            medName = ""
                            medDosage = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.clinical_profile_add_medication))
                    }
                }
            }
        }
    }
}

@Composable
private fun ConditionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    colors: CycleTrackColors,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) colors.primaryContainer else MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) colors.primary else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
            )
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier.padding(CycleTrackDimens.spacingMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = selected, onCheckedChange = { onClick() })
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = colors.primary)
            }
        }
    }
}
