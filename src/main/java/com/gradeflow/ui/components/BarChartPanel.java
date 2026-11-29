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
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;

/** Vertical bar chart with gridlines, a labelled y-axis, value labels and tooltips. */
public class BarChartPanel extends ChartPanel {

    private static final long serialVersionUID = 1L;

    /** One bar: category label, value, colour and tooltip text. */
    public record Bar(String label, double value, Color color, String tooltip) {
    }

    private List<Bar> bars = List.of();
    private Double fixedMaximum;
    private boolean integerAxis;
    private DoubleFunction<String> valueFormatter = Formatters::compactNumber;
    private String yAxisTitle;
    private String xAxisTitle;
    private final List<Rectangle2D> hitAreas = new ArrayList<>();

    public BarChartPanel(String title, String subtitle) {
        super(title, subtitle);
    }

    /**
     * @param fixedMaximum top of the y-axis (e.g. 100 for marks), or null to choose automatically
     * @param integerAxis  true when values are counts, so ticks are whole numbers
     */
    public void setData(List<Bar> bars, Double fixedMaximum, boolean integerAxis) {
        this.bars = List.copyOf(bars);
        this.fixedMaximum = fixedMaximum;
        this.integerAxis = integerAxis;
        repaint();
    }

    public void setValueFormatter(DoubleFunction<String> valueFormatter) {
        this.valueFormatter = valueFormatter;
    }

    public void setAxisTitles(String xAxisTitle, String yAxisTitle) {
        this.xAxisTitle = xAxisTitle;
        this.yAxisTitle = yAxisTitle;
        repaint();
    }

    @Override
    protected boolean hasData() {
        return !bars.isEmpty();
    }

    @Override
    protected void paintChart(Graphics2D g, Rectangle area) {
        hitAreas.clear();
        double dataMax = bars.stream().mapToDouble(Bar::value).max().orElse(0);
        double step = niceStep(fixedMaximum != null ? fixedMaximum : Math.max(dataMax, integerAxis ? 4 : 1), integerAxis);
        double axisMax = fixedMaximum != null ? fixedMaximum : Math.max(step, Math.ceil(dataMax / step) * step);

        g.setFont(Theme.caption());
        FontMetrics small = g.getFontMetrics();
        int tickLabelWidth = 0;
        for (double v = 0; v <= axisMax + 1e-9; v += step) {
            tickLabelWidth = Math.max(tickLabelWidth, small.stringWidth(Formatters.compactNumber(v)));
        }
        int yTitleSpace = yAxisTitle != null ? small.getHeight() + 6 : 0;
        int bottomSpace = small.getHeight() + 8 + (xAxisTitle != null ? small.getHeight() + 4 : 0);
        Rectangle plot = new Rectangle(area.x + yTitleSpace + tickLabelWidth + 10, area.y + small.getHeight() + 4,
                0, 0);
        plot.width = area.x + area.width - plot.x - 4;
        plot.height = area.y + area.height - bottomSpace - plot.y;
        if (plot.width < 40 || plot.height < 40) {
            return;
        }

        if (yAxisTitle != null) {
            AffineTransform saved = g.getTransform();
            g.setColor(Theme.TEXT_SUBTLE);
            g.rotate(-Math.PI / 2);
            int titleWidth = small.stringWidth(yAxisTitle);
            g.drawString(yAxisTitle, -(plot.y + (plot.height + titleWidth) / 2), area.x + small.getAscent());
            g.setTransform(saved);
        }

        g.setStroke(new BasicStroke(1f));
        for (double v = 0; v <= axisMax + 1e-9; v += step) {
            int y = (int) Math.round(plot.y + plot.height - v / axisMax * plot.height);
            g.setColor(v == 0 ? Theme.BORDER_STRONG : Theme.BORDER);
            g.draw(new Line2D.Float(plot.x, y, plot.x + plot.width, y));
            String label = Formatters.compactNumber(v);
            g.setColor(Theme.TEXT_SUBTLE);
            g.drawString(label, plot.x - 8 - small.stringWidth(label), y + small.getAscent() / 2 - 1);
        }

        double slot = (double) plot.width / bars.size();
        double barWidth = Math.min(54, slot * 0.58);
        for (int i = 0; i < bars.size(); i++) {
            Bar bar = bars.get(i);
            double x = plot.x + i * slot + (slot - barWidth) / 2;
            double height = axisMax <= 0 ? 0 : Math.min(1, bar.value() / axisMax) * plot.height;
            double top = plot.y + plot.height - height;
            if (height > 0.5) {
                g.setColor(bar.color());
                double radius = Math.min(7, height);
                g.fill(new RoundRectangle2D.Double(x, top, barWidth, height, radius * 2, radius * 2));
                g.fill(new Rectangle2D.Double(x, top + radius, barWidth, height - radius));
            }
            g.setFont(Theme.font(12f, Font.BOLD));
            FontMetrics valueMetrics = g.getFontMetrics();
            String valueText = valueFormatter.apply(bar.value());
            g.setColor(Theme.TEXT);
            g.drawString(valueText, (float) (x + (barWidth - valueMetrics.stringWidth(valueText)) / 2), (float) top - 5);

            g.setFont(Theme.caption());
            g.setColor(Theme.TEXT_MUTED);
            String label = clip(small, bar.label(), (int) slot - 4);
            g.drawString(label, (float) (plot.x + i * slot + (slot - small.stringWidth(label)) / 2),
                    plot.y + plot.height + small.getAscent() + 6);
            hitAreas.add(new Rectangle2D.Double(plot.x + i * slot, plot.y, slot, plot.height + small.getHeight() + 6));
        }

        if (xAxisTitle != null) {
            g.setColor(Theme.TEXT_SUBTLE);
            g.drawString(xAxisTitle, plot.x + (plot.width - small.stringWidth(xAxisTitle)) / 2,
                    area.y + area.height - small.getDescent());
        }
    }

    @Override
    protected String tooltipAt(Point point) {
        for (int i = 0; i < hitAreas.size() && i < bars.size(); i++) {
            if (hitAreas.get(i).contains(point)) {
                return bars.get(i).tooltip();
            }
        }
        return null;
    }

    /** A "nice" tick step (1, 2 or 5 times a power of ten) giving about five gridlines. */
    static double niceStep(double maximum, boolean wholeNumbers) {
        double raw = Math.max(maximum, 1e-9) / 5;
        double magnitude = Math.pow(10, Math.floor(Math.log10(raw)));
        double residual = raw / magnitude;
        double nice = residual <= 1 ? 1 : residual <= 2 ? 2 : residual <= 5 ? 5 : 10;
        double step = nice * magnitude;
        return wholeNumbers ? Math.max(1, Math.ceil(step)) : step;
    }
}
