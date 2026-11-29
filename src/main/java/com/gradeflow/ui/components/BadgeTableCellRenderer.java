package com.gradeflow.ui.components;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.TableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;

/**
 * Base class for table cells that show a {@link BadgeLabel}.
 *
 * <p>Subclasses only decide <em>what</em> the badge says and which colours it
 * uses ({@link #styleFor}); this class handles everything else (selection
 * background, padding, accessibility). The table calls the same renderer method
 * for every subclass: a small, genuine use of inheritance and polymorphism.</p>
 */
public abstract class BadgeTableCellRenderer implements TableCellRenderer {

    /** What a badge should look like for a given cell value. */
    public static final class BadgeStyle {
        final String text;
        final Color foreground;
        final Color background;
        final IconType icon;

        public BadgeStyle(String text, Color foreground, Color background, IconType icon) {
            this.text = text;
            this.foreground = foreground;
            this.background = background;
            this.icon = icon;
        }
    }

    private final JPanel cell = new JPanel(new BorderLayout());
    private final BadgeLabel badge = new BadgeLabel();

    protected BadgeTableCellRenderer() {
        cell.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        cell.add(badge, BorderLayout.CENTER);
    }

    /** Returns the badge for {@code value}, or {@code null} to leave the cell empty. */
    protected abstract BadgeStyle styleFor(Object value);

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                   boolean hasFocus, int row, int column) {
        BadgeStyle style = value == null ? null : styleFor(value);
        if (style == null) {
            badge.setBadge("", table.getForeground(), table.getBackground(), null);
        } else {
            badge.setBadge(style.text, style.foreground, style.background, style.icon);
        }
        cell.setBackground(isSelected ? table.getSelectionBackground() : table.getBackground());
        cell.getAccessibleContext().setAccessibleName(style == null ? "" : style.text);
        return cell;
    }
}
