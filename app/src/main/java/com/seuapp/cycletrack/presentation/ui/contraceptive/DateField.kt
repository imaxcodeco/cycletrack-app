@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.seuapp.cycletrack.presentation.ui.contraceptive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.util.LocalizedDates
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Campo de data clicável que abre um [DatePickerDialog]. Usado em todo o módulo de método
 * contraceptivo — nenhuma data aqui é sugerida automaticamente, só o que a usuária escolhe.
 */
@Composable
fun DateField(
    label: String,
    date: LocalDate?,
    locale: AppLocale,
    onDateSelected: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    allowFutureDates: Boolean = true,
    allowClear: Boolean = false,
) {
    var showPicker by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = date?.let { LocalizedDates.formatShort(it, locale) } ?: "",
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
        modifier = modifier.fillMaxWidth().clickable { showPicker = true },
        enabled = false,
    )

    if (showPicker) {
        val todayMillis = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val initialMillis = (date ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = if (allowFutureDates) {
                object : androidx.compose.material3.SelectableDates {}
            } else {
                object : androidx.compose.material3.SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayMillis
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        state.selectedDateMillis?.let { onDateSelected(millisToLocalDate(it)) }
                        showPicker = false
                    },
                ) { Text(stringResource(R.string.reports_date_picker_apply)) }
            },
            dismissButton = {
                if (allowClear && date != null) {
                    TextButton(onClick = { onDateSelected(null); showPicker = false }) {
                        Text(stringResource(R.string.contraceptive_clear_date))
                    }
                } else {
                    TextButton(onClick = { showPicker = false }) {
                        Text(stringResource(R.string.reports_date_picker_cancel))
                    }
                }
            },
        ) {
            DatePicker(state = state, showModeToggle = false)
        }
    }
}

private fun millisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
