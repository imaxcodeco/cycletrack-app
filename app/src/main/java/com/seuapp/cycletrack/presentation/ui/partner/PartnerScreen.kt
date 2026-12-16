package com.seuapp.cycletrack.presentation.ui.partner

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.domain.model.PartnerConnection
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.HomeViewModel
import com.seuapp.cycletrack.presentation.viewmodel.PartnerViewModel
import com.seuapp.cycletrack.util.AppLanguage
import com.seuapp.cycletrack.util.LocalizedDates

private val partnerTeal = Color(0xFF1EC4BC)

/**
 * Tela do modo parceiro "Flo a Dois" (Fase 7). Vinculacao e sincronizacao
 * sao simuladas localmente via Realm, sem backend real (Firestore nao foi
 * conectado por decisao explicita nesta sessao).
 */
@Composable
fun PartnerScreen(
    onBack: () -> Unit = {},
    partnerViewModel: PartnerViewModel = hiltViewModel(),
    homeViewModel: HomeViewModel = hiltViewModel()
) {
    val partner by partnerViewModel.partner.collectAsStateWithLifecycle()

    when (partner?.status) {
        PartnerConnection.STATUS_CONNECTED -> PartnerConnectedContent(
            partner = partner!!,
            homeViewModel = homeViewModel,
            onBack = onBack,
            onDisconnect = { partnerViewModel.disconnect() }
        )
        PartnerConnection.STATUS_PENDING -> PartnerInviteContent(
            partner = partner!!,
            onBack = onBack,
            onSimulateAccept = { name -> partnerViewModel.simulatePartnerAccepted(name) },
            onCancelInvite = { partnerViewModel.disconnect() }
        )
        else -> PartnerLandingContent(
            onBack = onBack,
            onGenerateInvite = { partnerViewModel.generateInvite() }
        )
    }
}

@Composable
private fun PartnerLandingContent(onBack: () -> Unit, onGenerateInvite: () -> Unit) {
    val colors = CycleTrackColors()
    LazyColumn(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(partnerTeal)
                    .padding(CycleTrackDimens.spacingMd)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = colors.onBrandTealContainer)
                }
                Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                Text(
                    text = stringResource(R.string.partner_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBrandTealContainer
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.partner_landing_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onBrandTealContainer
                )
                Spacer(Modifier.height(CycleTrackDimens.spacingMd))
                listOf(
                    stringResource(R.string.partner_landing_bullet_1),
                    stringResource(R.string.partner_landing_bullet_2),
                    stringResource(R.string.partner_landing_bullet_3),
                ).forEach { line ->
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 3.dp)) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = colors.onBrandTealContainer, modifier = Modifier.padding(top = 2.dp))
                        Spacer(Modifier.width(CycleTrackDimens.spacingXs))
                        Text(text = line, color = colors.onBrandTealContainer, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(CycleTrackDimens.spacingMd)) {
                Text(
                    text = stringResource(R.string.partner_what_they_see_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                Card(
                    shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
                        PreviewLine(stringResource(R.string.partner_preview_cycle_day), "10")
                        PreviewLine(
                            stringResource(R.string.partner_preview_possible_symptoms),
                            stringResource(R.string.partner_preview_possible_symptoms_example),
                        )
                        PreviewLine(
                            stringResource(R.string.partner_preview_pregnancy_chance),
                            stringResource(R.string.partner_preview_pregnancy_chance_high),
                        )
                    }
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(CycleTrackDimens.spacingMd)
                    .background(partnerTeal, RoundedCornerShape(CycleTrackDimens.radiusLg))
                    .clickable(onClick = onGenerateInvite)
                    .padding(vertical = CycleTrackDimens.spacingMd),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.partner_link_account), color = colors.onBrandTealContainer, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PartnerInviteContent(
    partner: PartnerConnection,
    onBack: () -> Unit,
    onSimulateAccept: (String) -> Unit,
    onCancelInvite: () -> Unit
) {
    val colors = CycleTrackColors()
    var partnerName by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(CycleTrackDimens.spacingMd),
        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingMd)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(stringResource(R.string.partner_invite_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
                colors = CardDefaults.cardColors(containerColor = partnerTeal.copy(alpha = 0.12f))
            ) {
                Column(Modifier.padding(CycleTrackDimens.spacingMd), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.partner_invite_share_code), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                    Text(
                        text = partner.inviteCode,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = partnerTeal
                    )
                    Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                    Text(
                        text = stringResource(R.string.partner_invite_waiting),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.partner_invite_simulation_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            OutlinedTextField(
                value = partnerName,
                onValueChange = { partnerName = it },
                label = { Text(stringResource(R.string.partner_invite_name_label)) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(partnerTeal, RoundedCornerShape(CycleTrackDimens.radiusLg))
                    .clickable { onSimulateAccept(partnerName) }
                    .padding(vertical = CycleTrackDimens.spacingMd),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.partner_invite_simulate_accept), color = colors.onBrandTealContainer, fontWeight = FontWeight.SemiBold)
            }
        }

        item {
            TextButton(onClick = onCancelInvite) {
                Text(
                    text = stringResource(R.string.partner_invite_cancel),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun PartnerConnectedContent(
    partner: PartnerConnection,
    homeViewModel: HomeViewModel,
    onBack: () -> Unit,
    onDisconnect: () -> Unit
) {
    val colors = CycleTrackColors()
    val locale = AppLanguage.current(LocalContext.current)
    val dayOfCycle by homeViewModel.dayOfCycle.collectAsStateWithLifecycle()
    val nextPeriod by homeViewModel.nextPeriod.collectAsStateWithLifecycle()
    val fertileWindow by homeViewModel.fertileWindow.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(CycleTrackDimens.spacingMd),
        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingMd)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(stringResource(R.string.partner_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
        }

        item {
            Text(
                text = stringResource(R.string.partner_connected_with, partner.partnerName),
                style = MaterialTheme.typography.bodyLarge,
                color = partnerTeal,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusLg),
                colors = CardDefaults.cardColors(containerColor = partnerTeal)
            ) {
                Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
                    Text(stringResource(R.string.partner_connected_sees_now), color = colors.onBrandTealContainer, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                    PreviewLine(stringResource(R.string.partner_preview_cycle_day), "$dayOfCycle", color = colors.onBrandTealContainer)
                    PreviewLine(
                        stringResource(R.string.cycle_settings_next_period),
                        nextPeriod?.let { LocalizedDates.formatLong(it, locale) } ?: "-",
                        color = colors.onBrandTealContainer,
                    )
                    PreviewLine(
                        stringResource(R.string.cycle_settings_fertile_window),
                        if (fertileWindow != null) {
                            "${LocalizedDates.formatLong(fertileWindow!!.start, locale)} - " +
                                LocalizedDates.formatLong(fertileWindow!!.end, locale)
                        } else {
                            "-"
                        },
                        color = colors.onBrandTealContainer
                    )
                }
            }
        }

        item {
            TextButton(onClick = onDisconnect) {
                Text(
                    text = stringResource(R.string.partner_disconnect),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun PreviewLine(label: String, value: String, color: Color = CycleTrackColors().onSurfaceVariant) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(CycleTrackDimens.spacingSm))
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = color)
    }
}
