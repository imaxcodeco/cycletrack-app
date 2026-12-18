package com.seuapp.cycletrack.domain.usecase.clinical

import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.domain.model.clinical.ClinicalCondition
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.model.clinical.Medication
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveComparison
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveEventType
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethod
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodStatus
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptiveMethodType
import com.seuapp.cycletrack.domain.model.contraceptive.ContraceptivePeriodStats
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
            append(if (locale == AppLocale.PT) ", desde ${LocalizedDates.formatShort(it, locale)}" else ", since ${LocalizedDates.formatShort(it, locale)}")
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
                "Média: ${s.averageCycleLength} dias | Mín: ${s.minCycleLength}d – Máx: ${s.maxCycleLength}d (${s.observedCycleIntervals} intervalos observados)"
            } else {
                "Average: ${s.averageCycleLength} days | Min: ${s.minCycleLength}d – Max: ${s.maxCycleLength}d (${s.observedCycleIntervals} observed intervals)"
            }
        } else {
            val insufficient = if (pt) "Dados insuficientes para estatística observada" else "Insufficient data for observed statistics"
            s.estimatedAverageCycleLength?.let {
                if (pt) "$insufficient | Estimativa média: $it dias" else "$insufficient | Average estimate: $it days"
            } ?: insufficient
        }
        val flowLine = s.averageFlowDurationDays?.let {
            val javaLocale = LocalizedDates.javaLocale(locale)
            if (pt) {
                "%.1f dias".format(javaLocale, it) +
                    " (${s.flowCyclesObserved} ciclos observados por sintomas, ${s.flowCyclesRegistered} com duração registrada)"
            } else {
                "%.1f days".format(javaLocale, it) +
                    " (${s.flowCyclesObserved} cycles observed from symptoms, ${s.flowCyclesRegistered} with recorded duration)"
            }
        } ?: if (pt) "Sem dados de duração completa" else "No complete duration data"
        val loggedFlowLine = if (pt) {
            "${s.menstrualFlowLoggedDays} (${s.unassignedMenstrualFlowDays} sem ciclo identificado)"
        } else {
            "${s.menstrualFlowLoggedDays} (${s.unassignedMenstrualFlowDays} without an identified cycle)"
        }

        return if (pt) {
            listOf(
                "Ciclos analisados" to s.cyclesAnalyzed.toString(),
                "Duração do ciclo" to cycleLine,
                "Duração média do fluxo" to flowLine,
                "Dias com fluxo menstrual anotado" to loggedFlowLine,
                "Dias com dor moderada/intensa (≥5)" to s.daysWithModerateSeverePain.toString(),
                "Dias com uso de analgésico" to s.daysWithAnalgesic.toString(),
            )
        } else {
            listOf(
                "Cycles analyzed" to s.cyclesAnalyzed.toString(),
                "Cycle length" to cycleLine,
                "Average flow duration" to flowLine,
                "Days with logged menstrual flow" to loggedFlowLine,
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

    // ---- Seção 9: Métodos Contraceptivos ----

    fun contraceptiveMethodTypeLabel(type: ContraceptiveMethodType, locale: AppLocale): String {
        val pt = locale == AppLocale.PT
        return when (type) {
            ContraceptiveMethodType.IMPLANT -> if (pt) "Implante" else "Implant"
            ContraceptiveMethodType.IUD_COPPER -> if (pt) "DIU de cobre" else "Copper IUD"
            ContraceptiveMethodType.IUD_HORMONAL -> if (pt) "DIU hormonal" else "Hormonal IUD"
            ContraceptiveMethodType.PILL_COMBINED -> if (pt) "Pílula combinada" else "Combined pill"
            ContraceptiveMethodType.PILL_PROGESTIN_ONLY -> if (pt) "Pílula só de progestagênio" else "Progestin-only pill"
            ContraceptiveMethodType.INJECTABLE_MONTHLY -> if (pt) "Injetável mensal" else "Monthly injectable"
            ContraceptiveMethodType.INJECTABLE_QUARTERLY -> if (pt) "Injetável trimestral" else "Quarterly injectable"
            ContraceptiveMethodType.PATCH -> if (pt) "Adesivo" else "Patch"
            ContraceptiveMethodType.RING -> if (pt) "Anel vaginal" else "Vaginal ring"
            ContraceptiveMethodType.CONDOM -> if (pt) "Preservativo" else "Condom"
            ContraceptiveMethodType.DIAPHRAGM -> if (pt) "Diafragma" else "Diaphragm"
            ContraceptiveMethodType.NON_HORMONAL_OTHER -> if (pt) "Outro método não hormonal" else "Other non-hormonal method"
            ContraceptiveMethodType.TUBAL_LIGATION -> if (pt) "Laqueadura" else "Tubal ligation"
            ContraceptiveMethodType.PARTNER_VASECTOMY -> if (pt) "Vasectomia do parceiro" else "Partner's vasectomy"
            ContraceptiveMethodType.OTHER -> if (pt) "Outro" else "Other"
        }
    }

    fun contraceptiveStatusLabel(status: ContraceptiveMethodStatus, locale: AppLocale): String {
        val pt = locale == AppLocale.PT
        return when (status) {
            ContraceptiveMethodStatus.ACTIVE -> if (pt) "Ativo" else "Active"
            ContraceptiveMethodStatus.SUSPENDED -> if (pt) "Suspenso" else "Suspended"
            ContraceptiveMethodStatus.ENDED -> if (pt) "Encerrado" else "Ended"
        }
    }

    fun contraceptiveEventTypeLabel(type: ContraceptiveEventType, locale: AppLocale): String {
        val pt = locale == AppLocale.PT
        return when (type) {
            ContraceptiveEventType.START -> if (pt) "Início do método" else "Method start"
            ContraceptiveEventType.SWITCH -> if (pt) "Troca de método" else "Method switch"
            ContraceptiveEventType.INJECTION -> if (pt) "Aplicação de injetável" else "Injection"
            ContraceptiveEventType.IUD_INSERTION -> if (pt) "Inserção de DIU" else "IUD insertion"
            ContraceptiveEventType.IMPLANT_INSERTION -> if (pt) "Inserção de implante" else "Implant insertion"
            ContraceptiveEventType.IUD_REMOVAL -> if (pt) "Retirada de DIU" else "IUD removal"
            ContraceptiveEventType.IMPLANT_REMOVAL -> if (pt) "Retirada de implante" else "Implant removal"
            ContraceptiveEventType.PILL_TAKEN -> if (pt) "Pílula tomada" else "Pill taken"
            ContraceptiveEventType.PILL_MISSED -> if (pt) "Pílula esquecida" else "Pill missed"
            ContraceptiveEventType.PILL_INTERRUPTION -> if (pt) "Interrupção da pílula" else "Pill interruption"
            ContraceptiveEventType.CONSULTATION -> if (pt) "Consulta" else "Consultation"
            ContraceptiveEventType.OTHER -> if (pt) "Outro" else "Other"
        }
    }

    /** Linha-resumo de um método (tipo, nome comercial, período, status) para o PDF. */
    fun contraceptiveMethodLine(method: ContraceptiveMethod, locale: AppLocale): String {
        val pt = locale == AppLocale.PT
        val typeAndName = contraceptiveMethodTypeLabel(method.type, locale) +
            method.commercialName.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val start = LocalizedDates.formatShort(method.startDate, locale)
        val end = method.endDate?.let { LocalizedDates.formatShort(it, locale) }
            ?: if (pt) "atual" else "current"
        val period = if (pt) "$start até $end" else "$start to $end"
        return "$typeAndName | $period | ${contraceptiveStatusLabel(method.status, locale)}"
    }

    /** Linha de um evento (data + tipo + descrição) para o PDF. */
    fun contraceptiveEventLine(
        type: ContraceptiveEventType,
        date: LocalDate,
        description: String,
        locale: AppLocale,
    ): String {
        val head = "${formatDate(date, locale)} | ${contraceptiveEventTypeLabel(type, locale)}"
        return if (description.isNotBlank()) "$head: $description" else head
    }

    /**
     * Comparativo antes/durante como linhas (rótulo, antes, durante), com taxas por
     * dia observado calculadas por
     * [com.seuapp.cycletrack.domain.usecase.contraceptive.ContraceptiveComparisonCalculator].
     */
    fun contraceptiveComparisonLines(
        comparison: ContraceptiveComparison,
        locale: AppLocale,
    ): List<Triple<String, String, String>> {
        val pt = locale == AppLocale.PT
        val javaLocale = LocalizedDates.javaLocale(locale)
        val before = comparison.before
        val during = comparison.during
        val noData = if (pt) "Sem dados" else "No data"
        fun periodCell(stats: ContraceptivePeriodStats): String =
            if (stats.days == 0) noData
            else "${formatDate(stats.startDate, locale)} – ${formatDate(stats.endDate, locale)}"
        fun coverageCell(stats: ContraceptivePeriodStats): String =
            "${stats.observedDays}/${stats.days}"
        fun rateCell(value: Double?): String = value?.let { "%.1f%%".format(javaLocale, it * 100) } ?: noData
        fun painCell(value: Double?): String = value?.let { "%.1f".format(javaLocale, it) } ?: noData
        return listOf(
            Triple(if (pt) "Período" else "Period", periodCell(before), periodCell(during)),
            Triple(if (pt) "Dias com registros / total de dias" else "Days with records / total days", coverageCell(before), coverageCell(during)),
            Triple(if (pt) "Sangramento (% dos dias registrados)" else "Bleeding (% of recorded days)", rateCell(before.bleedingRate), rateCell(during.bleedingRate)),
            Triple(if (pt) "Escape (% dos dias registrados)" else "Spotting (% of recorded days)", rateCell(before.spottingRate), rateCell(during.spottingRate)),
            Triple(if (pt) "Cólica (% dos dias registrados)" else "Cramps (% of recorded days)", rateCell(before.crampRate), rateCell(during.crampRate)),
            Triple(
                if (pt) "Dor média (0-10)" else "Average pain (0-10)",
                painCell(before.averagePainScore),
                painCell(during.averagePainScore),
            ),
        )
    }

    fun contraceptiveComparisonDisclaimer(locale: AppLocale): String = if (locale == AppLocale.PT) {
        "As taxas indicam dias com o sintoma registrado entre os dias com algum registro. " +
            "Comparativo baseado apenas nos registros da própria paciente, sem atribuir causalidade " +
            "entre o método contraceptivo e os sintomas listados."
    } else {
        "Rates represent days with the symptom logged among days with any record. " +
            "Comparison based solely on the patient's own records, without attributing causality " +
            "between the contraceptive method and the symptoms listed."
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
