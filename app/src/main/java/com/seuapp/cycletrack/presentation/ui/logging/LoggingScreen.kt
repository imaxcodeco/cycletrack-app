@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.seuapp.cycletrack.presentation.ui.logging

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalOptionLabels
import com.seuapp.cycletrack.domain.usecase.clinical.GenericLogOptionLabels
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCatalog
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEventType
import com.seuapp.cycletrack.presentation.viewmodel.ClinicalProfileViewModel
import com.seuapp.cycletrack.presentation.viewmodel.ContraceptiveViewModel
import com.seuapp.cycletrack.domain.usecase.PeriodRegistration
import com.seuapp.cycletrack.presentation.viewmodel.LoggingFailure
import com.seuapp.cycletrack.presentation.viewmodel.SymptomViewModel
import com.seuapp.cycletrack.util.AppLanguage
import com.seuapp.cycletrack.util.ResolvedTemperatureUnit
import com.seuapp.cycletrack.util.TemperatureUnit
import java.time.LocalDate
import java.time.format.TextStyle

private data class LogCategory(
    val key: String,
    @androidx.annotation.StringRes val titleRes: Int,
    @androidx.annotation.StringRes val subtitleRes: Int? = null,
    val options: List<String>,
)

private data class ClinicalBlock(
    val condition: ClinicalCondition,
    @androidx.annotation.StringRes val titleRes: Int,
    val category: String,
    val options: List<String>,
)

/**
 * Blocos condicionais exibidos conforme o Perfil Clínico (ou via "mostrar todos"). As
 * `options` são chaves estáveis persistidas (nunca traduzidas) — a exibição localizada
 * passa por [ClinicalOptionLabels], usada nos sites de renderização dos chips.
 */
private val clinicalBlocks = listOf(
    ClinicalBlock(
        ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS,
        R.string.logging_block_pain_location_title,
        ClinicalCatalog.CAT_PAIN_LOCATION,
        listOf("Pélvica", "Lombar", "Intestinal / ao evacuar", "Urinária / ao urinar", "Durante/após relação (dispareunia)"),
    ),
    ClinicalBlock(
        ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS,
        R.string.logging_block_gi_title,
        ClinicalCatalog.CAT_GASTROINTESTINAL,
        listOf("Inchaço abdominal severo (Endo belly)", "Náusea", "Diarreia", "Constipação"),
    ),
    ClinicalBlock(
        ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS,
        R.string.logging_block_routine_impact_title,
        ClinicalCatalog.CAT_ROUTINE_IMPACT,
        listOf(
            ClinicalCatalog.IMPACT_NORMAL,
            ClinicalCatalog.IMPACT_DIFFICULTY,
            ClinicalCatalog.IMPACT_MISSED,
            ClinicalCatalog.IMPACT_ER,
        ),
    ),
    ClinicalBlock(
        ClinicalCondition.PCOS,
        R.string.logging_block_hormonal_title,
        ClinicalCatalog.CAT_HORMONAL_SIGNS,
        listOf("Acne inflamatória", "Queda de cabelo", "Oleosidade excessiva", "Fadiga extrema", "Compulsão por doces"),
    ),
    ClinicalBlock(
        ClinicalCondition.PCOS,
        R.string.logging_block_cervical_mucus_title,
        ClinicalCatalog.CAT_CERVICAL_MUCUS,
        listOf("Seco", "Pegajoso", "Cremoso", "Clara de ovo"),
    ),
    ClinicalBlock(
        ClinicalCondition.PMDD_SEVERE_PMS,
        R.string.logging_block_emotional_title,
        ClinicalCatalog.CAT_EMOTIONAL,
        listOf("Ansiedade aguda", "Irritabilidade / Raiva", "Tristeza profunda / Choro fácil", "Insônia", "Névoa mental (brain fog)"),
    ),
    ClinicalBlock(
        ClinicalCondition.PERIMENOPAUSE_MENOPAUSE,
        R.string.logging_block_vasomotor_title,
        ClinicalCatalog.CAT_VASOMOTOR,
        listOf("Fogachos / Ondas de calor", "Suores noturnos", "Secura vaginal", "Palpitações"),
    ),
)

