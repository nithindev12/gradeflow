package com.gradeflow.ui.components;

import com.gradeflow.ui.theme.Theme;

import javax.swing.JLayeredPane;
import javax.swing.JRootPane;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * A short, non-blocking notification near the bottom centre of the window (above the action bars),
 * e.g. "Student saved". It disappears after a few seconds or when clicked.
 */
public final class Toast extends PaintedComponent {

    private static final long serialVersionUID = 1L;
    private static final String CLIENT_KEY = "gradeflow.toast";
    private static final int VISIBLE_MILLIS = 3800;
    private static final int BOTTOM_OFFSET = 104;

    public enum Kind { SUCCESS, ERROR, INFO }

    private final String message;
    private final Kind kind;

    private Toast(String message, Kind kind) {
        this.message = message;
        this.kind = kind;
        setFont(Theme.font(13f, java.awt.Font.PLAIN));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(message);
        getAccessibleContext().setAccessibleName(message);
    }

    /** Shows a toast in the given window, replacing any toast already visible. */
    public static void show(JRootPane root, String message, Kind kind) {
        if (root == null) {
            return;
        }
        JLayeredPane layers = root.getLayeredPane();
        Object previous = root.getClientProperty(CLIENT_KEY);
        if (previous instanceof Toast old) {
            layers.remove(old);
        }
        Toast toast = new Toast(message, kind);
        FontMetrics metrics = toast.getFontMetrics(toast.getFont());
        int width = Math.min(Math.max(260, metrics.stringWidth(message) + 72), Math.min(560, layers.getWidth() - 48));
        int height = 48;
        toast.setBounds((layers.getWidth() - width) / 2, layers.getHeight() - height - BOTTOM_OFFSET, width, height);
        layers.add(toast, JLayeredPane.POPUP_LAYER);
        root.putClientProperty(CLIENT_KEY, toast);
        layers.repaint();

        Runnable dismiss = () -> {
            layers.remove(toast);
            if (root.getClientProperty(CLIENT_KEY) == toast) {
                root.putClientProperty(CLIENT_KEY, null);
            }
            layers.repaint();
        };
        Timer timer = new Timer(VISIBLE_MILLIS, e -> dismiss.run());
        timer.setRepeats(false);
        timer.start();
        toast.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                timer.stop();
                dismiss.run();
            }
        });
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0, 0, 0, 40));
        g.fill(new RoundRectangle2D.Float(1, 3, getWidth() - 2, getHeight() - 3, 14, 14));
        g.setColor(Theme.TEXT);
        g.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 3, 14, 14));

        Color accent = switch (kind) {
            case SUCCESS -> new Color(0x4ADE80);
            case ERROR -> new Color(0xF87171);
            case INFO -> new Color(0x93B4FF);
        };
        IconType iconType = switch (kind) {
            case SUCCESS -> IconType.CHECK_CIRCLE;
            case ERROR -> IconType.ALERT;
            case INFO -> IconType.INFO;
        };
        new VectorIcon(iconType, 18, accent).paintIcon(this, g, 16, (getHeight() - 3 - 18) / 2);
        g.setFont(getFont());
        g.setColor(Color.WHITE);
        FontMetrics metrics = g.getFontMetrics();
        String text = ChartPanel.clip(metrics, message, getWidth() - 60);
        g.drawString(text, 44, (getHeight() - 3 - metrics.getHeight()) / 2 + metrics.getAscent());
        g.dispose();
    }
}
