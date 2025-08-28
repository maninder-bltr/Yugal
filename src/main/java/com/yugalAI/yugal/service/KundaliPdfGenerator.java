package com.yugalAI.yugal.service;

import com.yugalAI.yugal.dto.Mahadasha;
import com.yugalAI.yugal.model.BirthData;
import com.yugalAI.yugal.model.Chart;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static com.yugalAI.yugal.utils.AstroUtils.*;
import static org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA;
import static org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA_BOLD;

@Component
public class KundaliPdfGenerator {

    private static final float MARGIN = 50f;
    private static final float LINE_HEIGHT = 12f;
    private static final float HEADER_SPACE = 24f;
    private static final PDRectangle PAGE_SIZE = PDRectangle.A4;

    public byte[] generatePdf(BirthData bd,
                              Chart chart,
                              Map<String, String> divisional,
                              List<String> yogas,
                              Map<String, Object> dasha) throws Exception {

        try (PDDocument doc = new PDDocument()) {

            // Use built-in PDF fonts
            PDFont headerFont = new PDType1Font(HELVETICA_BOLD);
            PDFont normalFont = new PDType1Font(HELVETICA);

            PDPage page = new PDPage(PAGE_SIZE);
            doc.addPage(page);
            float y = page.getMediaBox().getHeight() - MARGIN;

            PDPageContentStream cs = new PDPageContentStream(doc, page);

            // Header
            cs.beginText();
            cs.setFont(headerFont, 18f);
            cs.newLineAtOffset(MARGIN, y);
            cs.showText("Kundali / Birth Chart - " + safe(bd.getName()));
            cs.endText();
            y -= HEADER_SPACE;

            // Basic info
            cs.beginText();
            cs.setFont(normalFont, 10f);
            cs.newLineAtOffset(MARGIN, y);
            cs.showText("Birth Date/Time (Local): "
                    + bd.getLocalDateTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                    + "   Zone: " + bd.getZoneId());
            cs.endText();
            y -= (LINE_HEIGHT + 6f);

            // Planets header
            cs.beginText();
            cs.setFont(headerFont, 12f);
            cs.newLineAtOffset(MARGIN, y);
            cs.showText("Planets (Sign + Degree):");
            cs.endText();
            y -= (LINE_HEIGHT + 4f);

            // Planets list
            for (Map.Entry<String, Double> e : chart.planetLongitudes.entrySet()) {
                String line = String.format("%-8s : %s", e.getKey(), formatSignDeg(e.getValue()));
                if (y < MARGIN + 100) {
                    cs.close();
                    page = new PDPage(PAGE_SIZE);
                    doc.addPage(page);
                    cs = new PDPageContentStream(doc, page);
                    y = page.getMediaBox().getHeight() - MARGIN;
                }
                cs.beginText();
                cs.setFont(normalFont, 10f);
                cs.newLineAtOffset(MARGIN + 10f, y);
                cs.showText(line);
                cs.endText();
                y -= LINE_HEIGHT;
            }

            y -= 8f;
            cs.beginText();
            cs.setFont(headerFont, 12f);
            cs.newLineAtOffset(MARGIN, y);
            cs.showText("Ascendant (Lagna): " + formatSignDeg(chart.ascendant));
            cs.endText();
            y -= (LINE_HEIGHT + 8f);

            // Divisional charts
            cs.beginText();
            cs.setFont(headerFont, 12f);
            cs.newLineAtOffset(MARGIN, y);
            cs.showText("Divisional charts (sample D9 / D10):");
            cs.endText();
            y -= (LINE_HEIGHT + 6f);

            for (Map.Entry<String, String> e : divisional.entrySet()) {
                if (y < MARGIN + 100) {
                    cs.close();
                    page = new PDPage(PAGE_SIZE);
                    doc.addPage(page);
                    cs = new PDPageContentStream(doc, page);
                    y = page.getMediaBox().getHeight() - MARGIN;
                }
                cs.beginText();
                cs.setFont(normalFont, 9f);
                cs.newLineAtOffset(MARGIN + 10f, y);
                cs.showText(String.format("%-22s : %s", e.getKey(), e.getValue()));
                cs.endText();
                y -= 10f;
            }

            y -= 8f;
            cs.beginText();
            cs.setFont(headerFont, 12f);
            cs.newLineAtOffset(MARGIN, y);
            cs.showText("Detected Yogas / Doshas:");
            cs.endText();
            y -= (LINE_HEIGHT + 6f);

            for (String s : yogas) {
                if (y < MARGIN + 100) {
                    cs.close();
                    page = new PDPage(PAGE_SIZE);
                    doc.addPage(page);
                    cs = new PDPageContentStream(doc, page);
                    y = page.getMediaBox().getHeight() - MARGIN;
                }
                cs.beginText();
                cs.setFont(normalFont, 10f);
                cs.newLineAtOffset(MARGIN + 10f, y);
                cs.showText("- " + s);
                cs.endText();
                y -= LINE_HEIGHT;
            }

            y -= 6f;
            cs.beginText();
            cs.setFont(headerFont, 12f);
            cs.newLineAtOffset(MARGIN, y);
            cs.showText("Vimshottari Mahadasha (approx):");
            cs.endText();
            y -= (LINE_HEIGHT + 6f);

            @SuppressWarnings("unchecked")
            var list = (List<?>) dasha.get("mahadashas");
            if (list != null) {
                for (Object o : list) {
                    if (y < MARGIN + 100) {
                        cs.close();
                        page = new PDPage(PAGE_SIZE);
                        doc.addPage(page);
                        cs = new PDPageContentStream(doc, page);
                        y = page.getMediaBox().getHeight() - MARGIN;
                    }
                    var md = (Mahadasha) o;
                    cs.beginText();
                    cs.setFont(normalFont, 10f);
                    cs.newLineAtOffset(MARGIN + 10f, y);
                    cs.showText(String.format("%s : %s to %s", md.getLord(), md.getStart(), md.getEnd()));
                    cs.endText();
                    y -= LINE_HEIGHT;
                }
            }

            cs.close();

            try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                doc.save(baos);
                return baos.toByteArray();
            }
        }
    }


    private static String safe(String s) {
        return (s == null) ? "" : s;
    }

    private String formatSignDeg(double lon) {
        int rashi = rashiIndex(lon);
        double deg = degInSign(lon);
        return rashiName(rashi) + " " + String.format("%.2f°", deg);
    }
}