// As 9 categorias genéricas abaixo ("+ Mostrar todos os sintomas") não alimentam o
// relatório/PDF (não estão em ClinicalCatalog.FREQUENCY_CATEGORIES) — mas ainda assim
// localizadas via GenericLogOptionLabels, mantendo `key` como identificador estável.
private val categories = listOf(
    LogCategory(
        key = "Testes de ovulação",
        titleRes = R.string.logging_category_ovulation_title,
        subtitleRes = R.string.logging_category_ovulation_subtitle,
        options = listOf("Não fiz testes", "Teste: positivo", "Teste: negativo", "Confirmado por outro método")
    ),
    LogCategory(
        key = "Sexo e libido",
        titleRes = R.string.logging_category_sex_title,
        options = listOf(
            "Não fiz sexo", "Sexo com proteção", "Sexo sem proteção", "Sexo oral", "Sexo anal",
            "Masturbação", "Toque sensual", "Brinquedos sexuais", "Orgasmo",
            "Libido alta", "Libido neutra", "Libido baixa"
        )
    ),
    LogCategory(
        key = "Humor",
        titleRes = R.string.logging_category_mood_title,
        options = listOf(
            "Calma", "Feliz", "Energética", "Alegre", "Mudanças de humor", "Irritada", "Triste",
            "Ansiosa", "Desanimada", "Culpada", "Pensamentos obsessivos", "Pouca energia",
            "Apática", "Confusa", "Muito autocrítica"
        )
    ),
    LogCategory(
        key = "Sintomas",
        titleRes = R.string.logging_category_symptoms_title,
        options = listOf(
            "Está tudo bem", "Cólicas", "Seios sensíveis", "Dor de cabeça", "Acne", "Dor nas costas",
            "Fadiga", "Desejos", "Insônia", "Dor abdominal", "Coceira vaginal", "Ressecamento vaginal"
        )
    ),
    LogCategory(
        key = "Secreção vaginal",
        titleRes = R.string.logging_category_discharge_title,
        options = listOf(
            "Sem secreção", "Pastosa", "Aquosa", "Viscosa", "Clara de ovo",
            "Sangramento de escape", "Corrimento incomum", "Branca grumosa", "Cinza"
        )
    ),
    LogCategory(
        key = "Digestão e fezes",
        titleRes = R.string.logging_category_digestion_title,
        options = listOf("Náusea", "Inchaço", "Prisão de ventre", "Diarreia")
    ),
    LogCategory(
        key = "Testes de gravidez",
        titleRes = R.string.logging_category_pregnancy_test_title,
        options = listOf("Não fiz testes", "Positivo", "Negativo", "Linha fraca")
    ),
    LogCategory(
        key = "Outros",
        titleRes = R.string.logging_category_other_title,
        options = listOf(
            "Viagem", "Estresse", "Meditação", "Registros em diário",
            "Exercícios de Kegel", "Exercícios de respiração", "Doença ou ferimento", "Álcool"
        )
    ),
    LogCategory(
        key = "Atividade física",
        titleRes = R.string.logging_category_activity_title,
        options = listOf(
            "Não me exercitei", "Ioga", "Academia", "Aeróbica e dança",
            "Natação", "Esportes de equipe", "Corrida", "Ciclismo", "Caminhada"
        )
    )
)

/**
 * Tela de registro diario: fluxo, ovulacao, sexo, humor, sintomas, secrecao,
 * digestao, testes de gravidez, estilo de vida, atividade fisica, peso e temperatura.
 */
