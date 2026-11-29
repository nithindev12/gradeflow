package com.gradeflow.ui.components;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Objects;

/**
 * Resolution-independent line icons drawn with Java2D on a 24 x 24 grid.
 * They stay sharp on high-DPI screens and take any colour.
 */
public final class VectorIcon implements Icon {

    private final IconType type;
    private final int size;
    private final Color color;

    public VectorIcon(IconType type, int size, Color color) {
        this.type = Objects.requireNonNull(type, "type");
        this.size = size;
        this.color = Objects.requireNonNull(color, "color");
    }

    public VectorIcon withColor(Color newColor) {
        return new VectorIcon(type, size, newColor);
    }

    public IconType getType() {
        return type;
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.translate(x, y);
            g.scale(size / 24.0, size / 24.0);
            g.setColor(color);
            g.setStroke(new BasicStroke(size <= 16 ? 2.1f : 1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            draw(g);
        } finally {
            g.dispose();
        }
    }

    private void draw(Graphics2D g) {
        switch (type) {
            case LOGO -> {
                g.draw(path(12, 4, 22, 9, 12, 14, 2, 9, true));
                Path2D base = new Path2D.Float();
                base.moveTo(6, 11);
                base.lineTo(6, 16);
                base.curveTo(6, 18.5, 18, 18.5, 18, 16);
                base.lineTo(18, 11);
                g.draw(base);
                line(g, 22, 9, 22, 15);
            }
            case DASHBOARD -> {
                g.draw(round(3, 3, 7, 9));
                g.draw(round(14, 3, 7, 5));
                g.draw(round(14, 12, 7, 9));
                g.draw(round(3, 16, 7, 5));
            }
            case STUDENTS -> {
                g.draw(new Ellipse2D.Float(5.5f, 4.5f, 7, 7));
                g.draw(person(2.5f, 15.5f, 20.5f));
                Path2D second = new Path2D.Float();
                second.moveTo(15.5, 4.8);
                second.curveTo(18.5, 5.5, 18.5, 10.5, 15.5, 11.2);
                g.draw(second);
                Path2D shoulder = new Path2D.Float();
                shoulder.moveTo(17.5, 14.2);
                shoulder.curveTo(20, 15, 21.5, 17, 21.5, 20.5);
                g.draw(shoulder);
            }
            case USER -> {
                g.draw(new Ellipse2D.Float(8.5f, 3.5f, 7, 7));
                g.draw(person(5f, 19f, 20.5f));
            }
            case ADD_STUDENT -> {
                g.draw(new Ellipse2D.Float(5.5f, 4f, 7, 7));
                g.draw(person(2.5f, 15.5f, 20.5f));
                line(g, 19, 8, 19, 14);
                line(g, 16, 11, 22, 11);
            }
            case MARKSHEET -> {
                g.draw(path(6, 3, 14, 3, 19, 8, 19, 21, 6, 21, true));
                g.draw(path(14, 3, 14, 8, 19, 8, false));
                line(g, 9, 12.5f, 16, 12.5f);
                line(g, 9, 15.5f, 16, 15.5f);
                line(g, 9, 18.5f, 13, 18.5f);
            }
            case ANALYTICS -> {
                line(g, 6, 20, 6, 13);
                line(g, 12, 20, 12, 5);
                line(g, 18, 20, 18, 10);
            }
            case SETTINGS -> {
                line(g, 4, 7, 20, 7);
                line(g, 4, 12, 20, 12);
                line(g, 4, 17, 20, 17);
                g.fill(new Ellipse2D.Float(6.5f, 4.5f, 5, 5));
                g.fill(new Ellipse2D.Float(12.5f, 9.5f, 5, 5));
                g.fill(new Ellipse2D.Float(5.5f, 14.5f, 5, 5));
            }
            case SEARCH -> {
                g.draw(new Ellipse2D.Float(4, 4, 12, 12));
                line(g, 14.5f, 14.5f, 20, 20);
            }
            case PLUS -> {
                line(g, 12, 5, 12, 19);
                line(g, 5, 12, 19, 12);
            }
            case EDIT -> {
                g.draw(path(4, 20, 4.5f, 16, 15.5f, 5, 19, 8.5f, 8, 19.5f, true));
                line(g, 13.5f, 7, 17, 10.5f);
            }
            case DELETE -> {
                line(g, 4, 7, 20, 7);
                g.draw(path(9, 7, 9, 4.5f, 15, 4.5f, 15, 7, false));
                g.draw(path(6, 7, 7, 20, 17, 20, 18, 7, false));
                line(g, 10, 11, 10, 16.5f);
                line(g, 14, 11, 14, 16.5f);
            }
            case PRINT -> {
                g.draw(path(7, 9, 7, 3, 17, 3, 17, 9, false));
                g.draw(round(3, 9, 18, 8));
                g.draw(new RoundRectangle2D.Float(7, 14, 10, 7, 1.5f, 1.5f));
            }
            case DOWNLOAD -> {
                line(g, 12, 3, 12, 15);
                g.draw(path(7, 10, 12, 15, 17, 10, false));
                g.draw(path(4, 16, 4, 20, 20, 20, 20, 16, false));
            }
            case TABLE -> {
                g.draw(round(3, 4, 18, 16));
                line(g, 3, 9.5f, 21, 9.5f);
                line(g, 3, 14.5f, 21, 14.5f);
                line(g, 9.5f, 9.5f, 9.5f, 20);
            }
            case REFRESH -> {
                g.draw(new Arc2D.Float(5, 5, 14, 14, 40, 290, Arc2D.OPEN));
                g.draw(path(18.5f, 3.5f, 17.4f, 7.7f, 13.3f, 6.6f, false));
            }
            case BACK -> {
                line(g, 19, 12, 5, 12);
                g.draw(path(11, 6, 5, 12, 11, 18, false));
            }
            case CHECK -> g.draw(path(5, 12.5f, 10, 17.5f, 19, 7, false));
            case CLOSE -> {
                line(g, 6, 6, 18, 18);
                line(g, 18, 6, 6, 18);
            }
            case ALERT -> {
                g.draw(path(12, 3.5f, 21.5f, 20, 2.5f, 20, true));
                line(g, 12, 9.5f, 12, 13.5f);
                g.fill(new Ellipse2D.Float(10.9f, 15.8f, 2.2f, 2.2f));
            }
            case INFO -> {
                g.draw(new Ellipse2D.Float(3, 3, 18, 18));
                line(g, 12, 11, 12, 16.5f);
                g.fill(new Ellipse2D.Float(10.9f, 6.9f, 2.2f, 2.2f));
            }
            case CHECK_CIRCLE -> {
                g.draw(new Ellipse2D.Float(3, 3, 18, 18));
                g.draw(path(8, 12.3f, 11, 15.3f, 16.5f, 9.5f, false));
            }
            case X_CIRCLE -> {
                g.draw(new Ellipse2D.Float(3, 3, 18, 18));
                line(g, 9, 9, 15, 15);
                line(g, 15, 9, 9, 15);
            }
            case AWARD -> {
                g.draw(new Ellipse2D.Float(7, 3, 10, 10));
                g.draw(path(9, 12.3f, 8, 21, 12, 18.5f, 16, 21, 15, 12.3f, false));
            }
            case TRENDING_UP -> {
                g.draw(path(3, 17, 9, 11, 13, 15, 21, 7, false));
                g.draw(path(15, 7, 21, 7, 21, 13, false));
            }
            case PERCENT -> {
                line(g, 19, 5, 5, 19);
                g.draw(new Ellipse2D.Float(4.5f, 4.5f, 5, 5));
                g.draw(new Ellipse2D.Float(14.5f, 14.5f, 5, 5));
            }
            case CLOCK -> {
                g.draw(new Ellipse2D.Float(3, 3, 18, 18));
                g.draw(path(12, 7, 12, 12, 15.5f, 14, false));
            }
            case FOLDER -> g.draw(path(3, 6, 10, 6, 12, 8.5f, 21, 8.5f, 21, 19, 3, 19, true));
            case DATABASE -> {
                g.draw(new Ellipse2D.Float(4, 3, 16, 5));
                line(g, 4, 5.5f, 4, 18.5f);
                line(g, 20, 5.5f, 20, 18.5f);
                g.draw(new Arc2D.Float(4, 9.5f, 16, 5, 180, 180, Arc2D.OPEN));
                g.draw(new Arc2D.Float(4, 16, 16, 5, 180, 180, Arc2D.OPEN));
            }
            case CALENDAR -> {
                g.draw(round(3, 5, 18, 16));
                line(g, 3, 10, 21, 10);
                line(g, 8, 3, 8, 7);
                line(g, 16, 3, 16, 7);
            }
            case FILTER -> g.draw(path(3, 4, 21, 4, 14, 12.5f, 14, 19, 10, 21, 10, 12.5f, true));
            case SAVE -> {
                g.draw(path(5, 3, 16, 3, 21, 8, 21, 21, 3, 21, 3, 3, true));
                g.draw(path(7, 3, 7, 8, 15, 8, 15, 3, false));
                g.draw(new RoundRectangle2D.Float(7, 13, 10, 8, 1, 1));
            }
            default -> throw new IllegalStateException("No drawing for " + type);
        }
    }

    private static Shape round(float x, float y, float w, float h) {
        return new RoundRectangle2D.Float(x, y, w, h, 4, 4);
    }

    private static Shape person(float left, float right, float bottom) {
        float mid = (left + right) / 2;
        Path2D path = new Path2D.Float();
        path.moveTo(left, bottom);
        path.curveTo(left, bottom - 4.5f, left + 3, bottom - 6.5f, mid, bottom - 6.5f);
        path.curveTo(right - 3, bottom - 6.5f, right, bottom - 4.5f, right, bottom);
        return path;
    }

    private static void line(Graphics2D g, float x1, float y1, float x2, float y2) {
        g.draw(new Line2D.Float(x1, y1, x2, y2));
    }

    /** Polyline through the given (x, y) pairs; closed if {@code close} is true. */
    private static Shape path(Object... coordinatesThenClose) {
        int count = coordinatesThenClose.length - 1;
        boolean close = (Boolean) coordinatesThenClose[count];
        Path2D path = new Path2D.Float();
        for (int i = 0; i < count; i += 2) {
            float x = ((Number) coordinatesThenClose[i]).floatValue();
            float y = ((Number) coordinatesThenClose[i + 1]).floatValue();
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        if (close) {
            path.closePath();
        }
        return path;
    }
}
