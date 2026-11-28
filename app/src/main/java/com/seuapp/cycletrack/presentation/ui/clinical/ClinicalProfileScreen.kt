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
import androidx.compose.material.icons.filled.ArrowBack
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.ClinicalProfileViewModel

private data class ConditionDisplay(val condition: ClinicalCondition, val title: String, val subtitle: String)

private val conditionDisplays = listOf(
    ConditionDisplay(ClinicalCondition.REGULAR_GENERAL, "Ciclo regular / Geral", "Acompanhamento padrão do ciclo"),
    ConditionDisplay(
        ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS,
        "Endometriose / Adenomiose",
        "Foco em dor pélvica e impacto na rotina",
    ),
    ConditionDisplay(ClinicalCondition.PCOS, "SOP – Ovários Policísticos", "Foco em ciclos irregulares e sinais hormonais"),
    ConditionDisplay(ClinicalCondition.PMDD_SEVERE_PMS, "TDPM / TPM severa", "Foco em saúde mental e humor pré-menstrual"),
    ConditionDisplay(
        ClinicalCondition.PERIMENOPAUSE_MENOPAUSE,
        "Perimenopausa / Menopausa",
        "Foco em sintomas vasomotores e escapes",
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
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Voltar")
                }
                Text(
                    text = "Meu Perfil Clínico",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        item {
            Text(
                text = "Condições em foco",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Escolha uma ou mais. Isso adapta a tela de registro e o relatório médico.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(conditionDisplays) { display ->
            ConditionCard(
                title = display.title,
                subtitle = display.subtitle,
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
                        Text("Meu ciclo é irregular", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Oculta alertas de \"menstruação atrasada\" e mostra apenas a contagem do dia.",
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
                text = "Medicações de uso contínuo",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Aparecem no cabeçalho do relatório médico.",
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
                        Icon(Icons.Filled.Delete, contentDescription = "Remover", tint = colors.phaseMenstrual)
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
                        label = { Text("Nome do medicamento") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = medDosage,
                        onValueChange = { medDosage = it },
                        label = { Text("Dosagem (ex: 20 mg)") },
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
                        Text("Adicionar medicação")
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
