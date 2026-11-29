package com.seuapp.cycletrack.util

import com.seuapp.cycletrack.domain.model.AppLocale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Formatação de datas dependente do idioma ativo, pura (java.time + java.util.Locale, sem
 * Android Context) para poder ser usada tanto pela UI (Compose) quanto pelo relatório
 * clínico (PDF/CSV). Datas: `dd/MM/yyyy` em PT vs `MM/dd/yyyy` em EN, por pedido explícito
 * do produto (independente da formatação "genérica" que o [java.util.Locale] escolheria).
 */
object LocalizedDates {

    fun javaLocale(locale: AppLocale): Locale = when (locale) {
        AppLocale.PT -> Locale("pt", "BR")
        AppLocale.EN -> Locale.US
    }

    /** `dd/MM/yyyy` (PT) ou `MM/dd/yyyy` (EN). */
    fun shortFormatter(locale: AppLocale): DateTimeFormatter {
        val pattern = if (locale == AppLocale.PT) "dd/MM/yyyy" else "MM/dd/yyyy"
        return DateTimeFormatter.ofPattern(pattern, javaLocale(locale))
    }

    fun formatShort(date: LocalDate, locale: AppLocale): String = date.format(shortFormatter(locale))

    /** `dd/MM` (PT) ou `MM/dd` (EN) — rótulos compactos (chip de período personalizado). */
    fun formatCompact(date: LocalDate, locale: AppLocale): String {
        val pattern = if (locale == AppLocale.PT) "dd/MM" else "MM/dd"
        return date.format(DateTimeFormatter.ofPattern(pattern, javaLocale(locale)))
    }

    /** "29 nov" (PT) ou "Nov 29" (EN) — usado nos cartões compactos da Home. */
    fun formatMonthDay(date: LocalDate, locale: AppLocale): String {
        val month = date.month.getDisplayName(TextStyle.SHORT, javaLocale(locale))
        return if (locale == AppLocale.PT) "${date.dayOfMonth} $month" else "$month ${date.dayOfMonth}"
    }

    /** "29 de novembro" (PT) ou "November 29" (EN) — saudação da Home. */
    fun formatLong(date: LocalDate, locale: AppLocale): String {
        val pattern = if (locale == AppLocale.PT) "d 'de' MMMM" else "MMMM d"
        return date.format(DateTimeFormatter.ofPattern(pattern, javaLocale(locale)))
    }

    /** "29 de novembro de 2026" (PT) ou "November 29, 2026" (EN) — datas fora do ano atual. */
    fun formatLongWithYear(date: LocalDate, locale: AppLocale): String {
        val pattern = if (locale == AppLocale.PT) "d 'de' MMMM 'de' yyyy" else "MMMM d, yyyy"
        return date.format(DateTimeFormatter.ofPattern(pattern, javaLocale(locale)))
    }
}
