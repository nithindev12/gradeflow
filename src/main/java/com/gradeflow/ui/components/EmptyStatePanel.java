package com.gradeflow.ui.components;

import com.gradeflow.ui.theme.Theme;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/** Friendly placeholder shown when a list or page has nothing to display, with optional actions. */
public class EmptyStatePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private final JLabel titleLabel;
    private final JLabel messageLabel;

    public EmptyStatePanel(IconType icon, String title, String message, JComponent... actions) {
        super(new GridBagLayout());
        setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.insets = new Insets(0, 0, 14, 0);
        add(new IconTile(icon, Theme.PRIMARY, 56), c);

        titleLabel = UiFactory.centered(title, Theme.font(16f, Font.BOLD), Theme.TEXT);
        c.gridy++;
        c.insets = new Insets(0, 0, 6, 0);
        add(titleLabel, c);

        messageLabel = new JLabel();
        messageLabel.setHorizontalAlignment(SwingConstants.CENTER);
        messageLabel.setFont(Theme.body());
        messageLabel.setForeground(Theme.TEXT_MUTED);
        setMessage(message);
        c.gridy++;
        c.insets = new Insets(0, 0, 16, 0);
        add(messageLabel, c);

        if (actions.length > 0) {
            JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
            row.setOpaque(false);
            for (JComponent action : actions) {
                row.add(action);
            }
            c.gridy++;
            add(row, c);
        }
    }

    public void setTitle(String title) {
        titleLabel.setText(title);
    }

    public void setMessage(String message) {
        messageLabel.setText("<html><div style='text-align:center;width:" + Math.round(380 / 1.3f) + "px'>"
                + escapeHtml(message) + "</div></html>");
    }

    static String escapeHtml(String text) {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
