package com.seuapp.cycletrack.presentation.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.seuapp.cycletrack.presentation.ui.logging.LoggingSection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.util.AppLanguage
import com.seuapp.cycletrack.util.LocalizedDates
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle

enum class HomeDayKind { NONE, PERIOD, FERTILE, OVULATION, PREDICTED }

/**
 * Classifica os 7 dias de uma semana centrada em [today] usando apenas o
 * ciclo atual (sem histórico), suficiente para a faixa de dias da Home.
 */
fun classifyWeek(today: LocalDate, cycle: Cycle?): Map<LocalDate, HomeDayKind> {
    val result = mutableMapOf<LocalDate, HomeDayKind>()
    if (cycle == null) return result

    val periodDays = cycle.periodLength.coerceAtLeast(1)
    for (i in 0 until periodDays) {
        result[cycle.startDate.plusDays(i.toLong())] = HomeDayKind.PERIOD
    }
    val fertileStart: LocalDate? = cycle.fertileWindowStart
    val fertileEnd: LocalDate? = cycle.fertileWindowEnd
    if (fertileStart != null && fertileEnd != null) {
        var date: LocalDate = fertileStart
        while (!date.isAfter(fertileEnd)) {
            if (result[date] == null) result[date] = HomeDayKind.FERTILE
            date = date.plusDays(1)
        }
    }
    if (cycle.ovulationDate != null) {
        result[cycle.ovulationDate] = HomeDayKind.OVULATION
    }
    val range = cycle.nextPeriodRange()
    var predicted = range.start
    while (!predicted.isAfter(range.endInclusive)) {
        if (result[predicted] == null) result[predicted] = HomeDayKind.PREDICTED
        predicted = predicted.plusDays(1)
    }
    return result
}

@Composable
fun WeeklyDateStrip(today: LocalDate, cycle: Cycle?, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val colors = CycleTrackColors()
    val javaLocale = AppLanguage.javaLocale(LocalContext.current)
    val weekDays = classifyWeek(today, cycle)
    val startOfWeek = today.minusDays((today.dayOfWeek.value % 7).toLong())
    val days = (0..6).map { startOfWeek.plusDays(it.toLong()) }
    val tooltipState = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEach { date ->
                val isToday = date == today
                val kind = weekDays[date] ?: HomeDayKind.NONE
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = date.dayOfWeek.getDisplayName(TextStyle.NARROW, javaLocale).uppercase(javaLocale),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isToday) {
                        Text(
                            text = stringResource(R.string.home_today_label),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    val fill = when (kind) {
                        HomeDayKind.PERIOD -> colors.phaseMenstrual
                        HomeDayKind.FERTILE -> colors.success
                        HomeDayKind.OVULATION -> colors.phaseOvulation
                        HomeDayKind.PREDICTED -> colors.phaseMenstrual.copy(alpha = 0.3f)
                        HomeDayKind.NONE -> Color.Transparent
                    }
                    val textColor = when (kind) {
                        HomeDayKind.PERIOD -> Color.White
                        HomeDayKind.FERTILE, HomeDayKind.OVULATION -> Color.Black
                        HomeDayKind.NONE, HomeDayKind.PREDICTED -> MaterialTheme.colorScheme.onSurface
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clickable { onSelect(date) }
                            .background(fill, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${date.dayOfMonth}",
                            fontSize = 14.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = textColor
                        )
                    }
                }
            }
        }

        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = {
                PlainTooltip {
                    val legendItems = listOf(
                        colors.phaseMenstrual to stringResource(R.string.calendar_legend_period),
                        colors.success to stringResource(R.string.calendar_legend_fertile_window),
                        colors.phaseOvulation to stringResource(R.string.calendar_legend_ovulation),
                        colors.phaseMenstrual.copy(alpha = 0.3f)
                            .compositeOver(MaterialTheme.colorScheme.background) to
                            stringResource(R.string.calendar_legend_predicted_period)
                    )
                    Text(buildAnnotatedString {
                        legendItems.forEachIndexed { index, (color, label) ->
                            if (index > 0) append('\n')
                            withStyle(SpanStyle(color = color)) { append("● ") }
                            append(label)
                        }
                    })
                }
            },
            state = tooltipState,
            modifier = Modifier.align(Alignment.End),
            focusable = true
        ) {
            IconButton(onClick = { scope.launch { tooltipState.show() } }) {
                Icon(
                    Icons.Filled.Info,
                    contentDescription = stringResource(R.string.calendar_legend_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(CycleTrackDimens.iconXs)
                )
            }
        }
    }
}

private data class QuickAction(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val section: LoggingSection? = null,
    val highlighted: Boolean = false
)

@Composable
fun QuickActionsRow(onAction: (LoggingSection?) -> Unit) {
    val colors = CycleTrackColors()
    val actions = listOf(
        QuickAction(stringResource(R.string.quick_action_edit_period), Icons.Filled.Edit, highlighted = true),
        QuickAction(stringResource(R.string.quick_action_symptoms), Icons.Filled.Add, section = LoggingSection.SYMPTOMS),
        QuickAction(stringResource(R.string.quick_action_sex), Icons.Filled.Favorite, section = LoggingSection.SEX),
        QuickAction(stringResource(R.string.quick_action_test), Icons.Filled.Science, section = LoggingSection.PREGNANCY_TEST)
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        actions.forEach { action ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onAction(action.section) }
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            if (action.highlighted) colors.primary else MaterialTheme.colorScheme.surface,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        action.icon,
                        contentDescription = action.label,
                        tint = if (action.highlighted) colors.onPrimary else colors.onSurface,
                        modifier = Modifier.size(CycleTrackDimens.iconMd)
                    )
                }
                Spacer(Modifier.height(CycleTrackDimens.spacingXs))
                Text(
                    text = action.label,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(width = 72.dp, height = 32.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyCycleDataCard(cycleCount: Int, onRegisterPastCycles: () -> Unit) {
    val colors = CycleTrackColors()

    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(CycleTrackDimens.spacingMd),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = stringResource(R.string.empty_cycle_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(CycleTrackDimens.spacingSm))

            val needed2 = (2 - cycleCount).coerceAtLeast(0)
            val needed3 = (3 - cycleCount).coerceAtLeast(0)

            if (needed2 > 0) {
                ChecklistLine(
                    text = stringResource(R.string.empty_cycle_need_2),
                    tint = colors.primary
                )
                Spacer(Modifier.height(CycleTrackDimens.spacingXs))
            }
            if (needed3 > 0) {
                ChecklistLine(
                    text = stringResource(R.string.empty_cycle_need_3),
                    tint = colors.primary
                )
            }

            Spacer(Modifier.height(CycleTrackDimens.spacingMd))
            Button(
                onClick = onRegisterPastCycles,
                modifier = Modifier.fillMaxWidth().height(CycleTrackDimens.buttonHeightLg),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                shape = RoundedCornerShape(28.dp)
            ) {
                Text(stringResource(R.string.empty_cycle_register_button), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ChecklistLine(text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Filled.Check,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(CycleTrackDimens.iconXs)
        )
        Spacer(Modifier.width(CycleTrackDimens.spacingXs))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
