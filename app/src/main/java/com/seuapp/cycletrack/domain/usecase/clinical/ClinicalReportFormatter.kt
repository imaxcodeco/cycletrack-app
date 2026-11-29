package com.seuapp.cycletrack.domain.usecase.clinical

import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.model.clinical.Medication
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Converte um [ClinicalReport] em textos e CSV. Pure logic (sem Android/iText), para que
 * o gerador de PDF e a UI compartilhem a mesma formatação e ela seja testável.
 */
object ClinicalReportFormatter {

    private val ptBr = Locale("pt", "BR")
    private val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy", ptBr)
    private val shortFmt = DateTimeFormatter.ofPattern("dd/MM", ptBr)

    /** Data curta (dd/MM) para rótulos compactos, ex.: chip de período personalizado. */
    fun shortDate(date: java.time.LocalDate): String = date.format(shortFmt)

    const val DISCLAIMER =
        "Relatório gerado localmente pelo aplicativo CycleTrack a partir de registros " +
            "pessoais da paciente. Não constitui diagnóstico médico."

    fun conditionLabel(condition: ClinicalCondition): String = when (condition) {
        ClinicalCondition.REGULAR_GENERAL -> "Ciclo regular / Geral"
        ClinicalCondition.ENDOMETRIOSIS_ADENOMYOSIS -> "Endometriose / Adenomiose"
        ClinicalCondition.PCOS -> "SOP (Ovários Policísticos)"
        ClinicalCondition.PMDD_SEVERE_PMS -> "TDPM / TPM severa"
        ClinicalCondition.PERIMENOPAUSE_MENOPAUSE -> "Perimenopausa / Menopausa"
    }

    fun conditionsLabel(conditions: List<ClinicalCondition>): String =
        if (conditions.isEmpty()) "Não informado" else conditions.joinToString(", ") { conditionLabel(it) }

    fun medicationLabel(medication: Medication): String = buildString {
        append(medication.name)
        if (medication.dosage.isNotBlank()) append(" (${medication.dosage})")
        medication.startDate?.let { append(" — desde ${it.format(dateFmt)}") }
    }

    fun medicationsLabel(medications: List<Medication>): String =
        if (medications.isEmpty()) "Nenhuma" else medications.joinToString("; ") { medicationLabel(it) }

    fun periodLabel(report: ClinicalReport): String =
        "${report.periodStart.format(dateFmt)} a ${report.periodEnd.format(dateFmt)}"

    /** KPIs como pares (rótulo, valor) para o cabeçalho do relatório. */
    fun summaryLines(report: ClinicalReport): List<Pair<String, String>> {
        val s = report.summary
        val cycleLine = if (s.averageCycleLength != null && s.minCycleLength != null && s.maxCycleLength != null) {
            "Média: ${s.averageCycleLength} dias | Mín: ${s.minCycleLength}d – Máx: ${s.maxCycleLength}d"
        } else {
            "Dados insuficientes"
        }
        val flowLine = s.averageFlowDurationDays?.let { "%.1f dias".format(ptBr, it) } ?: "Sem dados"
        return listOf(
            "Ciclos analisados" to s.cyclesAnalyzed.toString(),
            "Duração do ciclo" to cycleLine,
            "Duração média do fluxo" to flowLine,
            "Dias com dor moderada/intensa (≥5)" to s.daysWithModerateSeverePain.toString(),
            "Dias com uso de analgésico" to s.daysWithAnalgesic.toString(),
        )
    }

    fun formatDate(report: ClinicalReport, date: java.time.LocalDate): String = date.format(dateFmt)

    /** CSV com a matriz de sangramento e dor (uma linha por dia relevante). */
    fun toCsv(report: ClinicalReport): String {
        val sb = StringBuilder()
        sb.append("Data,Dia do ciclo,Fluxo,Dor (0-10),Medicação\n")
        report.bleedingPainTimeline.forEach { e ->
            sb.append(
                listOf(
                    e.date.format(dateFmt),
                    e.cycleDay?.toString() ?: "",
                    e.flow ?: "",
                    e.painScore?.toString() ?: "",
                    if (e.usedMedication) "Sim" else "",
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
