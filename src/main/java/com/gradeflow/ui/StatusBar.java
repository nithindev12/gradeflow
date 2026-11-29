package com.gradeflow.ui;

import com.gradeflow.ui.components.IconType;
import com.gradeflow.ui.components.UiFactory;
import com.gradeflow.ui.components.VectorIcon;
import com.gradeflow.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;

/** Bottom strip: the latest action's outcome on the left, record count and data location on the right. */
class StatusBar extends JPanel {

    private static final long serialVersionUID = 1L;

    enum Kind { INFO, SUCCESS, ERROR }

    private final JLabel message = UiFactory.label("Ready", Theme.caption(), Theme.TEXT_MUTED);
    private final JLabel records = UiFactory.label(" ", Theme.caption(), Theme.TEXT_MUTED);

    StatusBar() {
        super(new BorderLayout(16, 0));
        setBackground(Theme.SURFACE);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(6, Theme.PAGE_PADDING, 6, Theme.PAGE_PADDING)));
        message.setIconTextGap(6);
        setMessage("Ready", Kind.INFO);
        add(message, BorderLayout.CENTER);
        records.setIcon(new VectorIcon(IconType.DATABASE, 13, Theme.TEXT_SUBTLE));
        records.setIconTextGap(6);
        add(records, BorderLayout.EAST);
    }

    void setMessage(String text, Kind kind) {
        Color color = switch (kind) {
            case SUCCESS -> Theme.SUCCESS;
            case ERROR -> Theme.DANGER;
            case INFO -> Theme.TEXT_MUTED;
        };
        IconType icon = switch (kind) {
            case SUCCESS -> IconType.CHECK_CIRCLE;
            case ERROR -> IconType.ALERT;
            case INFO -> IconType.INFO;
        };
        message.setText(text.replace('\n', ' '));
        message.setToolTipText(text);
        message.setForeground(color);
        message.setIcon(new VectorIcon(icon, 13, color));
    }

    void setRecordInfo(int count, String location) {
        records.setText((count == 1 ? "1 student" : count + " students") + "  \u00B7  " + location);
        records.setToolTipText("Records are saved automatically to " + location);
    }
}
