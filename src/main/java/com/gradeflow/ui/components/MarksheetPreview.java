package com.gradeflow.ui.components;

import com.gradeflow.export.Graphics2DCanvas;
import com.gradeflow.export.MarksheetLayout;
import com.gradeflow.model.Marksheet;

import javax.swing.JViewport;
import javax.swing.Scrollable;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * On-screen marksheet: an A4 "sheet of paper" scaled to the available width,
 * drawn by the same {@link MarksheetLayout} that produces printouts and PDFs.
 */
public class MarksheetPreview extends PaintedComponent implements Scrollable {

    private static final long serialVersionUID = 1L;

    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.PANEL;
    }
    private static final int PADDING = 28;
    private static final double MIN_SCALE = 0.55;
    private static final double MAX_SCALE = 1.45;
    private static final String VIEWPORT_KEY = "gradeflow.previewResizeListener";

    private final MarksheetLayout layout = new MarksheetLayout();
    private Marksheet marksheet;

    public MarksheetPreview() {
        setOpaque(true);
        setBackground(new Color(0xE6E9F0));
        getAccessibleContext().setAccessibleName("Marksheet preview");
    }

    public void setMarksheet(Marksheet marksheet) {
        this.marksheet = marksheet;
        getAccessibleContext().setAccessibleDescription(marksheet == null ? "No marksheet selected"
                : "Semester grade report for " + marksheet.getStudent().getName() + ", SGPA "
                + marksheet.getResult().getSgpaDisplay()
                + ", result " + marksheet.getResult().getStatus().name());
        revalidate();
        repaint();
    }

    public Marksheet getMarksheet() {
        return marksheet;
    }

    private int availableWidth() {
        if (getParent() instanceof JViewport viewport && viewport.getWidth() > 0) {
            return viewport.getWidth();
        }
        return getWidth() > 0 ? getWidth() : 720;
    }

    private double scale() {
        double scale = (availableWidth() - 2.0 * PADDING) / MarksheetLayout.PAGE_WIDTH;
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
    }

    @Override
    public Dimension getPreferredSize() {
        double scale = scale();
        return new Dimension((int) (MarksheetLayout.PAGE_WIDTH * scale) + 2 * PADDING,
                (int) (MarksheetLayout.PAGE_HEIGHT * scale) + 2 * PADDING);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (getParent() instanceof JViewport viewport && !listeningTo(viewport)) {
            viewport.putClientProperty(VIEWPORT_KEY, Boolean.TRUE);
            viewport.addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    revalidate();
                    repaint();
                }
            });
        }
    }

    private static boolean listeningTo(JViewport viewport) {
        return Boolean.TRUE.equals(viewport.getClientProperty(VIEWPORT_KEY));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            if (marksheet == null) {
                return;
            }
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double scale = scale();
            double pageWidth = MarksheetLayout.PAGE_WIDTH * scale;
            double pageHeight = MarksheetLayout.PAGE_HEIGHT * scale;
            double x = Math.max(PADDING, (getWidth() - pageWidth) / 2);
            double y = PADDING;
            for (int i = 1; i <= 4; i++) {
                g.setColor(new Color(15, 23, 42, 14));
                g.fill(new RoundRectangle2D.Double(x - i, y - i + 3, pageWidth + 2 * i, pageHeight + 2 * i, 6 + i, 6 + i));
            }
            g.setColor(Color.WHITE);
            g.fill(new Rectangle2D.Double(x, y, pageWidth, pageHeight));
            g.translate(x, y);
            g.scale(scale, scale);
            g.clip(new Rectangle2D.Double(0, 0, MarksheetLayout.PAGE_WIDTH, MarksheetLayout.PAGE_HEIGHT));
            layout.render(marksheet, new Graphics2DCanvas(g));
        } finally {
            g.dispose();
        }
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 24;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return Math.max(24, visibleRect.height - 48);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }
}
