package com.gradeflow.export;

import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDFont;

import java.awt.Color;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;

/**
 * {@link MarksheetCanvas} backed by a PDFBox content stream.
 *
 * <p>PDF coordinates start at the bottom-left corner, so every y value is
 * flipped here. The layout code never has to know about it.</p>
 */
final class PdfCanvas implements MarksheetCanvas {

    private final PDPageContentStream stream;
    private final PdfFonts fonts;
    private final float pageHeight;
    private final Map<PDFont, Map<Integer, Boolean>> glyphSupport = new HashMap<>();

    PdfCanvas(PDPageContentStream stream, PdfFonts fonts, float pageHeight) {
        this.stream = stream;
        this.fonts = fonts;
        this.pageHeight = pageHeight;
    }

    private PDFont font(FontStyle style) {
        return style == FontStyle.BOLD ? fonts.bold() : fonts.regular();
    }

    @Override
    public float textWidth(String text, FontStyle style, float size) {
        PDFont font = font(style);
        try {
            return font.getStringWidth(sanitize(text, font)) / 1000f * size;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void drawText(String text, float x, float baselineY, FontStyle style, float size, Color color) {
        if (text.isEmpty()) {
            return;
        }
        PDFont font = font(style);
        try {
            stream.beginText();
            stream.setFont(font, size);
            stream.setNonStrokingColor(color);
            stream.newLineAtOffset(x, pageHeight - baselineY);
            stream.showText(sanitize(text, font));
            stream.endText();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void fillRect(float x, float y, float width, float height, Color color) {
        try {
            stream.setNonStrokingColor(color);
            stream.addRect(x, pageHeight - y - height, width, height);
            stream.fill();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void strokeRect(float x, float y, float width, float height, Color color, float lineWidth) {
        try {
            stream.setStrokingColor(color);
            stream.setLineWidth(lineWidth);
            stream.addRect(x, pageHeight - y - height, width, height);
            stream.stroke();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void drawLine(float x1, float y1, float x2, float y2, Color color, float lineWidth) {
        try {
            stream.setStrokingColor(color);
            stream.setLineWidth(lineWidth);
            stream.moveTo(x1, pageHeight - y1);
            stream.lineTo(x2, pageHeight - y2);
            stream.stroke();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Replaces characters the font cannot draw with '?', and control characters with spaces. */
    private String sanitize(String text, PDFont font) {
        Map<Integer, Boolean> support = glyphSupport.computeIfAbsent(font, f -> new HashMap<>());
        StringBuilder safe = new StringBuilder(text.length());
        text.codePoints().forEach(codePoint -> {
            if (Character.isISOControl(codePoint)) {
                safe.append(' ');
                return;
            }
            boolean supported = support.computeIfAbsent(codePoint, cp -> canEncode(font, cp));
            if (supported) {
                safe.appendCodePoint(codePoint);
            } else {
                safe.append('?');
            }
        });
        return safe.toString();
    }

    private static boolean canEncode(PDFont font, int codePoint) {
        try {
            font.encode(new String(Character.toChars(codePoint)));
            return true;
        } catch (IllegalArgumentException | IOException e) {
            return false;
        }
    }
}
