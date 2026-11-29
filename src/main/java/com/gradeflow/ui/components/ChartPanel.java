package com.gradeflow.ui.components;

import com.gradeflow.ui.theme.Theme;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;

/**
 * Base class for GradeFlow's Java2D charts.
 *
 * <p>Handles what every chart shares: title, subtitle, a readable empty state,
 * anti-aliasing and tooltips. Subclasses implement {@link #paintChart} for their
 * own kind of chart (bars, donut). This is a template-method design: the base
 * class fixes the overall painting steps and lets subclasses fill in one step.</p>
 */
public abstract class ChartPanel extends PaintedComponent {

    private static final long serialVersionUID = 1L;

    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.PANEL;
    }

    private final String title;
    private String subtitle;
    private String emptyMessage = "No data to display yet.";

    protected ChartPanel(String title, String subtitle) {
        this.title = title;
        this.subtitle = subtitle;
        setOpaque(false);
        setPreferredSize(new Dimension(420, 290));
        setMinimumSize(new Dimension(240, 220));
        setToolTipText("");
        getAccessibleContext().setAccessibleName(title);
    }

    public void setSubtitle(String subtitle) {
        this.subtitle = subtitle;
        repaint();
    }

    public void setEmptyMessage(String emptyMessage) {
        this.emptyMessage = emptyMessage;
        repaint();
    }

    /** False when there is nothing meaningful to plot; the empty message is shown instead. */
    protected abstract boolean hasData();

    /** Paints the chart body inside {@code area} (below the title). */
    protected abstract void paintChart(Graphics2D g, Rectangle area);

    /** Tooltip text for a point inside the chart, or null. */
    protected String tooltipAt(Point point) {
        return null;
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        return hasData() ? tooltipAt(event.getPoint()) : null;
    }

    @Override
    protected final void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(Theme.heading());
            g.setColor(Theme.TEXT);
            FontMetrics titleMetrics = g.getFontMetrics();
            g.drawString(title, 0, titleMetrics.getAscent());
            int headerHeight = titleMetrics.getHeight();
            if (subtitle != null && !subtitle.isEmpty()) {
                g.setFont(Theme.caption());
                g.setColor(Theme.TEXT_SUBTLE);
                g.drawString(subtitle, 0, headerHeight + g.getFontMetrics().getAscent() + 2);
                headerHeight += g.getFontMetrics().getHeight() + 2;
            }
            Rectangle area = new Rectangle(0, headerHeight + 14, getWidth(), getHeight() - headerHeight - 14);
            if (hasData()) {
                paintChart(g, area);
            } else {
                paintEmpty(g, area);
            }
        } finally {
            g.dispose();
        }
    }

    private void paintEmpty(Graphics2D g, Rectangle area) {
        VectorIcon icon = new VectorIcon(IconType.ANALYTICS, 28, Theme.BORDER_STRONG);
        int centerY = area.y + area.height / 2;
        icon.paintIcon(this, g, area.x + (area.width - 28) / 2, centerY - 34);
        g.setFont(Theme.font(13f, Font.PLAIN));
        g.setColor(Theme.TEXT_SUBTLE);
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(emptyMessage, area.x + (area.width - metrics.stringWidth(emptyMessage)) / 2,
                centerY + metrics.getAscent());
    }

    /** Draws a string, shortened with an ellipsis if wider than {@code maxWidth}. */
    protected static void drawClipped(Graphics2D g, String text, int x, int y, int maxWidth) {
        g.drawString(clip(g.getFontMetrics(), text, maxWidth), x, y);
    }

    protected static String clip(FontMetrics metrics, String text, int maxWidth) {
        if (metrics.stringWidth(text) <= maxWidth) {
            return text;
        }
        String clipped = text;
        while (clipped.length() > 1 && metrics.stringWidth(clipped + "\u2026") > maxWidth) {
            clipped = clipped.substring(0, clipped.length() - 1);
        }
        return clipped + "\u2026";
    }
}
