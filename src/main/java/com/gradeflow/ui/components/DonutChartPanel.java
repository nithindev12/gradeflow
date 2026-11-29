package com.gradeflow.ui.components;

import com.gradeflow.ui.theme.Theme;
import com.gradeflow.util.Formatters;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** Donut chart with a centre figure and a legend showing counts and percentages. */
public class DonutChartPanel extends ChartPanel {

    private static final long serialVersionUID = 1L;

    public record Segment(String label, int value, Color color) {
    }

    private List<Segment> segments = List.of();
    private String centerValue = "";
    private String centerCaption = "";
    private Rectangle donutBounds = new Rectangle();

    public DonutChartPanel(String title, String subtitle) {
        super(title, subtitle);
    }

    public void setData(List<Segment> segments, String centerValue, String centerCaption) {
        this.segments = List.copyOf(segments);
        this.centerValue = centerValue;
        this.centerCaption = centerCaption;
        repaint();
    }

    private int total() {
        return segments.stream().mapToInt(Segment::value).sum();
    }

    @Override
    protected boolean hasData() {
        return total() > 0;
    }

    @Override
    protected void paintChart(Graphics2D g, Rectangle area) {
        int total = total();
        int diameter = Math.max(80, Math.min(area.height - 8, (int) (area.width * 0.48)));
        int thickness = Math.max(14, diameter / 6);
        int x = area.x + 6;
        int y = area.y + (area.height - diameter) / 2;
        donutBounds = new Rectangle(x, y, diameter, diameter);

        float inset = thickness / 2f;
        Arc2D.Float arc = new Arc2D.Float(x + inset, y + inset, diameter - thickness, diameter - thickness, 0, 0, Arc2D.OPEN);
        g.setStroke(new BasicStroke(thickness, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        double start = 90;
        for (Segment segment : segments) {
            if (segment.value() == 0) {
                continue;
            }
            double extent = -360.0 * segment.value() / total;
            double gap = segments.stream().filter(s -> s.value() > 0).count() > 1 ? 1.2 : 0;
            arc.setAngleStart(start - gap / 2);
            arc.setAngleExtent(extent + gap);
            g.setColor(segment.color());
            g.draw(arc);
            start += extent;
        }

        g.setFont(Theme.font(20f, Font.BOLD));
        FontMetrics big = g.getFontMetrics();
        g.setColor(Theme.TEXT);
        int centerX = x + diameter / 2;
        int centerY = y + diameter / 2;
        g.drawString(centerValue, centerX - big.stringWidth(centerValue) / 2, centerY + big.getAscent() / 2 - 6);
        g.setFont(Theme.caption());
        FontMetrics small = g.getFontMetrics();
        g.setColor(Theme.TEXT_SUBTLE);
        g.drawString(centerCaption, centerX - small.stringWidth(centerCaption) / 2, centerY + big.getAscent() / 2 + 10);

        int legendX = x + diameter + 28;
        int legendWidth = area.x + area.width - legendX;
        int rowHeight = 44;
        int legendY = area.y + (area.height - rowHeight * segments.size()) / 2;
        for (Segment segment : segments) {
            g.setColor(segment.color());
            g.fill(new RoundRectangle2D.Float(legendX, legendY + 5, 12, 12, 4, 4));
            g.setFont(Theme.font(13f, Font.BOLD));
            g.setColor(Theme.TEXT);
            drawClipped(g, segment.label(), legendX + 20, legendY + 16, legendWidth - 20);
            g.setFont(Theme.caption());
            g.setColor(Theme.TEXT_MUTED);
            String detail = Formatters.plural(segment.value(), "student", "students") + "  \u00B7  "
                    + Formatters.percent(segment.value() * 100.0 / total);
            drawClipped(g, detail, legendX + 20, legendY + 33, legendWidth - 20);
            legendY += rowHeight;
        }
    }

    @Override
    protected String tooltipAt(Point point) {
        Ellipse2D outer = new Ellipse2D.Double(donutBounds.x, donutBounds.y, donutBounds.width, donutBounds.height);
        if (!outer.contains(point)) {
            return null;
        }
        double dx = point.x - donutBounds.getCenterX();
        double dy = donutBounds.getCenterY() - point.y;
        double angleFromTop = (Math.toDegrees(Math.atan2(dx, dy)) + 360) % 360; // clockwise from 12 o'clock
        int total = total();
        double cumulative = 0;
        for (Segment segment : segments) {
            cumulative += 360.0 * segment.value() / total;
            if (angleFromTop <= cumulative && segment.value() > 0) {
                return segment.label() + ": " + Formatters.plural(segment.value(), "student", "students");
            }
        }
        return null;
    }
}
