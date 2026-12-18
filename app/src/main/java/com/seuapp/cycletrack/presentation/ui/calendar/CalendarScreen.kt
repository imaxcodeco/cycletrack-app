@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.seuapp.cycletrack.presentation.ui.calendar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.domain.model.Cycle
import com.seuapp.cycletrack.domain.usecase.FertileWindow
import com.seuapp.cycletrack.presentation.viewmodel.HomeViewModel
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.util.AppLanguage
import com.seuapp.cycletrack.util.LocalizedDates
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.CancellationException
import timber.log.Timber

private const val MONTHS_BACK = 12
private const val MONTHS_FORWARD = 12

internal enum class DayKind { NONE, PERIOD, FERTILE, OVULATION, PREDICTED, TODAY }

/**
 * Calendario com scroll continuo entre meses (estilo Flo) e bottom sheet
 * de detalhe ao tocar num dia.
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun CalendarScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    onLogDate: ((LocalDate) -> Unit)? = null,
) {
    val colors = CycleTrackColors()
    val context = LocalContext.current
    val locale = AppLanguage.current(context)
    val javaLocale = AppLanguage.javaLocale(context)
    val currentCycle by viewModel.currentCycle.collectAsStateWithLifecycle()
    val fertileWindow by viewModel.fertileWindow.collectAsStateWithLifecycle()
    val ovulationDate by viewModel.ovulationDate.collectAsStateWithLifecycle()
    val activePregnancy by viewModel.activePregnancy.collectAsStateWithLifecycle()
    val isInitialized by viewModel.isInitialized.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val month = YearMonth.from(today)
    val months = remember(month) { (-MONTHS_BACK..MONTHS_FORWARD).map { month.plusMonths(it.toLong()) } }
    var history by remember(month) { mutableStateOf<Result<List<Cycle>>?>(null) }
    var attempt by remember { mutableStateOf(0) }
    val cycles = history?.getOrNull().orEmpty()
    val forecast = currentCycle.takeIf { isInitialized && activePregnancy == null }
    val cycleDays = remember(cycles, forecast, fertileWindow, ovulationDate, today) {
        buildCycleDays(
            cycles = cycles,
            currentCycle = forecast,
            fertileWindow = fertileWindow.takeIf { forecast != null },
            ovulationDate = ovulationDate.takeIf { forecast != null },
            today = today,
        )
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = MONTHS_BACK + 1)
    var sheetDate by remember { mutableStateOf<LocalDate?>(null) }

    LaunchedEffect(month, attempt) {
        history = null
        viewModel.refreshCurrentCycle()
        history = try {
            Result.success(viewModel.readCalendarHistory(months.first().atDay(1), months.last().atEndOfMonth()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to read calendar history")
            Result.failure(e)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            horizontal = CycleTrackDimens.spacingMd,
            vertical = CycleTrackDimens.spacingLg
        ),
        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingLg)
    ) {
        stickyHeader {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = com.seuapp.cycletrack.R.drawable.icon_calendar_heart),
                            contentDescription = null,
                            modifier = Modifier.size(CycleTrackDimens.iconMd)
                        )
                        Spacer(Modifier.width(CycleTrackDimens.spacingXs))
                        Text(stringResource(R.string.calendar_legend_title), style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                    Row(horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingMd)) {
                        Column(Modifier.weight(1f)) {
                            LegendRow(colors.phaseMenstrual, stringResource(R.string.calendar_legend_period))
                            LegendRow(colors.success, stringResource(R.string.calendar_legend_fertile_window))
                        }
                        Column(Modifier.weight(1f)) {
                            LegendRow(colors.phaseOvulation, stringResource(R.string.calendar_legend_ovulation))
                            LegendRow(colors.phaseMenstrual.copy(alpha = 0.35f), stringResource(R.string.calendar_legend_predicted_period))
                        }
                    }
                    if (history == null) {
                        Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (history?.isFailure == true) {
                        Text(stringResource(R.string.calendar_history_error), color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.storage_try_again)) }
                    }
                }
            }
        }

        items(months) { month ->
            MonthSection(
                month = month,
                today = today,
                javaLocale = javaLocale,
                cycleDays = cycleDays,
                onDayClick = { date -> sheetDate = date }
            )
        }
    }

    val sheetState = rememberModalBottomSheetState()
    sheetDate?.let { date ->
        ModalBottomSheet(
            onDismissRequest = { sheetDate = null },
            sheetState = sheetState
        ) {
            DayDetailContent(
                date = date,
                currentCycle = cycles.firstOrNull { !it.startDate.isAfter(date) },
                cycleDays = cycleDays,
                locale = locale,
                onLog = onLogDate?.takeUnless { date.isAfter(today) }?.let { logDate ->
                    {
                        sheetDate = null
                        logDate(date)
                    }
                },
            )
        }
    }
}

internal fun calendarOffset(first: LocalDate): Int = first.dayOfWeek.value % 7

@Composable
private fun MonthSection(
    month: YearMonth,
    today: LocalDate,
    javaLocale: Locale,
    cycleDays: Map<LocalDate, DayKind>,
    onDayClick: (LocalDate) -> Unit
) {
    Column {
        Text(
            text = month.month.getDisplayName(TextStyle.FULL, javaLocale).lowercase(javaLocale),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(CycleTrackDimens.spacingSm))

        Card(
            shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(CycleTrackDimens.spacingSm)) {
                Row(Modifier.fillMaxWidth()) {
                    val sunday = DayOfWeek.SUNDAY
                    (0..6).map { sunday.plus(it.toLong()).getDisplayName(TextStyle.NARROW, javaLocale) }.forEach { label ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(CycleTrackDimens.spacingXs))

                val first = month.atDay(1)
                val offset = calendarOffset(first)
                val daysInMonth = month.lengthOfMonth()
                val cells = offset + daysInMonth
                val rows = (cells + 6) / 7

                for (row in 0 until rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for (column in 0 until 7) {
                            val cellIndex = row * 7 + column
                            val dayNumber = cellIndex - offset + 1
                            if (dayNumber < 1 || dayNumber > daysInMonth) {
                                Box(Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                val date = month.atDay(dayNumber)
                                val kind = cycleDays[date] ?: DayKind.NONE
                                DayCell(
                                    date = date,
                                    kind = kind,
                                    today = date == today,
                                    onClick = { onDayClick(date) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayDetailContent(
    date: LocalDate,
    currentCycle: Cycle?,
    cycleDays: Map<LocalDate, DayKind>,
    locale: AppLocale,
    onLog: (() -> Unit)?,
) {
    val cycleDay = currentCycle?.let { cycle ->
        (date.toEpochDay() - cycle.startDate.toEpochDay()).toInt() + 1
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CycleTrackDimens.spacingMd, vertical = CycleTrackDimens.spacingSm)
    ) {
        Text(
            text = LocalizedDates.formatLongWithYear(date, locale),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        if (cycleDay != null && cycleDay > 0) {
            Spacer(Modifier.height(CycleTrackDimens.spacingXs))
            Text(
                text = stringResource(R.string.calendar_cycle_day, cycleDay),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(CycleTrackDimens.spacingSm))
        Text(
            text = describeDay(date, cycleDays),
            style = MaterialTheme.typography.bodyLarge
        )
        if (onLog != null) {
            Spacer(Modifier.height(CycleTrackDimens.spacingSm))
            Button(onClick = onLog, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.calendar_log_date))
            }
        }
        Spacer(Modifier.height(CycleTrackDimens.spacingLg))
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    kind: DayKind,
    today: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CycleTrackColors()
    val locale = AppLanguage.current(LocalContext.current)
    val dateLabel = LocalizedDates.formatLongWithYear(date, locale)
    val kindDescription = dayKindDescription(kind)
    val fill = when (kind) {
        DayKind.PERIOD -> colors.phaseMenstrual
        DayKind.FERTILE -> colors.success
        DayKind.OVULATION -> colors.phaseOvulation
        DayKind.PREDICTED -> colors.phaseMenstrual.copy(alpha = 0.35f)
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(3.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(fill, CircleShape)
                .then(
                    if (today) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                    } else {
                        Modifier
                    }
                )
                .clickable { onClick() }
                .semantics { contentDescription = "$dateLabel. $kindDescription" },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${date.dayOfMonth}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (today) FontWeight.Bold else FontWeight.Normal,
                color = when (kind) {
                    DayKind.PERIOD -> Color.White
                    DayKind.FERTILE, DayKind.OVULATION -> Color.Black
                    DayKind.NONE, DayKind.TODAY, DayKind.PREDICTED -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 1.dp)
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.size(CycleTrackDimens.spacingSm))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun describeDay(date: LocalDate, cycleDays: Map<LocalDate, DayKind>): String =
    dayKindDescription(cycleDays[date] ?: DayKind.NONE)

@Composable
private fun dayKindDescription(kind: DayKind): String = when (kind) {
    DayKind.PERIOD -> stringResource(R.string.calendar_day_period)
    DayKind.FERTILE -> stringResource(R.string.calendar_day_fertile)
    DayKind.OVULATION -> stringResource(R.string.calendar_day_ovulation)
    DayKind.PREDICTED -> stringResource(R.string.calendar_day_predicted)
    else -> stringResource(R.string.calendar_day_none)
}

internal fun buildCycleDays(
    cycles: List<Cycle>,
    currentCycle: Cycle?,
    fertileWindow: FertileWindow?,
    ovulationDate: LocalDate?,
    today: LocalDate,
): Map<LocalDate, DayKind> {
    val result = mutableMapOf<LocalDate, DayKind>()
    // Dias de menstruação de todos os ciclos registrados (histórico completo).
    cycles.forEach { cycle ->
        val periodDays = cycle.periodLength.coerceAtLeast(1)
        for (i in 0 until periodDays) {
            result[cycle.startDate.plusDays(i.toLong())] = DayKind.PERIOD
        }
    }
    // Janela fértil e ovulação de cada ciclo (sem sobrescrever dias de menstruação).
    cycles.forEach { cycle ->
        val fertileStart = cycle.fertileWindowStart
        val fertileEnd = cycle.fertileWindowEnd
        if (fertileStart != null && fertileEnd != null) {
            var date: LocalDate = fertileStart
            while (!date.isAfter(fertileEnd)) {
                if (date.isBefore(today) && result[date] == null) result[date] = DayKind.FERTILE
                date = date.plusDays(1L)
            }
        }
        val ovulation = cycle.ovulationDate
        if (ovulation != null && ovulation.isBefore(today) && result[ovulation] != DayKind.PERIOD) {
            result[ovulation] = DayKind.OVULATION
        }
    }
    fertileWindow?.let { window ->
        var date = maxOf(window.start, today)
        while (!date.isAfter(window.end)) {
            if (result[date] == null) result[date] = DayKind.FERTILE
            date = date.plusDays(1)
        }
    }
    if (ovulationDate != null && !ovulationDate.isBefore(today) && result[ovulationDate] != DayKind.PERIOD) {
        result[ovulationDate] = DayKind.OVULATION
    }
    currentCycle?.nextPeriodRange()?.let { range ->
        var predicted = range.start
        while (!predicted.isAfter(range.endInclusive)) {
            if (result[predicted] == null) result[predicted] = DayKind.PREDICTED
            predicted = predicted.plusDays(1)
        }
    }
    return result
}
