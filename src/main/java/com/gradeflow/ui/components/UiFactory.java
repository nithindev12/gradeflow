package com.gradeflow.ui.components;

import com.gradeflow.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;

/** Factory methods for consistently styled labels and small layout helpers. */
public final class UiFactory {

    /** FlatLaf client properties (ignored by other look-and-feels). */
    public static final String PLACEHOLDER = "JTextField.placeholderText";
    public static final String LEADING_ICON = "JTextField.leadingIcon";
    public static final String OUTLINE = "JComponent.outline";

    private UiFactory() {
    }

    public static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    public static JLabel heading(String text) {
        return label(text, Theme.heading(), Theme.TEXT);
    }

    public static JLabel muted(String text) {
        return label(text, Theme.small(), Theme.TEXT_MUTED);
    }

    public static JLabel caption(String text) {
        return label(text, Theme.caption(), Theme.TEXT_SUBTLE);
    }

    /** Small uppercase label used above form fields and in detail panels. */
    public static JLabel fieldLabel(String text) {
        JLabel label = label(text, Theme.font(12.5f, Font.BOLD), Theme.TEXT_MUTED);
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, 5, 0));
        return label;
    }

    /** Red message shown under an invalid field; hidden while empty. */
    public static JLabel errorLabel() {
        JLabel label = label(" ", Theme.caption(), Theme.DANGER);
        label.setIcon(new VectorIcon(IconType.ALERT, 13, Theme.DANGER));
        label.setIconTextGap(5);
        label.setVisible(false);
        return label;
    }

    public static void showError(JLabel errorLabel, String message) {
        errorLabel.setText(message == null ? " " : message);
        errorLabel.setVisible(message != null);
    }

    public static JTextField textField(String placeholder, int columns) {
        JTextField field = new JTextField(columns);
        field.setFont(Theme.body());
        field.putClientProperty(PLACEHOLDER, placeholder);
        return field;
    }

    /** Sets or clears FlatLaf's red error outline on a field. */
    public static void markInvalid(JComponent field, boolean invalid) {
        field.putClientProperty(OUTLINE, invalid ? "error" : null);
        field.repaint();
    }

    /** Card title row: heading on the left, optional component (e.g. a caption) on the right. */
    public static JPanel cardHeader(String title, JComponent trailing) {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(heading(title), BorderLayout.WEST);
        if (trailing != null) {
            header.add(trailing, BorderLayout.EAST);
        }
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));
        return header;
    }

    /** A transparent row of components, left- or right-aligned with an 8px gap. */
    public static JPanel row(int alignment, Component... components) {
        JPanel row = new JPanel(new FlowLayout(alignment, 8, 0));
        row.setOpaque(false);
        for (Component component : components) {
            row.add(component);
        }
        return row;
    }

    /** A transparent vertical stack. */
    public static JPanel stack(Component... components) {
        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        for (Component component : components) {
            if (component instanceof JComponent jc) {
                jc.setAlignmentX(Component.LEFT_ALIGNMENT);
            }
            stack.add(component);
        }
        return stack;
    }

    public static Component vgap(int height) {
        return Box.createVerticalStrut(height);
    }

    /**
     * Wraps plain text as HTML so a JLabel word-wraps it at about {@code width} screen pixels. Text is escaped.
     * Swing's HTML renderer scales CSS "px" by 1.3, so the CSS width is divided by 1.3 to compensate.
     */
    public static String wrapHtml(String text, int width) {
        String escaped = (text == null ? "" : text).replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\n", "<br>");
        return "<html><div style='width:" + Math.round(width / 1.3f) + "px'>" + escaped + "</div></html>";
    }

    public static JLabel centered(String text, Font font, Color color) {
        JLabel label = label(text, font, color);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }
}
