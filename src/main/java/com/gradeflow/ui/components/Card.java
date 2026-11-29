package com.gradeflow.ui.components;

import com.gradeflow.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/** A white, rounded, softly bordered surface: the basic building block of every page. */
public class Card extends JPanel {

    private static final long serialVersionUID = 1L;

    private Color surface = Theme.SURFACE;
    private Color outline = Theme.BORDER;

    public Card() {
        this(new BorderLayout());
    }

    public Card(LayoutManager layout) {
        super(layout);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
    }

    public void setSurface(Color surface, Color outline) {
        this.surface = surface;
        this.outline = outline;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1,
                Theme.RADIUS, Theme.RADIUS);
        g.setColor(surface);
        g.fill(shape);
        g.setColor(outline);
        g.draw(shape);
        g.dispose();
        super.paintComponent(graphics);
    }
}
