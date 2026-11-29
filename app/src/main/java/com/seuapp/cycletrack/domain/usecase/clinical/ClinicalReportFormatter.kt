package com.seuapp.cycletrack.domain.usecase.clinical

import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.model.clinical.Medication
import com.seuapp.cycletrack.util.LocalizedDates
import java.time.LocalDate

/**
 * Converte um [ClinicalReport] em textos e CSV, no idioma ativo ([AppLocale]). Pure logic
 * (sem Android/iText) para que o gerador de PDF e a UI compartilhem a mesma formatação e
 * ela seja testável. Os valores armazenados (condições, sintomas, fluxo) são chaves
 * estáveis em português — [ClinicalOptionLabels]/[conditionLabel] traduzem só a exibição.
 */
object ClinicalReportFormatter {

    fun disclaimer(locale: AppLocale): String = if (locale == AppLocale.PT) {
        "Relatório gerado localmente pelo aplicativo CycleTrack a partir de registros " +
            "pessoais da paciente. Não constitui diagnóstico médico."
    } else {
        "Report generated locally by the CycleTrack app from the patient's own records. " +
            "It does not constitute a medical diagnosis."
    }

    fun conditionLabel(condition: ClinicalCondition, locale: AppLocale): String = when (condition) {
        ClinicalCondition.REGULAR_GENERAL ->
            if (locale == AppLocale.PT) "Ciclo regular / Geral" else "Regular cycle / General"
        ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS ->
            if (locale == AppLocale.PT) "Endometriose / Adenomiose" else "Endometriosis / Adenomyosis"
        ClinicalCondition.PCOS ->
            if (locale == AppLocale.PT) "SOP (Ovários Policísticos)" else "PCOS (Polycystic Ovary Syndrome)"
        ClinicalCondition.PMDD_SEVERE_PMS ->
            if (locale == AppLocale.PT) "TDPM / TPM severa" else "PMDD / Severe PMS"
        ClinicalCondition.PERIMENOPAUSE_MENOPAUSE ->
            if (locale == AppLocale.PT) "Perimenopausa / Menopausa" else "Perimenopause / Menopause"
    }

    fun conditionsLabel(conditions: List<ClinicalCondition>, locale: AppLocale): String = when {
        conditions.isNotEmpty() -> conditions.joinToString(", ") { conditionLabel(it, locale) }
        locale == AppLocale.PT -> "Não informado"
        else -> "Not specified"
    }

    fun medicationLabel(medication: Medication, locale: AppLocale): String = buildString {
        append(medication.name)
        if (medication.dosage.isNotBlank()) append(" (${medication.dosage})")
        medication.startDate?.let {
            append(if (locale == AppLocale.PT) " — desde ${LocalizedDates.formatShort(it, locale)}" else " — since ${LocalizedDates.formatShort(it, locale)}")
        }
    }

    fun medicationsLabel(medications: List<Medication>, locale: AppLocale): String = when {
        medications.isNotEmpty() -> medications.joinToString("; ") { medicationLabel(it, locale) }
        locale == AppLocale.PT -> "Nenhuma"
        else -> "None"
    }

    fun periodLabel(report: ClinicalReport, locale: AppLocale): String {
        val start = LocalizedDates.formatShort(report.periodStart, locale)
        val end = LocalizedDates.formatShort(report.periodEnd, locale)
        return if (locale == AppLocale.PT) "$start a $end" else "$start to $end"
    }

    /** KPIs como pares (rótulo, valor) para o cabeçalho do relatório. */
    fun summaryLines(report: ClinicalReport, locale: AppLocale): List<Pair<String, String>> {
        val s = report.summary
        val pt = locale == AppLocale.PT
        val cycleLine = if (s.averageCycleLength != null && s.minCycleLength != null && s.maxCycleLength != null) {
            if (pt) {
                "Média: ${s.averageCycleLength} dias | Mín: ${s.minCycleLength}d – Máx: ${s.maxCycleLength}d"
            } else {
                "Average: ${s.averageCycleLength} days | Min: ${s.minCycleLength}d – Max: ${s.maxCycleLength}d"
            }
        } else {
            if (pt) "Dados insuficientes" else "Insufficient data"
        }
        val flowLine = s.averageFlowDurationDays?.let {
            val javaLocale = LocalizedDates.javaLocale(locale)
            if (pt) "%.1f dias".format(javaLocale, it) else "%.1f days".format(javaLocale, it)
        } ?: if (pt) "Sem dados" else "No data"

        return if (pt) {
            listOf(
                "Ciclos analisados" to s.cyclesAnalyzed.toString(),
                "Duração do ciclo" to cycleLine,
                "Duração média do fluxo" to flowLine,
                "Dias com dor moderada/intensa (≥5)" to s.daysWithModerateSeverePain.toString(),
                "Dias com uso de analgésico" to s.daysWithAnalgesic.toString(),
            )
        } else {
            listOf(
                "Cycles analyzed" to s.cyclesAnalyzed.toString(),
                "Cycle length" to cycleLine,
                "Average flow duration" to flowLine,
                "Days with moderate/severe pain (≥5)" to s.daysWithModerateSeverePain.toString(),
                "Days using pain medication" to s.daysWithAnalgesic.toString(),
            )
        }
    }

    fun formatDate(date: LocalDate, locale: AppLocale): String = LocalizedDates.formatShort(date, locale)

    /** Fluxo traduzido para exibição (PDF/UI), ou "—" quando nulo. */
    fun flowLabel(flow: String?, locale: AppLocale): String =
        flow?.let { ClinicalOptionLabels.label(it, locale) } ?: "—"

    /** Motivo de crise traduzido para exibição (PDF/UI). */
    fun reasonLabel(reason: String, locale: AppLocale): String = ClinicalOptionLabels.label(reason, locale)

    /** "Dor 9/10" (PT) / "Pain 9/10" (EN) — formatação de exibição da dor registrada na crise. */
    fun painLabel(painScore: Int, locale: AppLocale): String =
        if (locale == AppLocale.PT) "Dor $painScore/10" else "Pain $painScore/10"

    /** CSV com a matriz de sangramento e dor (uma linha por dia relevante). */
    fun toCsv(report: ClinicalReport, locale: AppLocale): String {
        val pt = locale == AppLocale.PT
        val sb = StringBuilder()
        sb.append(
            if (pt) "Data,Dia do ciclo,Fluxo,Dor (0-10),Medicação\n" else "Date,Cycle day,Flow,Pain (0-10),Medication\n",
        )
        report.bleedingPainTimeline.forEach { e ->
            sb.append(
                listOf(
                    formatDate(e.date, locale),
                    e.cycleDay?.toString() ?: "",
                    e.flow?.let { ClinicalOptionLabels.label(it, locale) } ?: "",
                    e.painScore?.toString() ?: "",
                    if (e.usedMedication) (if (pt) "Sim" else "Yes") else "",
                ).joinToString(",") { csvCell(it) },
            )
            sb.append("\n")
        }
        return sb.toString()
    }

    /** Caracteres que, no início de uma célula, o Excel/Sheets interpretam como fórmula. */
    private val formulaTriggers = charArrayOf('=', '+', '-', '@', '\t', '\r')

    private fun csvCell(value: String): String {
        // Anti-injeção de fórmula (CSV injection): prefixa com aspa simples quando a célula
        // começa com um gatilho de fórmula, para que planilhas tratem como texto.
        val safe = if (value.isNotEmpty() && value[0] in formulaTriggers) "'$value" else value
        return if (safe.contains(",") || safe.contains("\"") || safe.contains("\n")) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else {
            safe
        }
    }
}
