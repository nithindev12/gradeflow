package com.gradeflow.ui.components;

import com.gradeflow.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;

/**
 * A key figure on the dashboard or analytics page: label, large value, and a
 * short caption that explains the number.
 */
public class StatCard extends Card {

    private static final long serialVersionUID = 1L;

    private final JLabel valueLabel;
    private final JLabel captionLabel;

    public StatCard(String title, IconType icon, Color accent) {
        super(new BorderLayout(12, 0));
        setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        JLabel titleLabel = UiFactory.label(title, Theme.font(12.5f, Font.BOLD), Theme.TEXT_MUTED);
        valueLabel = UiFactory.label("\u2014", Theme.statValue(), Theme.TEXT);
        captionLabel = UiFactory.label(" ", Theme.caption(), Theme.TEXT_SUBTLE);

        JPanel text = UiFactory.stack(titleLabel, UiFactory.vgap(6), valueLabel, UiFactory.vgap(3), captionLabel);
        add(text, BorderLayout.CENTER);

        JPanel iconHolder = new JPanel(new BorderLayout());
        iconHolder.setOpaque(false);
        iconHolder.add(new IconTile(icon, accent, 38), BorderLayout.NORTH);
        add(iconHolder, BorderLayout.EAST);

        getAccessibleContext().setAccessibleName(title);
    }

    /** Sets a numeric value (large type). */
    public void setValue(String value) {
        valueLabel.setFont(Theme.statValue());
        valueLabel.setText(value);
        valueLabel.setToolTipText(null);
        getAccessibleContext().setAccessibleDescription(value + " " + captionLabel.getText());
    }

    /** Sets a textual value such as a name; slightly smaller and truncated with a tooltip. */
    public void setTextValue(String value) {
        valueLabel.setFont(Theme.font(18f, Font.BOLD));
        valueLabel.setText(value);
        valueLabel.setToolTipText(value);
        getAccessibleContext().setAccessibleDescription(value + " " + captionLabel.getText());
    }

    public void setCaption(String caption, Color color) {
        captionLabel.setText(caption == null || caption.isEmpty() ? " " : caption);
        captionLabel.setForeground(color == null ? Theme.TEXT_SUBTLE : color);
        captionLabel.setToolTipText(caption);
    }
}
