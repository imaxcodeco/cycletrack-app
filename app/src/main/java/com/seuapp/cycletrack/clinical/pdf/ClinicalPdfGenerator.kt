package com.seuapp.cycletrack.clinical.pdf

import android.content.Context
import com.itextpdf.kernel.colors.ColorConstants
import com.itextpdf.kernel.geom.PageSize
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfWriter
import com.itextpdf.layout.Document
import com.itextpdf.layout.borders.SolidBorder
import com.itextpdf.layout.element.Cell
import com.itextpdf.layout.element.Paragraph
import com.itextpdf.layout.element.Table
import com.itextpdf.layout.properties.TextAlignment
import com.itextpdf.layout.properties.UnitValue
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.AppLocale
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalReportFormatter
import com.seuapp.cycletrack.util.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gera o Relatório de Acompanhamento Ginecológico em PDF (design clínico minimalista,
 * fundo branco, alto contraste, otimizado para impressão P&B) usando iText, no idioma
 * ativo do app ([AppLanguage.current]).
 */
@Singleton
class ClinicalPdfGenerator @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * Achado E03 [CRÍTICO] da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): antes,
     * uma exceção em qualquer seção deixava o PDF sem fechar (arquivo incompleto/corrompido)
     * e propagava para o chamador sem tratamento. Agora o fechamento do documento sempre
     * roda (try/finally) e qualquer falha é relançada para o chamador decidir como sinalizar
     * (ver ReportsViewModel.writePdf).
     */
    fun write(report: ClinicalReport, output: OutputStream) {
        val locale = AppLanguage.current(context)
        val pdf = PdfDocument(PdfWriter(output))
        val doc = Document(pdf, PageSize.A4)
        doc.setMargins(MARGIN, MARGIN, MARGIN, MARGIN)

        try {
            addHeader(doc, report, locale)
            addTimeline(doc, report, locale)
            addTopSymptoms(doc, report, locale)
            addCrisis(doc, report, locale)
            addNotes(doc, report, locale)
            addContraceptiveSection(doc, report, locale)
            addFooter(doc, locale)
            doc.close()
        } catch (e: Exception) {
            // Fechar aqui é best-effort: se o documento já está em estado inconsistente por
            // causa da exceção original, uma falha ao fechar não pode mascarar essa exceção.
            runCatching { doc.close() }
            throw e
        }
    }

    private fun addHeader(doc: Document, report: ClinicalReport, locale: AppLocale) {
        val pt = locale == AppLocale.PT
        doc.add(
            Paragraph(if (pt) "Relatório de Acompanhamento Ginecológico" else "Gynecological Follow-up Report")
                .setBold().setFontSize(16f),
        )
        doc.add(
            Paragraph(
                (if (pt) "Período analisado: " else "Period analyzed: ") +
                    ClinicalReportFormatter.periodLabel(report, locale),
            ).setFontSize(10f).setFontColor(ColorConstants.DARK_GRAY),
        )
        doc.add(
            Paragraph(
                (if (pt) "Condição(ões): " else "Condition(s): ") +
                    ClinicalReportFormatter.conditionsLabel(report.conditions, locale),
            ).setFontSize(10f),
        )
        doc.add(
            Paragraph(
                (if (pt) "Medicações de uso contínuo: " else "Continuous medications: ") +
                    ClinicalReportFormatter.medicationsLabel(report.medications, locale),
            ).setFontSize(10f),
        )

        sectionTitle(doc, if (pt) "Resumo estatístico" else "Statistical summary")
        val table = Table(UnitValue.createPercentArray(floatArrayOf(55f, 45f))).useAllAvailableWidth()
        ClinicalReportFormatter.summaryLines(report, locale).forEach { (label, value) ->
            table.addCell(bodyCell(label, bold = false))
            table.addCell(bodyCell(value, bold = true))
        }
        doc.add(table)
    }

    private fun addTimeline(doc: Document, report: ClinicalReport, locale: AppLocale) {
        val pt = locale == AppLocale.PT
        sectionTitle(doc, if (pt) "Linha do tempo de sangramento e dor" else "Bleeding and pain timeline")
        if (report.bleedingPainTimeline.isEmpty()) {
            doc.add(
                Paragraph(
                    if (pt) {
                        "Nenhum dia com sangramento ou dor relevante no período."
                    } else {
                        "No days with relevant bleeding or pain in this period."
                    },
                ).setFontSize(10f),
            )
            return
        }
        val table = Table(UnitValue.createPercentArray(floatArrayOf(22f, 18f, 24f, 18f, 18f)))
            .useAllAvailableWidth()
        val headers = if (pt) {
            listOf("Data", "Dia do ciclo", "Fluxo", "Dor (0-10)", "Medicação")
        } else {
            listOf("Date", "Cycle day", "Flow", "Pain (0-10)", "Medication")
        }
        headers.forEach { table.addHeaderCell(headerCell(it)) }
        report.bleedingPainTimeline.forEach { e ->
            table.addCell(bodyCell(ClinicalReportFormatter.formatDate(e.date, locale)))
            table.addCell(bodyCell(e.cycleDay?.toString() ?: "—"))
            table.addCell(bodyCell(ClinicalReportFormatter.flowLabel(e.flow, locale)))
            table.addCell(bodyCell(e.painScore?.toString() ?: "—"))
            table.addCell(bodyCell(if (e.usedMedication) (if (pt) "Sim" else "Yes") else "—"))
        }
        doc.add(table)
    }

    private fun addTopSymptoms(doc: Document, report: ClinicalReport, locale: AppLocale) {
        val pt = locale == AppLocale.PT
        sectionTitle(doc, if (pt) "Sintomas mais frequentes" else "Most frequent symptoms")
        if (report.topSymptoms.isEmpty()) {
            doc.add(
                Paragraph(
                    if (pt) {
                        "Nenhum sintoma condicional registrado no período."
                    } else {
                        "No conditional symptoms logged in this period."
                    },
                ).setFontSize(10f),
            )
            return
        }
        report.topSymptoms.forEachIndexed { index, s ->
            val label = ClinicalReportFormatter.reasonLabel(s.name, locale)
            val daysText = if (pt) {
                "${s.days} ${if (s.days == 1) "dia" else "dias"}"
            } else {
                "${s.days} ${if (s.days == 1) "day" else "days"}"
            }
            doc.add(Paragraph("${index + 1}. $label: $daysText").setFontSize(10f))
        }
    }

    private fun addCrisis(doc: Document, report: ClinicalReport, locale: AppLocale) {
        sectionTitle(doc, context.getString(R.string.reports_crisis_title))
        if (report.crisisEvents.isEmpty()) {
            doc.add(Paragraph(context.getString(R.string.reports_crisis_empty)).setFontSize(10f))
            return
        }
        report.crisisEvents.forEach { c ->
            val reasons = buildList {
                c.painScore?.let { add(ClinicalReportFormatter.painLabel(it, locale)) }
                addAll(c.reasons.map { ClinicalReportFormatter.reasonLabel(it, locale) })
            }.joinToString(", ")
            val head = buildString {
                append(ClinicalReportFormatter.formatDate(c.date, locale))
                if (reasons.isNotBlank()) append(" | $reasons")
            }
            doc.add(Paragraph(head).setFontSize(10f).setBold())
            c.note?.let { addNoteText(doc, it) }
        }
    }

    private fun addNotes(doc: Document, report: ClinicalReport, locale: AppLocale) {
        if (report.clinicalNotes.isEmpty()) return

        sectionTitle(doc, context.getString(R.string.reports_notes_title))
        report.clinicalNotes.forEach { entry ->
            doc.add(Paragraph(ClinicalReportFormatter.formatDate(entry.date, locale)).setFontSize(10f).setBold())
            addNoteText(doc, entry.note)
        }
    }

    private fun addNoteText(doc: Document, note: String) {
        doc.add(Paragraph("“$note”").setFontSize(10f).setItalic())
    }

    private fun addContraceptiveSection(doc: Document, report: ClinicalReport, locale: AppLocale) {
        val pt = locale == AppLocale.PT
        if (report.contraceptiveMethods.isEmpty() && report.contraceptiveEvents.isEmpty()) return

        sectionTitle(doc, if (pt) "Histórico de Acompanhamento Contraceptivo" else "Contraceptive Follow-up History")

        if (report.contraceptiveMethods.isNotEmpty()) {
            doc.add(
                Paragraph(if (pt) "Métodos registrados" else "Registered methods")
                    .setBold().setFontSize(10f).setMarginTop(4f),
            )
            report.contraceptiveMethods.forEach { method ->
                doc.add(Paragraph(ClinicalReportFormatter.contraceptiveMethodLine(method, locale)).setFontSize(9f))
            }
        }

        if (report.contraceptiveEvents.isNotEmpty()) {
            doc.add(
                Paragraph(if (pt) "Eventos registrados" else "Logged events")
                    .setBold().setFontSize(10f).setMarginTop(8f),
            )
            report.contraceptiveEvents.forEach { event ->
                doc.add(
                    Paragraph(
                        ClinicalReportFormatter.contraceptiveEventLine(event.type, event.date, event.description, locale),
                    ).setFontSize(9f),
                )
            }
        }

        report.contraceptiveComparison?.let { comparison ->
            doc.add(
                Paragraph(if (pt) "Comparativo antes x durante" else "Before vs. during comparison")
                    .setBold().setFontSize(10f).setMarginTop(8f),
            )
            val table = Table(UnitValue.createPercentArray(floatArrayOf(44f, 28f, 28f))).useAllAvailableWidth()
            table.addHeaderCell(headerCell(""))
            table.addHeaderCell(headerCell(if (pt) "Antes" else "Before"))
            table.addHeaderCell(headerCell(if (pt) "Durante" else "During"))
            ClinicalReportFormatter.contraceptiveComparisonLines(comparison, locale).forEach { (label, before, during) ->
                table.addCell(bodyCell(label))
                table.addCell(bodyCell(before))
                table.addCell(bodyCell(during))
            }
            doc.add(table)
            doc.add(
                Paragraph(ClinicalReportFormatter.contraceptiveComparisonDisclaimer(locale))
                    .setFontSize(8f).setFontColor(ColorConstants.GRAY).setItalic().setMarginTop(4f),
            )
        }
    }

    private fun addFooter(doc: Document, locale: AppLocale) {
        doc.add(
            Paragraph(ClinicalReportFormatter.disclaimer(locale))
                .setFontSize(8f)
                .setFontColor(ColorConstants.GRAY)
                .setMarginTop(16f),
        )
    }

    private fun sectionTitle(doc: Document, title: String) {
        doc.add(
            Paragraph(title)
                .setBold().setFontSize(12f).setMarginTop(14f).setMarginBottom(4f),
        )
    }

    private fun headerCell(text: String): Cell =
        Cell().add(Paragraph(text).setBold().setFontSize(9f))
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setBorder(SolidBorder(ColorConstants.GRAY, 0.5f))

    private fun bodyCell(text: String, bold: Boolean = false): Cell {
        val paragraph = Paragraph(text).setFontSize(9f)
        if (bold) paragraph.setBold()
        return Cell().add(paragraph)
            .setBorder(SolidBorder(ColorConstants.LIGHT_GRAY, 0.5f))
            .setTextAlignment(TextAlignment.LEFT)
    }

    companion object {
        private const val MARGIN = 36f
    }
}
