package com.gradeflow.ui.components;

import com.gradeflow.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * GradeFlow's button. Paints its own rounded background so primary, secondary,
 * danger and ghost buttons look identical on every platform, with hover, pressed,
 * disabled and keyboard-focus states.
 */
public class AppButton extends JButton {

    private static final long serialVersionUID = 1L;

    public enum Variant { PRIMARY, SECONDARY, DANGER, GHOST }

    private final Variant variant;
    private boolean hovered;
    private boolean pressed;

    public AppButton(String text, IconType icon, Variant variant) {
        super(text);
        this.variant = variant;
        setFont(Theme.font(13f, Font.BOLD));
        setForeground(foregroundColor());
        if (icon != null) {
            setIcon(new VectorIcon(icon, 16, foregroundColor()));
            setDisabledIcon(new VectorIcon(icon, 16, Theme.TEXT_SUBTLE));
            setIconTextGap(8);
        }
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setBorder(BorderFactory.createEmptyBorder(9, text == null || text.isEmpty() ? 10 : 16, 9,
                text == null || text.isEmpty() ? 10 : 16));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                pressed = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                pressed = true;
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                pressed = false;
                repaint();
            }
        });
        addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                repaint();
            }
        });
    }

    public static AppButton primary(String text, IconType icon) {
        return new AppButton(text, icon, Variant.PRIMARY);
    }

    public static AppButton secondary(String text, IconType icon) {
        return new AppButton(text, icon, Variant.SECONDARY);
    }

    public static AppButton danger(String text, IconType icon) {
        return new AppButton(text, icon, Variant.DANGER);
    }

    public static AppButton ghost(String text, IconType icon) {
        return new AppButton(text, icon, Variant.GHOST);
    }

    private Color foregroundColor() {
        return switch (variant) {
            case PRIMARY, DANGER -> Color.WHITE;
            case SECONDARY -> Theme.TEXT;
            case GHOST -> Theme.PRIMARY;
        };
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setForeground(enabled ? foregroundColor() : Theme.TEXT_SUBTLE);
        setCursor(Cursor.getPredefinedCursor(enabled ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension size = super.getPreferredSize();
        return new Dimension(size.width, Math.max(size.height, 38));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float arc = 10;
        RoundRectangle2D shape = new RoundRectangle2D.Float(1, 1, getWidth() - 2, getHeight() - 2, arc, arc);
        Color fill = backgroundColor();
        if (fill != null) {
            g.setColor(fill);
            g.fill(shape);
        }
        if (variant == Variant.SECONDARY) {
            g.setColor(isEnabled() ? Theme.BORDER_STRONG : Theme.BORDER);
            g.setStroke(new BasicStroke(1f));
            g.draw(shape);
        }
        if (isFocusOwner()) {
            g.setColor(Theme.withAlpha(Theme.PRIMARY, 150));
            g.setStroke(new BasicStroke(2f));
            g.draw(new RoundRectangle2D.Float(1.5f, 1.5f, getWidth() - 3, getHeight() - 3, arc, arc));
        }
        g.dispose();
        super.paintComponent(graphics);
    }

    private Color backgroundColor() {
        if (!isEnabled()) {
            return variant == Variant.GHOST ? null : Theme.SURFACE_ALT;
        }
        boolean active = pressed || getModel().isPressed();
        return switch (variant) {
            case PRIMARY -> active ? Theme.PRIMARY_PRESSED : hovered ? Theme.PRIMARY_HOVER : Theme.PRIMARY;
            case DANGER -> active ? Theme.DANGER_HOVER.darker() : hovered ? Theme.DANGER_HOVER : Theme.DANGER;
            case SECONDARY -> active ? Theme.BORDER : hovered ? Theme.SURFACE_ALT : Theme.SURFACE;
            case GHOST -> active ? Theme.PRIMARY_SOFT.darker() : hovered ? Theme.PRIMARY_SOFT : null;
        };
    }
}
