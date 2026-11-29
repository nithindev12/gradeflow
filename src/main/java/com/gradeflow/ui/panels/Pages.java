package com.gradeflow.ui.panels;

import com.gradeflow.ui.components.Card;
import com.gradeflow.ui.components.ChartPanel;
import com.gradeflow.ui.components.ScrollablePanel;
import com.gradeflow.ui.components.VerticalStackLayout;
import com.gradeflow.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;

/** Layout helpers shared by the pages, so every page has the same padding and scrolling behaviour. */
final class Pages {

    private Pages() {
    }

    /** A vertically scrolling page body that reflows to the window width. */
    static ScrollablePanel body() {
        ScrollablePanel body = new ScrollablePanel(new VerticalStackLayout(Theme.GAP));
        body.setBackground(Theme.BACKGROUND);
        body.setBorder(BorderFactory.createEmptyBorder(Theme.PAGE_PADDING, Theme.PAGE_PADDING,
                Theme.PAGE_PADDING, Theme.PAGE_PADDING));
        return body;
    }

    /** Adds a full-width section to a page body built with {@link #body()}. */
    static void addSection(JPanel body, JComponent section) {
        body.add(section);
    }

    /**
     * Wraps a column so a GridBagLayout can shrink its width freely but never its
     * height (GridBagLayout otherwise drops to minimum heights when space is tight).
     */
    static JComponent flexibleColumn(JComponent column) {
        JPanel wrapper = new JPanel(new BorderLayout()) {
            private static final long serialVersionUID = 1L;

            @Override
            public Dimension getMinimumSize() {
                return new Dimension(0, getPreferredSize().height);
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(100, super.getPreferredSize().height);
            }
        };
        wrapper.setOpaque(false);
        wrapper.add(column, BorderLayout.CENTER);
        return wrapper;
    }

    static JScrollPane scroll(JComponent body) {
        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.BACKGROUND);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        return scroll;
    }

    /** Equal-width columns with the standard gap. */
    static JPanel columns(JComponent... components) {
        JPanel row = new JPanel(new GridLayout(1, components.length, Theme.GAP, 0));
        row.setOpaque(false);
        for (JComponent component : components) {
            row.add(component);
        }
        return row;
    }

    static Card chartCard(ChartPanel chart, int height) {
        Card card = new Card();
        chart.setPreferredSize(new Dimension(380, height));
        card.add(chart, BorderLayout.CENTER);
        return card;
    }

    /** Runs {@code refresh} now if the page is on screen; otherwise it runs when the page is next shown. */
    static void refreshIfShowing(JComponent page, Runnable refresh) {
        Runnable task = () -> {
            if (page.isShowing()) {
                refresh.run();
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }
}
