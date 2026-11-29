package com.gradeflow.export;

import java.awt.Color;

/**
 * A minimal drawing surface used by {@link MarksheetLayout}.
 *
 * <p>Coordinates are in points (1/72 inch) on an A4 page, with the origin at the
 * top-left corner and y growing downwards. There are two implementations:</p>
 * <ul>
 *   <li>{@link Graphics2DCanvas} draws with Java2D, for the on-screen preview and printing;</li>
 *   <li>{@link PdfCanvas} draws with PDFBox, for PDF export.</li>
 * </ul>
 * <p>Because the layout is written once against this interface, the preview,
 * the printout and the PDF always show the same marksheet.</p>
 */
public interface MarksheetCanvas {

    enum FontStyle { REGULAR, BOLD }

    float textWidth(String text, FontStyle style, float size);

    /** Draws text with its baseline at {@code baselineY}. */
    void drawText(String text, float x, float baselineY, FontStyle style, float size, Color color);

    void fillRect(float x, float y, float width, float height, Color color);

    void strokeRect(float x, float y, float width, float height, Color color, float lineWidth);

    void drawLine(float x1, float y1, float x2, float y2, Color color, float lineWidth);
}
