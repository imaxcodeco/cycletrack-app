package com.seuapp.cycletrack.presentation.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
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
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.util.AppLanguage
import com.seuapp.cycletrack.util.LanguagePreference
import com.seuapp.cycletrack.util.TemperaturePreference
import com.seuapp.cycletrack.util.TemperatureUnit

/**
 * Preferência manual de idioma (pt/en/sistema) e unidade de temperatura (°C/°F/automático).
 * Trocar o idioma reinicia o app (ver [AppLanguage.restart]); a unidade de temperatura
 * aplica-se imediatamente, sem reiniciar.
 */
@Composable
fun LanguageSettingsScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    var languagePref by remember { mutableStateOf(AppLanguage.preference(context)) }
    var temperaturePref by remember { mutableStateOf(TemperatureUnit.preference(context)) }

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
                    text = stringResource(R.string.settings_language_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.settings_language_section_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column {
                    val languageOptions = listOf(
                        LanguagePreference.SYSTEM to stringResource(R.string.settings_language_system),
                        LanguagePreference.PORTUGUESE to stringResource(R.string.settings_language_pt),
                        LanguagePreference.ENGLISH to stringResource(R.string.settings_language_en),
                    )
                    languageOptions.forEach { (pref, label) ->
                        SelectableRow(
                            label = label,
                            selected = languagePref == pref,
                            onClick = {
                                if (pref != languagePref) {
                                    languagePref = pref
                                    AppLanguage.setPreference(context, pref)
                                    (context as? android.app.Activity)?.let { AppLanguage.restart(it) }
                                }
                            },
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.settings_restart_notice),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            Text(
                text = stringResource(R.string.settings_temperature_section_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column {
                    val temperatureOptions = listOf(
                        TemperaturePreference.AUTO to stringResource(R.string.settings_temperature_auto),
                        TemperaturePreference.CELSIUS to stringResource(R.string.settings_temperature_celsius),
                        TemperaturePreference.FAHRENHEIT to stringResource(R.string.settings_temperature_fahrenheit),
                    )
                    temperatureOptions.forEach { (pref, label) ->
                        SelectableRow(
                            label = label,
                            selected = temperaturePref == pref,
                            onClick = {
                                temperaturePref = pref
                                TemperatureUnit.setPreference(context, pref)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CycleTrackDimens.spacingMd, vertical = CycleTrackDimens.spacingXs),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
