package com.gradeflow.ui.components;

import com.gradeflow.model.ActivityEntry;
import com.gradeflow.model.ActivityType;
import com.gradeflow.ui.theme.Theme;
import com.gradeflow.util.Formatters;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/** The dashboard's "Recent activity" list. */
public class ActivityListPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    public ActivityListPanel() {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
    }

    public void setEntries(List<ActivityEntry> entries, Instant now, ZoneId zone) {
        removeAll();
        if (entries.isEmpty()) {
            JLabel empty = UiFactory.muted("Changes you make will appear here.");
            empty.setBorder(BorderFactory.createEmptyBorder(18, 0, 18, 0));
            add(empty);
        }
        for (int i = 0; i < entries.size(); i++) {
            ActivityEntry entry = entries.get(i);
            JPanel row = new JPanel(new BorderLayout(12, 0));
            row.setOpaque(false);
            row.setAlignmentX(LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
            row.setBorder(BorderFactory.createCompoundBorder(
                    i < entries.size() - 1 ? BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER)
                            : BorderFactory.createEmptyBorder(),
                    BorderFactory.createEmptyBorder(8, 0, 8, 0)));
            row.add(new IconTile(iconFor(entry.getType()), colorFor(entry.getType()), 30), BorderLayout.WEST);
            JLabel message = UiFactory.label(entry.getMessage(), Theme.small(), Theme.TEXT);
            message.setToolTipText(entry.getMessage() + " \u2014 " + Formatters.dateTime(entry.getTimestamp(), zone));
            row.add(message, BorderLayout.CENTER);
            row.add(UiFactory.caption(Formatters.relativeTime(entry.getTimestamp(), now, zone)), BorderLayout.EAST);
            add(row);
        }
        revalidate();
        repaint();
    }

    private static IconType iconFor(ActivityType type) {
        return switch (type) {
            case STUDENT_ADDED -> IconType.ADD_STUDENT;
            case STUDENT_UPDATED -> IconType.EDIT;
            case STUDENT_DELETED -> IconType.DELETE;
            case EXPORTED -> IconType.DOWNLOAD;
            case PRINTED -> IconType.PRINT;
            case SETTINGS_CHANGED -> IconType.SETTINGS;
            case DATA_RESET -> IconType.DATABASE;
        };
    }

    private static Color colorFor(ActivityType type) {
        return switch (type) {
            case STUDENT_ADDED -> Theme.SUCCESS;
            case STUDENT_DELETED -> Theme.DANGER;
            case DATA_RESET -> Theme.WARNING;
            default -> Theme.PRIMARY;
        };
    }
}
