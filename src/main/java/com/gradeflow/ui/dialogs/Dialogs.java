package com.gradeflow.ui.dialogs;

import com.gradeflow.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import java.awt.Component;

/**
 * Consistent, friendly dialogs. Messages are plain sentences for the user;
 * stack traces are never shown (they go to the log file).
 */
public final class Dialogs {

    private Dialogs() {
    }

    /** Asks the user to confirm. For destructive actions "Cancel" is the default button. */
    public static boolean confirm(Component parent, String title, String message, String confirmLabel, boolean destructive) {
        Object[] options = {confirmLabel, "Cancel"};
        int choice = JOptionPane.showOptionDialog(parent, body(message), title, JOptionPane.YES_NO_OPTION,
                destructive ? JOptionPane.WARNING_MESSAGE : JOptionPane.QUESTION_MESSAGE, null, options,
                destructive ? options[1] : options[0]);
        return choice == 0;
    }

    /** Lets the user pick one of several options; returns its index, or -1 if the dialog was closed. */
    public static int choose(Component parent, String title, String message, int messageType, String... options) {
        return JOptionPane.showOptionDialog(parent, body(message), title, JOptionPane.DEFAULT_OPTION,
                messageType, null, options, options[0]);
    }

    public static void info(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, body(message), title, JOptionPane.INFORMATION_MESSAGE);
    }

    public static void warning(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, body(message), title, JOptionPane.WARNING_MESSAGE);
    }

    public static void error(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, body(message), title, JOptionPane.ERROR_MESSAGE);
    }

    /** A wrapping, read-only text block so long messages and file paths stay readable. */
    private static Component body(String message) {
        JTextArea text = new JTextArea(message);
        text.setEditable(false);
        text.setFocusable(false);
        text.setOpaque(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setFont(Theme.body());
        text.setForeground(Theme.TEXT);
        text.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        text.setColumns(Math.min(48, Math.max(24, message.length())));
        text.setSize(text.getPreferredSize());
        return text;
    }
}
