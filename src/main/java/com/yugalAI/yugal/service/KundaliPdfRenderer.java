package com.yugalAI.yugal.service;

import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.yugalAI.yugal.dto.Mahadasha;
import com.yugalAI.yugal.model.Chart;
import org.springframework.stereotype.Service;

import java.awt.*;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.List;

@Service
public class KundaliPdfRenderer {

    public byte[] renderKundali(
            String personName,
            String birthDate,
            String birthTime,
            String birthPlace,
            Chart chart,
            Map<String, String> divisionalCharts,
            List<String> yogas,
            Map<String, Object> dashaTimeline
    ) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 40, 40, 50, 50);

            PdfWriter.getInstance(doc, baos);
            doc.open();

            // ------------------------
            // Header / Title
            // ------------------------
            Font titleFont = new Font(Font.HELVETICA, 18, Font.BOLD, Color.BLUE);
            Paragraph title = new Paragraph("Kundali Report", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            doc.add(title);

            doc.add(Chunk.NEWLINE);

            // ------------------------
            // Birth Details
            // ------------------------
            Font sectionFont = new Font(Font.HELVETICA, 14, Font.BOLD, Color.BLACK);
            doc.add(new Paragraph("Birth Details", sectionFont));
            doc.add(new Paragraph("Name   : " + personName));
            doc.add(new Paragraph("Date   : " + birthDate));
            doc.add(new Paragraph("Time   : " + birthTime));
            doc.add(new Paragraph("Place  : " + birthPlace));

            doc.add(Chunk.NEWLINE);

            // ------------------------
            // Planetary Positions
            // ------------------------
            doc.add(new Paragraph("Planetary Positions", sectionFont));
            PdfPTable planetTable = new PdfPTable(2);
            planetTable.setWidthPercentage(100);
            addTableHeader(planetTable, "Planet", "Longitude (°)");
            for (Map.Entry<String, Double> e : chart.planetLongitudes.entrySet()) {
                planetTable.addCell(e.getKey());
                planetTable.addCell(String.format("%.2f", e.getValue()));
            }
            planetTable.addCell("Ascendant");
            planetTable.addCell(String.format("%.2f", chart.ascendant));
            doc.add(planetTable);

            doc.add(Chunk.NEWLINE);

            // ------------------------
            // Divisional Charts
            // ------------------------
            doc.add(new Paragraph("Divisional Charts", sectionFont));
            PdfPTable divTable = new PdfPTable(2);
            divTable.setWidthPercentage(100);
            addTableHeader(divTable, "Division", "Details");
            for (Map.Entry<String, String> e : divisionalCharts.entrySet()) {
                divTable.addCell(e.getKey());
                divTable.addCell(e.getValue());
            }
            doc.add(divTable);

            doc.add(Chunk.NEWLINE);

            // ------------------------
            // Yogas & Doshas
            // ------------------------
            doc.add(new Paragraph("Yogas & Doshas", sectionFont));
            if (yogas.isEmpty()) {
                doc.add(new Paragraph("None detected."));
            } else {
                com.lowagie.text.List yogaList = new com.lowagie.text.List(com.lowagie.text.List.UNORDERED);
                for (String y : yogas) {
                    yogaList.add(new ListItem(y));
                }
                doc.add(yogaList);
            }

            doc.add(Chunk.NEWLINE);

            // ------------------------
            // Vimshottari Dasha Timeline
            // ------------------------
            doc.add(new Paragraph("Vimshottari Dasha Timeline", sectionFont));
            PdfPTable dashaTable = new PdfPTable(3);
            dashaTable.setWidthPercentage(100);
            addTableHeader(dashaTable, "Dasha Lord", "Start Date", "End Date");

// Expect dashaTimeline like { "SUN" -> List<Mahadasha>, "MOON" -> List<Mahadasha>, ... }
            for (Map.Entry<String, Object> entry : dashaTimeline.entrySet()) {
                String lord = entry.getKey();

                @SuppressWarnings("unchecked")
                List<Mahadasha> periods = (List<Mahadasha>) entry.getValue();

                for (Mahadasha period : periods) {
                    dashaTable.addCell(lord);
                    dashaTable.addCell(period.getStart().toString());
                    dashaTable.addCell(period.getEnd().toString());
                }
            }
            doc.add(dashaTable);

            // ------------------------
            // Footer
            // ------------------------
            doc.add(Chunk.NEWLINE);
            Font footerFont = new Font(Font.HELVETICA, 10, Font.ITALIC, Color.GRAY);
            Paragraph footer = new Paragraph("Generated by YugalAI - Vedic Astrology Engine", footerFont);
            footer.setAlignment(Element.ALIGN_CENTER);
            doc.add(footer);

            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate Kundali PDF", e);
        }
    }

    // Utility: add header row to table
    private static void addTableHeader(PdfPTable table, String... headers) {
        Font headerFont = new Font(Font.HELVETICA, 12, Font.BOLD, Color.WHITE);
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
            cell.setBackgroundColor(Color.DARK_GRAY);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(cell);
        }
    }
}
