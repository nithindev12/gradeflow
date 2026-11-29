package com.gradeflow.ui;

import com.gradeflow.ui.components.VectorIcon;
import com.gradeflow.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.JToggleButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.RoundRectangle2D;

/** A sidebar navigation item: icon and label, with hover, selected and keyboard-focus states. */
class NavButton extends JToggleButton {

    private static final long serialVersionUID = 1L;

    NavButton(PageId page, String shortcut) {
        super(page.getLabel());
        setFont(Theme.font(13.5f, Font.BOLD));
        setIcon(new VectorIcon(page.getIcon(), 18, Theme.SIDEBAR_TEXT_MUTED));
        setSelectedIcon(new VectorIcon(page.getIcon(), 18, Color.WHITE));
        setRolloverIcon(new VectorIcon(page.getIcon(), 18, Theme.SIDEBAR_TEXT));
        setRolloverSelectedIcon(new VectorIcon(page.getIcon(), 18, Color.WHITE));
        setIconTextGap(12);
        setHorizontalAlignment(LEFT);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(page.getLabel() + " (" + shortcut + ")");
        getAccessibleContext().setAccessibleName(page.getLabel());
        getModel().addChangeListener(e -> updateForeground());
        updateForeground();
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        RoundRectangle2D shape = new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10);
        if (isSelected()) {
            g.setColor(Theme.SIDEBAR_SELECTED);
            g.fill(shape);
            g.setColor(Theme.PRIMARY);
            g.fill(new RoundRectangle2D.Float(0, 8, 3.5f, getHeight() - 16, 3, 3));
        } else if (getModel().isRollover()) {
            g.setColor(Theme.SIDEBAR_HOVER);
            g.fill(shape);
        }
        if (isFocusOwner()) {
            g.setColor(Theme.withAlpha(Color.WHITE, 120));
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new RoundRectangle2D.Float(1, 1, getWidth() - 2, getHeight() - 2, 10, 10));
        }
        g.dispose();
        super.paintComponent(graphics);
    }

    private void updateForeground() {
        setForeground(isSelected() ? Color.WHITE : getModel().isRollover() ? Theme.SIDEBAR_TEXT : Theme.SIDEBAR_TEXT_MUTED);
    }
}