@Composable
fun LoggingScreen(
    initialSection: LoggingSection? = null,
    viewModel: SymptomViewModel = hiltViewModel(),
    clinicalProfileViewModel: ClinicalProfileViewModel = hiltViewModel(),
    contraceptiveViewModel: ContraceptiveViewModel = hiltViewModel(),
    onBack: (() -> Unit)? = null,
    initialDate: LocalDate = LocalDate.now(),
) {
    val colors = CycleTrackColors()
    val context = LocalContext.current
    val locale = AppLanguage.current(context)
    val temperatureUnit = TemperatureUnit.resolved(context)
    val symptoms by viewModel.symptoms.collectAsStateWithLifecycle()
    val periodLogMessage by viewModel.periodLogMessage.collectAsStateWithLifecycle()
    val failure by viewModel.error.collectAsStateWithLifecycle()
    val loadErrorMessage = stringResource(R.string.logging_load_error)
    val saveErrorMessage = stringResource(R.string.logging_save_error)
    val retryLabel = stringResource(R.string.storage_try_again)
    val activeConditions by clinicalProfileViewModel.conditions.collectAsStateWithLifecycle()
    val activeContraceptiveMethod by contraceptiveViewModel.activeMethod.collectAsStateWithLifecycle()
    val contraceptiveEvents by contraceptiveViewModel.events.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedEpochDay by rememberSaveable(initialDate) { mutableStateOf(initialDate.toEpochDay()) }
    val selectedDate = LocalDate.ofEpochDay(selectedEpochDay)
    val recentDates = remember(initialDate) {
        val dates = (0..13).map { LocalDate.now().minusDays(it.toLong()) }
        if (initialDate in dates) dates else listOf(initialDate) + dates
    }
    var weightText by remember { mutableStateOf("") }
    var temperatureText by remember { mutableStateOf("") }
    var painValue by remember { mutableStateOf(0f) }
    var noteText by remember { mutableStateOf("") }
    var basalTempText by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(initialSection != null) }
    val listState = rememberLazyListState()

    // Lista de chaves na MESMA ordem em que os itens são emitidos no LazyColumn abaixo —
    // usada só para calcular o índice de rolagem quando se chega via atalho (initialSection).
    // Se a ordem/condições dos itens do LazyColumn mudarem, atualizar aqui também.
    val flatItemKeys = remember(activeConditions, activeContraceptiveMethod, showAll) {
        buildList {
            add("title")
            add("date_picker")
            add("period_button")
            add("flow")
            add("pain")
            add("medication")
            if (activeContraceptiveMethod?.type?.isPill == true) add("contraceptive_pill")
            add("notes")
            addAll(clinicalBlocks.filter { it.condition in activeConditions || showAll }.map { it.category })
            if (ClinicalCondition.PCOS in activeConditions || showAll) add("basal_temp")
            add("show_all_toggle")
            if (showAll) addAll(categories.map { it.key })
            add("weight_temp")
        }
    }

    LaunchedEffect(initialSection, flatItemKeys) {
        val targetKey = initialSection?.categoryKey ?: return@LaunchedEffect
        val index = flatItemKeys.indexOf(targetKey)
        if (index >= 0) listState.animateScrollToItem(index)
    }

    LaunchedEffect(selectedDate) {
        viewModel.loadSymptoms(selectedDate)
    }

    LaunchedEffect(symptoms, temperatureUnit) {
        weightText = symptoms.find { it.category == "Peso" }?.value?.let(::formatMeasurement) ?: ""
        temperatureText = symptoms.find { it.category == "Temperatura" }?.value
            ?.let { formatMeasurement(TemperatureUnit.fromCelsiusForDisplay(it, context)) } ?: ""
        painValue = symptoms.find { it.category == ClinicalCatalog.CAT_PAIN }?.value?.toFloat() ?: 0f
        noteText = symptoms.find { it.category == ClinicalCatalog.CAT_NOTE }?.notes ?: ""
        basalTempText = symptoms.find { it.category == ClinicalCatalog.CAT_BASAL_TEMP }?.value
            ?.let { formatMeasurement(TemperatureUnit.fromCelsiusForDisplay(it, context)) } ?: ""
    }

    LaunchedEffect(failure) {
        val error = failure ?: return@LaunchedEffect
        val loadFailed = error == LoggingFailure.LOAD
        val result = snackbarHostState.showSnackbar(
            message = if (loadFailed) loadErrorMessage else saveErrorMessage,
            actionLabel = retryLabel.takeIf { loadFailed },
        )
        viewModel.consumeError(error)
        if (result == SnackbarResult.ActionPerformed) viewModel.loadSymptoms(selectedDate)
    }

    val periodMessageResource = when (periodLogMessage) {
        PeriodRegistration.FIRST, PeriodRegistration.NEW -> R.string.logging_period_saved
        PeriodRegistration.HISTORICAL -> R.string.logging_period_history_saved
        PeriodRegistration.ALREADY_RECORDED -> R.string.logging_period_already_saved
        PeriodRegistration.SAME_PERIOD -> R.string.logging_period_same
        null -> null
    }
    val periodMessage = periodMessageResource?.let { stringResource(it) }
    LaunchedEffect(periodLogMessage) {
        if (periodMessage != null) {
            snackbarHostState.showSnackbar(periodMessage)
            viewModel.consumePeriodLogMessage()
        }
    }

    fun isSelected(category: String, option: String): Boolean =
        symptoms.any { it.category == category && it.name == option }

    fun isContraceptiveEventLogged(type: ContraceptiveEventType, date: LocalDate): Boolean =
        contraceptiveEvents.any { it.type == type && it.date == date }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            horizontal = CycleTrackDimens.spacingMd,
            vertical = CycleTrackDimens.spacingLg
        ),
        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingMd)
    ) {
        item(key = "title") {
            if (onBack != null) {
                Row {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            }
            Text(
                text = stringResource(R.string.logging_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.logging_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item(key = "date_picker") {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                LazyRow(
                    contentPadding = PaddingValues(
                        horizontal = CycleTrackDimens.spacingSm,
                        vertical = CycleTrackDimens.spacingSm
                    ),
                    horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs)
                ) {
                    val javaLocale = AppLanguage.javaLocale(context)
                    items(recentDates) { date ->
                        val isSelectedDate = date == selectedDate
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .background(
                                    if (isSelectedDate) colors.primary else Color.Transparent,
                                    RoundedCornerShape(CycleTrackDimens.radiusMd)
                                )
                                .clickable { selectedEpochDay = date.toEpochDay() }
                                .padding(horizontal = CycleTrackDimens.spacingSm, vertical = 6.dp)
                        ) {
                            Text(
                                text = date.month.getDisplayName(TextStyle.SHORT, javaLocale),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelectedDate) colors.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${date.dayOfMonth}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelectedDate) colors.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        item(key = "period_button") {
            Button(
                onClick = { viewModel.logPeriodStart(selectedDate) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.phaseMenstrual,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Filled.WaterDrop, contentDescription = null)
                Spacer(Modifier.width(CycleTrackDimens.spacingSm))
                Text(stringResource(R.string.logging_period_started_button))
            }
        }

        // ---------- Bloco base (sempre visível) ----------
        item(key = "flow") {
            SectionCard(
                title = stringResource(R.string.logging_section_flow_title),
                subtitle = stringResource(R.string.logging_section_flow_subtitle),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
                    verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs)
                ) {
                    ClinicalCatalog.FLOW_VALUES.forEach { option ->
                        LogChip(
                            text = ClinicalOptionLabels.label(option, locale),
                            selected = isSelected(ClinicalCatalog.CAT_FLOW, option),
                            onClick = { viewModel.toggleSymptom(selectedDate, ClinicalCatalog.CAT_FLOW, option) }
                        )
                    }
                }
            }
        }

        item(key = "pain") {
            SectionCard(
                title = stringResource(R.string.logging_section_pain_title),
                subtitle = stringResource(R.string.logging_section_pain_subtitle),
            ) {
                Text(
                    text = stringResource(R.string.logging_pain_value, painValue.toInt()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = painValue,
                    onValueChange = { painValue = it },
                    valueRange = 0f..10f,
                    steps = 9,
                    onValueChangeFinished = {
                        viewModel.saveMeasurement(selectedDate, ClinicalCatalog.CAT_PAIN, painValue.toDouble())
                    }
                )
            }
        }

        item(key = "medication") {
            SectionCard(
                title = stringResource(R.string.logging_section_medication_title),
                subtitle = stringResource(R.string.logging_section_medication_subtitle),
            ) {
                LogChip(
                    text = stringResource(R.string.logging_medication_chip),
                    selected = isSelected(ClinicalCatalog.CAT_MEDICATION_TODAY, "Analgésico"),
                    onClick = {
                        viewModel.toggleSymptom(selectedDate, ClinicalCatalog.CAT_MEDICATION_TODAY, "Analgésico")
                    }
                )
            }
        }

        // Seção condicional (seção 7): só aparece quando há método contraceptivo ativo, e só
        // mostra o atalho relevante para o tipo — sangramento/dor seguem só no bloco base acima,
        // sem campo espelhado aqui.
        activeContraceptiveMethod?.let { method ->
            if (method.type.isPill) {
                item(key = "contraceptive_pill") {
                    SectionCard(title = stringResource(R.string.logging_section_contraceptive_title)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
                            verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
                        ) {
                            LogChip(
                                text = stringResource(R.string.logging_contraceptive_pill_taken),
                                selected = isContraceptiveEventLogged(ContraceptiveEventType.PILL_TAKEN, selectedDate),
                                onClick = { contraceptiveViewModel.toggleQuickEvent(ContraceptiveEventType.PILL_TAKEN, selectedDate) }
                            )
                            LogChip(
                                text = stringResource(R.string.logging_contraceptive_pill_missed),
                                selected = isContraceptiveEventLogged(ContraceptiveEventType.PILL_MISSED, selectedDate),
                                onClick = { contraceptiveViewModel.toggleQuickEvent(ContraceptiveEventType.PILL_MISSED, selectedDate) }
                            )
                        }
                    }
                }
            }
        }

        item(key = "notes") {
            SectionCard(title = stringResource(R.string.logging_section_notes_title)) {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = {
                        noteText = it
                        viewModel.saveNote(selectedDate, it)
                    },
                    label = { Text(stringResource(R.string.logging_notes_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // ---------- Blocos condicionais (por condição do Perfil Clínico) ----------
        items(
            clinicalBlocks.filter { it.condition in activeConditions || showAll },
            key = { it.category },
        ) { block ->
            if (block.category == ClinicalCatalog.CAT_EMOTIONAL) {
                // Bloco emocional: cada sintoma com intensidade Leve / Moderada / Intensa.
                SectionCard(
                    title = stringResource(block.titleRes),
                    subtitle = stringResource(R.string.logging_block_emotional_subtitle),
                ) {
                    block.options.forEach { option ->
                        val current = symptoms.find {
                            it.category == block.category && it.name == option
                        }?.severity
                        EmotionalSymptomRow(
                            name = ClinicalOptionLabels.label(option, locale),
                            currentSeverity = current,
                            onSelect = { severity ->
                                viewModel.setSymptomIntensity(
                                    selectedDate,
                                    block.category,
                                    option,
                                    severity,
                                )
                            },
                        )
                    }
                }
            } else {
                SectionCard(title = stringResource(block.titleRes)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
                        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs)
                    ) {
                        block.options.forEach { option ->
                            LogChip(
                                text = ClinicalOptionLabels.label(option, locale),
                                selected = isSelected(block.category, option),
                                onClick = { viewModel.toggleSymptom(selectedDate, block.category, option) }
                            )
                        }
                    }
                }
            }
        }

        // Temperatura basal (SOP): campo numérico opcional.
        if (ClinicalCondition.PCOS in activeConditions || showAll) {
            item(key = "basal_temp") {
                SectionCard(
                    title = stringResource(R.string.logging_section_basal_temp_title),
                    subtitle = stringResource(R.string.logging_section_basal_temp_subtitle, temperatureUnit.symbol),
                ) {
                    val example = if (temperatureUnit == ResolvedTemperatureUnit.CELSIUS) "36.5" else "97.7"
                    OutlinedTextField(
                        value = basalTempText,
                        onValueChange = { text ->
                            basalTempText = text
                            val celsius = text.toMeasurementOrNull()
                                ?.let { TemperatureUnit.toCelsiusForStorage(it, context) }
                            viewModel.saveMeasurement(
                                selectedDate,
                                ClinicalCatalog.CAT_BASAL_TEMP,
                                celsius,
                            )
                        },
                        label = { Text(stringResource(R.string.logging_basal_temp_placeholder, example)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item(key = "show_all_toggle") {
            OutlinedButton(
                onClick = { showAll = !showAll },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (showAll) {
                        stringResource(R.string.logging_show_less_button)
                    } else {
                        stringResource(R.string.logging_show_all_button)
                    },
                )
            }
        }

        if (showAll) {
            items(categories, key = { it.key }) { category ->
                SectionCard(
                    title = stringResource(category.titleRes),
                    subtitle = category.subtitleRes?.let { stringResource(it) },
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
                        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs)
                    ) {
                        category.options.forEach { option ->
                            val selected = isSelected(category.key, option)
                            LogChip(
                                text = GenericLogOptionLabels.label(option, locale),
                                selected = selected,
                                onClick = { viewModel.toggleSymptom(selectedDate, category.key, option) }
                            )
                        }
                    }
                }
            }
        }

        item(key = "weight_temp") {
            SectionCard(title = stringResource(R.string.logging_section_weight_temp_title)) {
                Row(horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingSm)) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { text ->
                            weightText = text
                            viewModel.saveMeasurement(selectedDate, "Peso", text.toMeasurementOrNull())
                        },
                        label = { Text(stringResource(R.string.logging_weight_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = temperatureText,
                        onValueChange = { text ->
                            temperatureText = text
                            val celsius = text.toMeasurementOrNull()
                                ?.let { TemperatureUnit.toCelsiusForStorage(it, context) }
                            viewModel.saveMeasurement(selectedDate, "Temperatura", celsius)
                        },
                        label = { Text(stringResource(R.string.logging_temp_label, temperatureUnit.symbol)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = stringResource(
                        R.string.logging_autosave_notice,
                        com.seuapp.cycletrack.util.LocalizedDates.formatLong(selectedDate, locale),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(CycleTrackDimens.spacingMd)
                )
            }
        }
    }
    }
}

@Composable
private fun SectionCard(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(CycleTrackDimens.spacingSm))
            content()
        }
    }
}

private fun String.toMeasurementOrNull(): Double? =
    trim().replace(",", ".").toDoubleOrNull()

private fun formatMeasurement(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

@Composable
private fun LogChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = CycleTrackColors()
    Box(
        modifier = Modifier
            .background(
                if (selected) colors.primary else colors.surfaceVariant,
                RoundedCornerShape(CycleTrackDimens.radiusSm)
            )
            .clickable { onClick() }
            .padding(horizontal = CycleTrackDimens.spacingSm, vertical = CycleTrackDimens.spacingXs)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Linha de sintoma emocional com seletor de intensidade (Leve / Moderada / Intensa). */
@Composable
private fun EmotionalSymptomRow(
    name: String,
    currentSeverity: Int?,
    onSelect: (Int?) -> Unit,
) {
    val intensities = listOf(
        ClinicalCatalog.INTENSITY_MILD to stringResource(R.string.logging_intensity_mild),
        ClinicalCatalog.INTENSITY_MODERATE to stringResource(R.string.logging_intensity_moderate),
        ClinicalCatalog.INTENSITY_SEVERE to stringResource(R.string.logging_intensity_severe),
    )
    Column(Modifier.padding(vertical = CycleTrackDimens.spacingXs)) {
        Text(text = name, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(CycleTrackDimens.spacingXs))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
            verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
        ) {
            intensities.forEach { (severity, label) ->
                LogChip(
                    text = label,
                    selected = currentSeverity == severity,
                    // Tocar na intensidade já selecionada limpa o registro do sintoma.
                    onClick = { onSelect(if (currentSeverity == severity) null else severity) },
                )
            }
        }
    }
}
