package com.gradeflow.ui.components;

import com.gradeflow.ui.theme.Theme;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/**
 * A rounded "pill" with a text label, e.g. a grade ("A+") or a result ("PASS").
 * Colour is always accompanied by the text, so the badge is readable without colour.
 */
public class BadgeLabel extends PaintedComponent {

    private static final long serialVersionUID = 1L;

    /** Horizontal placement of the pill inside the component. */
    public enum Alignment { LEADING, CENTER }

    private String text = "";
    private Color foreground = Theme.TEXT;
    private Color background = Theme.SURFACE_ALT;
    private Alignment alignment = Alignment.LEADING;
    private IconType icon;

    public BadgeLabel() {
        setFont(Theme.font(11.5f, Font.BOLD));
    }

    public BadgeLabel(String text, Color foreground, Color background) {
        this();
        setBadge(text, foreground, background, null);
    }

    public void setBadge(String text, Color foreground, Color background, IconType icon) {
        this.text = text == null ? "" : text;
        this.foreground = foreground;
        this.background = background;
        this.icon = icon;
        getAccessibleContext().setAccessibleName(this.text);
        revalidate();
        repaint();
    }

    public void setAlignment(Alignment alignment) {
        this.alignment = alignment;
        repaint();
    }

    public String getText() {
        return text;
    }

    private int pillWidth(FontMetrics metrics) {
        return metrics.stringWidth(text) + 20 + (icon != null ? 16 : 0);
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics metrics = getFontMetrics(getFont());
        return new Dimension(pillWidth(metrics) + 2, 24);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (text.isEmpty()) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(getFont());
        FontMetrics metrics = g.getFontMetrics();
        int width = Math.min(pillWidth(metrics), getWidth() - 2);
        int height = 22;
        int x = alignment == Alignment.CENTER ? (getWidth() - width) / 2 : 1;
        int y = (getHeight() - height) / 2;
        g.setColor(background);
        g.fill(new RoundRectangle2D.Float(x, y, width, height, height, height));
        int textX = x + 10;
        if (icon != null) {
            new VectorIcon(icon, 12, foreground).paintIcon(this, g, textX, y + 5);
            textX += 16;
        }
        g.setColor(foreground);
        g.drawString(text, textX, y + (height - metrics.getHeight()) / 2 + metrics.getAscent());
        g.dispose();
    }
}
