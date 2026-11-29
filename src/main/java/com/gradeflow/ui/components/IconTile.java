package com.gradeflow.ui.components;

import com.gradeflow.ui.theme.Theme;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/** A rounded, tinted square holding an icon, used on statistic cards and empty states. */
public class IconTile extends PaintedComponent {

    private static final long serialVersionUID = 1L;

    private final int tileSize;
    private VectorIcon icon;
    private Color background;

    public IconTile(IconType type, Color accent, int tileSize) {
        this.tileSize = tileSize;
        setAccent(type, accent);
        Dimension size = new Dimension(tileSize, tileSize);
        setPreferredSize(size);
        setMinimumSize(size);
        setMaximumSize(size);
    }

    public final void setAccent(IconType type, Color accent) {
        this.icon = new VectorIcon(type, Math.round(tileSize * 0.5f), accent);
        this.background = Theme.mix(accent, Color.WHITE, 0.88);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(background);
        g.fill(new RoundRectangle2D.Float(0, 0, tileSize, tileSize, tileSize * 0.36f, tileSize * 0.36f));
        icon.paintIcon(this, g, (tileSize - icon.getIconWidth()) / 2, (tileSize - icon.getIconHeight()) / 2);
        g.dispose();
    }
}
