package com.gradeflow.ui.components;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;

/**
 * Stacks components vertically, each stretched to the container's full width
 * and given its preferred height, separated by a fixed gap.
 *
 * <p>Used for scrolling pages. Unlike GridBagLayout, it never falls back to
 * minimum sizes when the window is narrow, so cards keep their natural height
 * at any window width.</p>
 */
public class VerticalStackLayout implements LayoutManager {

    private final int gap;

    public VerticalStackLayout(int gap) {
        this.gap = gap;
    }

    @Override
    public void addLayoutComponent(String name, Component component) {
    }

    @Override
    public void removeLayoutComponent(Component component) {
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        Insets insets = parent.getInsets();
        int width = 0;
        int height = 0;
        int visible = 0;
        for (Component child : parent.getComponents()) {
            if (!child.isVisible()) {
                continue;
            }
            width = Math.max(width, child.getMinimumSize().width);
            height += child.getPreferredSize().height;
            visible++;
        }
        height += Math.max(0, visible - 1) * gap;
        return new Dimension(width + insets.left + insets.right, height + insets.top + insets.bottom);
    }

    @Override
    public Dimension minimumLayoutSize(Container parent) {
        return preferredLayoutSize(parent);
    }

    @Override
    public void layoutContainer(Container parent) {
        Insets insets = parent.getInsets();
        int width = parent.getWidth() - insets.left - insets.right;
        int y = insets.top;
        for (Component child : parent.getComponents()) {
            if (!child.isVisible()) {
                continue;
            }
            int height = child.getPreferredSize().height;
            child.setBounds(insets.left, y, width, height);
            y += height + gap;
        }
    }
}
