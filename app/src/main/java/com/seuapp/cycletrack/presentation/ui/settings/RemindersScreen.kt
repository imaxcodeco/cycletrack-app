package com.seuapp.cycletrack.presentation.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.ReminderViewModel
import com.seuapp.cycletrack.reminders.ReminderNotifier
import com.seuapp.cycletrack.reminders.ReminderType

private data class ReminderDisplay(
    val type: ReminderType,
    @androidx.annotation.StringRes val titleRes: Int,
    @androidx.annotation.StringRes val subtitleRes: Int,
)

private val reminderDisplays = listOf(
    ReminderDisplay(ReminderType.PERIOD, R.string.reminder_card_period_title, R.string.reminder_card_period_subtitle),
    ReminderDisplay(ReminderType.OVULATION, R.string.reminder_card_ovulation_title, R.string.reminder_card_ovulation_subtitle),
    ReminderDisplay(ReminderType.DAILY_TIP, R.string.reminder_card_daily_tip_title, R.string.reminder_card_daily_tip_subtitle),
)

private val timeOptions = listOf("08:00", "12:00", "20:00")

/**
 * Lembretes agendados de verdade via WorkManager (ver ReminderScheduler). Opt-in: tudo
 * começa desligado; ao ligar, pede a permissão de notificação no Android 13+.
 */
@Composable
fun RemindersScreen(
    onBack: () -> Unit = {},
    viewModel: ReminderViewModel = hiltViewModel(),
) {
    val states by viewModel.states.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* resultado tratado pelo sistema; se negado, o lembrete fica salvo mas não notifica */ }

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
                    text = stringResource(R.string.reminders_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        items(reminderDisplays) { display ->
            val state = states[display.type]
            ReminderCard(
                display = display,
                enabled = state?.enabled ?: false,
                selectedTime = state?.time ?: display.type.defaultTime,
                onEnabledChange = { enable ->
                    if (enable &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !ReminderNotifier.hasPermission(context)
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    viewModel.setEnabled(display.type, enable)
                },
                onTimeSelected = { viewModel.setTime(display.type, it) },
            )
        }
    }
}

@Composable
private fun ReminderCard(
    display: ReminderDisplay,
    enabled: Boolean,
    selectedTime: String,
    onEnabledChange: (Boolean) -> Unit,
    onTimeSelected: (String) -> Unit,
) {
    Card(
        shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(display.titleRes),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(display.subtitleRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = enabled, onCheckedChange = onEnabledChange)
            }

            if (enabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = CycleTrackDimens.spacingSm),
                    horizontalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingXs),
                ) {
                    timeOptions.forEach { time ->
                        TimeChip(
                            time = time,
                            selected = time == selectedTime,
                            onClick = { onTimeSelected(time) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeChip(time: String, selected: Boolean, onClick: () -> Unit) {
    val colors = CycleTrackColors()
    Box(
        modifier = Modifier
            .background(
                if (selected) colors.primary else colors.surfaceVariant,
                RoundedCornerShape(CycleTrackDimens.radiusSm),
            )
            .clickable { onClick() }
            .padding(horizontal = CycleTrackDimens.spacingSm, vertical = 6.dp),
    ) {
        Text(
            text = time,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
