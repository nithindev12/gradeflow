package com.gradeflow.ui.theme;

import com.gradeflow.config.GradingPolicy;

import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;
import java.util.List;

/**
 * GradeFlow's design system: colours, type sizes and spacing used by every screen.
 * Changing a value here restyles the whole application consistently.
 */
public final class Theme {

    // Navigation
    public static final Color SIDEBAR = new Color(0x0B1B3F);
    public static final Color SIDEBAR_HOVER = new Color(0x15295A);
    public static final Color SIDEBAR_SELECTED = new Color(0x1E3A7B);
    public static final Color SIDEBAR_TEXT = new Color(0xD3DBEE);
    public static final Color SIDEBAR_TEXT_MUTED = new Color(0x8D9BBF);

    // Brand
    public static final Color PRIMARY = new Color(0x2F5BEA);
    public static final Color PRIMARY_HOVER = new Color(0x2449CF);
    public static final Color PRIMARY_PRESSED = new Color(0x1C3BAE);
    public static final Color PRIMARY_SOFT = new Color(0xE8EEFE);

    // Surfaces and text
    public static final Color BACKGROUND = new Color(0xF3F5F9);
    public static final Color SURFACE = Color.WHITE;
    public static final Color SURFACE_ALT = new Color(0xF7F8FB);
    public static final Color BORDER = new Color(0xE2E6EE);
    public static final Color BORDER_STRONG = new Color(0xC9D0DC);
    public static final Color TEXT = new Color(0x111827);
    public static final Color TEXT_MUTED = new Color(0x5B6475);
    public static final Color TEXT_SUBTLE = new Color(0x8A93A5);

    // Status (always paired with a text label, never colour alone)
    public static final Color SUCCESS = new Color(0x15803D);
    public static final Color SUCCESS_SOFT = new Color(0xDCFCE7);
    public static final Color DANGER = new Color(0xC0262D);
    public static final Color DANGER_HOVER = new Color(0xA51E24);
    public static final Color DANGER_SOFT = new Color(0xFDE3E3);
    public static final Color WARNING = new Color(0xB45309);
    public static final Color WARNING_SOFT = new Color(0xFEF3C7);

    public static final int RADIUS = 14;
    public static final int GAP = 16;
    public static final int PAGE_PADDING = 24;

    /** Distinct, colour-blind-friendly hues for grades from best to worst. */
    private static final Color[] GRADE_COLORS = {
            new Color(0x4338CA), new Color(0x2563EB), new Color(0x0F766E),
            new Color(0xB45309), new Color(0x7C3AED), new Color(0x0E7490), new Color(0x9D174D),
            new Color(0x4D7C0F), new Color(0x57534E), new Color(0x1D4ED8),
    };

    private Theme() {
    }

    /** Base UI font at a given size and style. */
    public static Font font(float size, int style) {
        Font base = UIManager.getFont("Label.font");
        if (base == null) {
            base = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
        }
        return base.deriveFont(style, size);
    }

    public static Font pageTitle() {
        return font(21f, Font.BOLD);
    }

    public static Font heading() {
        return font(15f, Font.BOLD);
    }

    public static Font subheading() {
        return font(13.5f, Font.BOLD);
    }

    public static Font body() {
        return font(13.5f, Font.PLAIN);
    }

    public static Font small() {
        return font(12.5f, Font.PLAIN);
    }

    public static Font caption() {
        return font(11.5f, Font.PLAIN);
    }

    public static Font statValue() {
        return font(25f, Font.BOLD);
    }

    /** Colour for a grade label: red for the fail label, a distinct hue for each other grade. */
    public static Color gradeColor(String grade, GradingPolicy policy) {
        if (policy.isFailLabel(grade)) {
            return DANGER;
        }
        List<String> labels = policy.getGradeLabels();
        int index = Math.max(0, labels.indexOf(grade));
        return GRADE_COLORS[index % GRADE_COLORS.length];
    }

    /** Pale tint of {@link #gradeColor} for badge backgrounds. */
    public static Color gradeSoftColor(String grade, GradingPolicy policy) {
        return mix(gradeColor(grade, policy), Color.WHITE, 0.87);
    }

    /** Blends two colours; {@code t = 0} gives {@code a}, {@code t = 1} gives {@code b}. */
    public static Color mix(Color a, Color b, double t) {
        double u = 1 - t;
        return new Color(
                (int) Math.round(a.getRed() * u + b.getRed() * t),
                (int) Math.round(a.getGreen() * u + b.getGreen() * t),
                (int) Math.round(a.getBlue() * u + b.getBlue() * t));
    }

    public static Color withAlpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }
}
