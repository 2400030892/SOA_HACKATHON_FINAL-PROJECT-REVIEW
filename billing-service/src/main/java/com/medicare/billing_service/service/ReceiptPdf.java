package com.medicare.billing_service.service;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.AttributedString;
import java.util.Locale;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.springframework.stereotype.Component;

import com.medicare.billing_service.entity.Bill;

@Component
public class ReceiptPdf {

    private static final Color INK = new Color(29, 42, 48);
    private static final Color TEAL = new Color(20, 74, 73);
    private static final Color MUTED = new Color(66, 88, 91);
    private static final Color PALE = new Color(234, 245, 243);

    public byte[] create(Bill bill) throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(540, 408));
            document.addPage(page);
            document.getDocumentInformation().setTitle("MediCare Payment Receipt");

            PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            try (PDPageContentStream canvas = new PDPageContentStream(document, page)) {
                fill(canvas, TEAL, 0, 318, 540, 90);
                text(canvas, bold, 11, Color.WHITE, 48, 373, "MEDICARE HEALTH ALLIANCES");
                text(canvas, bold, 26, Color.WHITE, 48, 338, "Payment receipt");

                text(canvas, bold, 10, MUTED, 48, 280, "BILL ID");
                text(canvas, regular, 16, INK, 48, 255, bill.getId().toString());
                text(canvas, bold, 10, MUTED, 290, 280, "APPOINTMENT ID");
                text(canvas, regular, 16, INK, 290, 255, bill.getAppointmentId().toString());

                text(canvas, bold, 10, MUTED, 48, 222, "PATIENT NAME");
                patientName(document, canvas, regular, bill.getPatientName());

                fill(canvas, PALE, 48, 45, 444, 78);
                text(canvas, bold, 10, MUTED, 64, 96, "AMOUNT PAID");
                text(canvas, bold, 23, INK, 64, 64, String.format(Locale.ROOT, "INR %,.2f", bill.getAmount()));
                text(canvas, bold, 10, MUTED, 342, 96, "PAYMENT STATUS");
                text(canvas, bold, 16, TEAL, 342, 66, "PAID");
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private static void patientName(PDDocument document, PDPageContentStream canvas, PDFont font, String name)
            throws IOException {
        String displayName = name == null ? "" : name.replaceAll("\\p{Cc}", " ").strip();
        if (displayName.isEmpty()) {
            return;
        }

        try {
            if (font.getStringWidth(displayName) / 1000 * 15 <= 444) {
                text(canvas, font, 15, INK, 48, 198, displayName);
                return;
            }
        } catch (IllegalArgumentException unsupportedGlyph) {
            // Use Java's platform font fallback for characters outside the PDF font's encoding.
        }

        BufferedImage image = new BufferedImage(888, 152, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.scale(2, 2);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setColor(INK);
            AttributedString attributed = new AttributedString(displayName);
            attributed.addAttribute(TextAttribute.FONT, new Font(Font.SANS_SERIF, Font.PLAIN, 14));
            LineBreakMeasurer lines = new LineBreakMeasurer(attributed.getIterator(), graphics.getFontRenderContext());
            float baseline = 0;
            while (lines.getPosition() < displayName.length()) {
                TextLayout line = lines.nextLayout(438);
                baseline += line.getAscent();
                line.draw(graphics, 0, baseline);
                baseline += line.getDescent() + line.getLeading();
            }
        } finally {
            graphics.dispose();
        }
        canvas.drawImage(LosslessFactory.createFromImage(document, image), 48, 138, 444, 76);
    }

    private static void fill(PDPageContentStream canvas, Color color, float x, float y, float width, float height)
            throws IOException {
        canvas.setNonStrokingColor(color);
        canvas.addRect(x, y, width, height);
        canvas.fill();
    }

    private static void text(PDPageContentStream canvas, PDFont font, float size, Color color, float x, float y,
            String value) throws IOException {
        canvas.beginText();
        canvas.setFont(font, size);
        canvas.setNonStrokingColor(color);
        canvas.newLineAtOffset(x, y);
        canvas.showText(value);
        canvas.endText();
    }
}
