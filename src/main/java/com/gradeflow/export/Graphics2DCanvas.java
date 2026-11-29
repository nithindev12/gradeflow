package com.gradeflow.export;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * {@link MarksheetCanvas} backed by Java2D. Used by the on-screen preview and by
 * the print job. The caller sets up any scaling so that one unit equals one point.
 */
public final class Graphics2DCanvas implements MarksheetCanvas {

    private final Graphics2D g;
    private final Map<FontStyle, Map<Float, Font>> fonts = new EnumMap<>(FontStyle.class);

    public Graphics2DCanvas(Graphics2D g) {
        this.g = Objects.requireNonNull(g, "g");
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    private Font font(FontStyle style, float size) {
        return fonts.computeIfAbsent(style, s -> new HashMap<>()).computeIfAbsent(size, sz ->
                new Font(Font.SANS_SERIF, style == FontStyle.BOLD ? Font.BOLD : Font.PLAIN, 12).deriveFont(sz));
    }

    @Override
    public float textWidth(String text, FontStyle style, float size) {
        if (text.isEmpty()) {
            return 0f;
        }
        return (float) font(style, size).getStringBounds(text, g.getFontRenderContext()).getWidth();
    }

    @Override
    public void drawText(String text, float x, float baselineY, FontStyle style, float size, Color color) {
        if (text.isEmpty()) {
            return;
        }
        g.setFont(font(style, size));
        g.setColor(color);
        g.drawString(text, x, baselineY);
    }

    @Override
    public void fillRect(float x, float y, float width, float height, Color color) {
        g.setColor(color);
        g.fill(new Rectangle2D.Float(x, y, width, height));
    }

    @Override
    public void strokeRect(float x, float y, float width, float height, Color color, float lineWidth) {
        g.setColor(color);
        g.setStroke(new BasicStroke(lineWidth));
        g.draw(new Rectangle2D.Float(x, y, width, height));
    }

    @Override
    public void drawLine(float x1, float y1, float x2, float y2, Color color, float lineWidth) {
        g.setColor(color);
        g.setStroke(new BasicStroke(lineWidth));
        g.draw(new Line2D.Float(x1, y1, x2, y2));
    }
}
