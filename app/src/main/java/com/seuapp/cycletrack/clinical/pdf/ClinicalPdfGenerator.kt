package com.seuapp.cycletrack.clinical.pdf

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
import com.seuapp.cycletrack.domain.model.clinical.ClinicalReport
import com.seuapp.cycletrack.domain.usecase.clinical.ClinicalReportFormatter
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gera o Relatório de Acompanhamento Ginecológico em PDF (design clínico minimalista,
 * fundo branco, alto contraste, otimizado para impressão P&B) usando iText.
 */
@Singleton
class ClinicalPdfGenerator @Inject constructor() {

    fun write(report: ClinicalReport, output: OutputStream) {
        val pdf = PdfDocument(PdfWriter(output))
        val doc = Document(pdf, PageSize.A4)
        doc.setMargins(MARGIN, MARGIN, MARGIN, MARGIN)

        addHeader(doc, report)
        addTimeline(doc, report)
        addTopSymptoms(doc, report)
        addCrisis(doc, report)
        addFooter(doc)

        doc.close()
    }

    private fun addHeader(doc: Document, report: ClinicalReport) {
        doc.add(
            Paragraph("Relatório de Acompanhamento Ginecológico")
                .setBold().setFontSize(16f),
        )
        doc.add(
            Paragraph("Período analisado: ${ClinicalReportFormatter.periodLabel(report)}")
                .setFontSize(10f).setFontColor(ColorConstants.DARK_GRAY),
        )
        doc.add(
            Paragraph("Condição(ões): ${ClinicalReportFormatter.conditionsLabel(report.conditions)}")
                .setFontSize(10f),
        )
        doc.add(
            Paragraph("Medicações de uso contínuo: ${ClinicalReportFormatter.medicationsLabel(report.medications)}")
                .setFontSize(10f),
        )

        sectionTitle(doc, "Resumo estatístico")
        val table = Table(UnitValue.createPercentArray(floatArrayOf(55f, 45f))).useAllAvailableWidth()
        ClinicalReportFormatter.summaryLines(report).forEach { (label, value) ->
            table.addCell(bodyCell(label, bold = false))
            table.addCell(bodyCell(value, bold = true))
        }
        doc.add(table)
    }

    private fun addTimeline(doc: Document, report: ClinicalReport) {
        sectionTitle(doc, "Linha do tempo de sangramento e dor")
        if (report.bleedingPainTimeline.isEmpty()) {
            doc.add(Paragraph("Nenhum dia com sangramento ou dor relevante no período.").setFontSize(10f))
            return
        }
        val table = Table(UnitValue.createPercentArray(floatArrayOf(22f, 18f, 24f, 18f, 18f)))
            .useAllAvailableWidth()
        listOf("Data", "Dia do ciclo", "Fluxo", "Dor (0-10)", "Medicação").forEach {
            table.addHeaderCell(headerCell(it))
        }
        report.bleedingPainTimeline.forEach { e ->
            table.addCell(bodyCell(ClinicalReportFormatter.formatDate(report, e.date)))
            table.addCell(bodyCell(e.cycleDay?.toString() ?: "—"))
            table.addCell(bodyCell(e.flow ?: "—"))
            table.addCell(bodyCell(e.painScore?.toString() ?: "—"))
            table.addCell(bodyCell(if (e.usedMedication) "Sim" else "—"))
        }
        doc.add(table)
    }

    private fun addTopSymptoms(doc: Document, report: ClinicalReport) {
        sectionTitle(doc, "Sintomas mais frequentes")
        if (report.topSymptoms.isEmpty()) {
            doc.add(Paragraph("Nenhum sintoma condicional registrado no período.").setFontSize(10f))
            return
        }
        report.topSymptoms.forEachIndexed { index, s ->
            doc.add(
                Paragraph("${index + 1}. ${s.name}: ${s.days} ${if (s.days == 1) "dia" else "dias"}")
                    .setFontSize(10f),
            )
        }
    }

    private fun addCrisis(doc: Document, report: ClinicalReport) {
        sectionTitle(doc, "Histórico de crises graves e notas da paciente")
        if (report.crisisEvents.isEmpty()) {
            doc.add(Paragraph("Nenhuma crise grave ou nota registrada no período.").setFontSize(10f))
            return
        }
        report.crisisEvents.forEach { c ->
            val reasons = c.reasons.joinToString(", ")
            val head = buildString {
                append(ClinicalReportFormatter.formatDate(report, c.date))
                if (reasons.isNotBlank()) append(" — $reasons")
            }
            doc.add(Paragraph(head).setFontSize(10f).setBold())
            c.note?.let { doc.add(Paragraph("“$it”").setFontSize(10f).setItalic()) }
        }
    }

    private fun addFooter(doc: Document) {
        doc.add(
            Paragraph(ClinicalReportFormatter.DISCLAIMER)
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
