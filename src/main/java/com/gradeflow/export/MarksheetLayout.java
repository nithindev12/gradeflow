package com.gradeflow.export;

import com.gradeflow.config.GradingPolicy;
import com.gradeflow.export.MarksheetCanvas.FontStyle;
import com.gradeflow.model.AcademicResult;
import com.gradeflow.model.Marksheet;
import com.gradeflow.model.Student;
import com.gradeflow.model.SubjectResult;
import com.gradeflow.util.Formatters;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws one A4 semester grade report onto any {@link MarksheetCanvas}.
 *
 * <p>This single class defines what a marksheet looks like. The preview panel,
 * the print job and the PDF exporter all call {@link #render}, so a change here
 * changes all three consistently. The layout uses only values already
 * calculated in the {@link Marksheet} (grades, grade points, SGPA); it never
 * recalculates anything.</p>
 *
 * <p>The layout flows from top to bottom. Long subject names wrap inside their
 * table cell. If a marksheet would run into the signature area (many subjects,
 * long names and long remarks), progressively tighter spacing is used, so every
 * marksheet fits on a single page.</p>
 */
public final class MarksheetLayout {

    /** A4 in points. */
    public static final float PAGE_WIDTH = 595.2756f;
    public static final float PAGE_HEIGHT = 841.8898f;

    /** Title printed in the band below the institution name. */
    public static final String TITLE = "SEMESTER GRADE REPORT";

    static final float MARGIN = 44f;
    static final float CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN;
    private static final float SIGNATURE_BLOCK_HEIGHT = 58f;

    // Restrained print palette.
    static final Color NAVY = new Color(0x0B1B3F);
    static final Color ACCENT = new Color(0x2F5BEA);
    static final Color INK = new Color(0x111827);
    static final Color MUTED = new Color(0x4B5563);
    static final Color SUBTLE = new Color(0x6B7280);
    static final Color RULE = new Color(0xD5DBE5);
    static final Color TINT = new Color(0xEEF2FA);
    static final Color ROW_ALT = new Color(0xF7F9FC);
    static final Color PASS = new Color(0x15803D);
    static final Color PASS_BACKGROUND = new Color(0xECFDF3);
    static final Color PASS_BORDER = new Color(0xA6DDB8);
    static final Color FAIL = new Color(0xB91C1C);
    static final Color FAIL_BACKGROUND = new Color(0xFEF2F2);
    static final Color FAIL_BORDER = new Color(0xF2B8B8);
    static final Color PENDING = new Color(0xA16207);
    static final Color PENDING_BACKGROUND = new Color(0xFFFBEB);
    static final Color PENDING_BORDER = new Color(0xF3D58A);

    private static final String ELLIPSIS = "\u2026";
    private static final String DOT = "   \u00B7   ";
    private static final String TIMES = "\u00D7";

    /** Table columns: S.No, Subject (flexible), Max, Obtained, Credits, Grade, GP, C x GP. */
    private static final String[] COLUMN_TITLES = {"S.No", "Subject", "Max", "Obtained", "Credits", "Grade", "GP",
            "C" + TIMES + "GP"};
    private static final float[] COLUMN_WIDTHS = {32, 0, 38, 52, 44, 42, 32, 46};
    private static final boolean[] CENTERED = {true, false, true, true, true, true, true, true};

    /** Spacing values; tighter sets are used when the normal one would overflow. */
    private static final class Metrics {
        final float rowHeight;
        final float gap;
        final float infoCellHeight;
        final float tileHeight;
        final float bannerHeight;
        final int maxRemarkLines;
        final float tableFont;
        final float nameLineHeight;
        final int maxNameLines;

        Metrics(float rowHeight, float gap, float infoCellHeight, float tileHeight, float bannerHeight,
                int maxRemarkLines, float tableFont, float nameLineHeight, int maxNameLines) {
            this.rowHeight = rowHeight;
            this.gap = gap;
            this.infoCellHeight = infoCellHeight;
            this.tileHeight = tileHeight;
            this.bannerHeight = bannerHeight;
            this.maxRemarkLines = maxRemarkLines;
            this.tableFont = tableFont;
            this.nameLineHeight = nameLineHeight;
            this.maxNameLines = maxNameLines;
        }
    }

    private static final Metrics NORMAL = new Metrics(22, 14, 30, 50, 44, 4, 9.5f, 11.5f, 3);
    private static final Metrics COMPACT = new Metrics(18, 9, 26, 44, 38, 3, 9, 10.5f, 2);
    private static final Metrics TIGHT = new Metrics(15, 6, 24, 40, 34, 2, 8, 9.5f, 2);
    private static final Metrics[] METRICS = {NORMAL, COMPACT, TIGHT};

    /** Draws the complete marksheet page. */
    public void render(Marksheet marksheet, MarksheetCanvas canvas) {
        draw(marksheet, canvas, choose(marksheet, canvas));
    }

    /**
     * Where the flowing content ends when rendered (for tests). Always at or above
     * {@link #signatureTop()} for any marksheet the application can produce.
     */
    float measureContentBottom(Marksheet marksheet, MarksheetCanvas measuringCanvas) {
        return draw(marksheet, new MeasuringCanvas(measuringCanvas), choose(marksheet, measuringCanvas));
    }

    static float signatureTop() {
        return PAGE_HEIGHT - MARGIN - SIGNATURE_BLOCK_HEIGHT;
    }

    private Metrics choose(Marksheet marksheet, MarksheetCanvas canvas) {
        for (Metrics metrics : METRICS) {
            if (draw(marksheet, new MeasuringCanvas(canvas), metrics) <= signatureTop() - 12) {
                return metrics;
            }
        }
        return TIGHT;
    }

    /** Draws everything and returns the y position where the flowing content ended. */
    private float draw(Marksheet sheet, MarksheetCanvas c, Metrics k) {
        c.fillRect(0, 0, PAGE_WIDTH, 6, NAVY);
        c.fillRect(0, 6, PAGE_WIDTH, 1.5f, ACCENT);

        float y = MARGIN + 4;
        float nameSize = fitFontSize(c, sheet.getInstitutionName(), 18, 12);
        drawCentered(c, ellipsize(c, sheet.getInstitutionName(), FontStyle.BOLD, nameSize, CONTENT_WIDTH),
                MARGIN, CONTENT_WIDTH, y + nameSize, FontStyle.BOLD, nameSize, NAVY);
        y += nameSize + 10;
        String subtitle = sheet.getClassName() + DOT + "Academic Year " + sheet.getAcademicYear();
        drawCentered(c, ellipsize(c, subtitle, FontStyle.REGULAR, 10, CONTENT_WIDTH),
                MARGIN, CONTENT_WIDTH, y + 10, FontStyle.REGULAR, 10, MUTED);
        y += 18;
        c.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, RULE, 0.8f);
        y += k.gap * 0.75f;

        float bandHeight = 26;
        c.fillRect(MARGIN, y, CONTENT_WIDTH, bandHeight, TINT);
        drawCentered(c, TITLE, MARGIN, CONTENT_WIDTH, y + 17.5f, FontStyle.BOLD, 12, NAVY);
        y += bandHeight + k.gap;

        y = drawInfoGrid(c, sheet, y, k) + k.gap;

        c.drawText("SUBJECT-WISE GRADES", MARGIN, y + 8, FontStyle.BOLD, 7.5f, SUBTLE);
        y += 13;
        y = drawMarksTable(c, sheet.getResult(), y, k) + k.gap;
        y = drawSummaryTiles(c, sheet.getResult(), y, k) + k.gap;
        y = drawResultBanner(c, sheet.getResult(), y, k) + k.gap;

        Student student = sheet.getStudent();
        if (student.hasRemarks()) {
            y = drawRemarks(c, student.getRemarks(), y, k) + k.gap;
        }
        y = drawGradingScale(c, sheet, y, k);

        drawSignatures(c, sheet);
        drawCentered(c, "Computer-generated grade report" + DOT + "GradeFlow Semester Grade Management System",
                MARGIN, CONTENT_WIDTH, PAGE_HEIGHT - 24, FontStyle.REGULAR, 7, SUBTLE);
        return y;
    }

    private float drawInfoGrid(MarksheetCanvas c, Marksheet sheet, float top, Metrics k) {
        float cellHeight = k.infoCellHeight;
        float half = CONTENT_WIDTH / 2;
        c.strokeRect(MARGIN, top, CONTENT_WIDTH, cellHeight * 3, RULE, 0.8f);
        c.drawLine(MARGIN + half, top, MARGIN + half, top + cellHeight * 3, RULE, 0.8f);
        for (int row = 1; row < 3; row++) {
            c.drawLine(MARGIN, top + cellHeight * row, MARGIN + CONTENT_WIDTH, top + cellHeight * row, RULE, 0.5f);
        }
        Student student = sheet.getStudent();
        String[][] cells = {
                {"ROLL NUMBER", String.valueOf(student.getRollNumber())},
                {"DATE OF BIRTH", Formatters.displayDate(student.getDateOfBirth())},
                {"STUDENT NAME", student.getName()},
                {"DATE OF ISSUE", Formatters.displayDate(sheet.getIssueDate())},
                {"CLASS / SEMESTER", sheet.getClassName()},
                {"ACADEMIC YEAR", sheet.getAcademicYear()},
        };
        for (int i = 0; i < cells.length; i++) {
            float x = MARGIN + (i % 2) * half + 10;
            float cellTop = top + (i / 2) * cellHeight;
            FontStyle valueStyle = i == 2 ? FontStyle.BOLD : FontStyle.REGULAR;
            c.drawText(cells[i][0], x, cellTop + cellHeight * 0.38f, FontStyle.BOLD, 7, SUBTLE);
            c.drawText(ellipsize(c, cells[i][1], valueStyle, 10.5f, half - 20), x, cellTop + cellHeight * 0.8f,
                    valueStyle, 10.5f, INK);
        }
        return top + cellHeight * 3;
    }

    private static float[] columnWidths() {
        float[] widths = COLUMN_WIDTHS.clone();
        float fixed = 0;
        for (float width : widths) {
            fixed += width;
        }
        widths[1] = CONTENT_WIDTH - fixed;
        return widths;
    }

    private float drawMarksTable(MarksheetCanvas c, AcademicResult result, float top, Metrics k) {
        float[] widths = columnWidths();
        float font = k.tableFont;
        float y = top;

        float headerHeight = k.rowHeight;
        c.fillRect(MARGIN, y, CONTENT_WIDTH, headerHeight, NAVY);
        drawUniformRow(c, COLUMN_TITLES, widths, y, headerHeight, FontStyle.BOLD, font - 1, Color.WHITE);
        y += headerHeight;

        List<SubjectResult> rows = result.getSubjectResults();
        for (int i = 0; i < rows.size(); i++) {
            SubjectResult row = rows.get(i);
            List<String> nameLines = wrap(c, row.getSubject().getName(), FontStyle.REGULAR, font, widths[1] - 14,
                    k.maxNameLines);
            float rowHeight = Math.max(k.rowHeight, nameLines.size() * k.nameLineHeight + 8);
            if (i % 2 == 1) {
                c.fillRect(MARGIN, y, CONTENT_WIDTH, rowHeight, ROW_ALT);
            }
            Color valueColor = !row.isEntered() ? PENDING : row.isFailed() ? FAIL : INK;
            drawCell(c, String.valueOf(i + 1), widths, 0, y, rowHeight, FontStyle.REGULAR, font, MUTED);
            float lineTop = y + (rowHeight - nameLines.size() * k.nameLineHeight) / 2;
            for (String line : nameLines) {
                c.drawText(line, MARGIN + widths[0] + 8, lineTop + k.nameLineHeight / 2 + font * 0.35f,
                        FontStyle.REGULAR, font, INK);
                lineTop += k.nameLineHeight;
            }
            drawCell(c, String.valueOf(row.getSubject().getMaxMarks()), widths, 2, y, rowHeight,
                    FontStyle.REGULAR, font, INK);
            drawCell(c, row.isEntered() ? row.getMarksDisplay() : AcademicResult.PENDING, widths, 3, y, rowHeight,
                    FontStyle.BOLD, row.isEntered() ? font : font - 1, valueColor);
            drawCell(c, String.valueOf(row.getCredits()), widths, 4, y, rowHeight, FontStyle.REGULAR, font, INK);
            drawCell(c, row.getGradeDisplay(), widths, 5, y, rowHeight, FontStyle.BOLD, font, valueColor);
            drawCell(c, row.getGradePointDisplay(), widths, 6, y, rowHeight, FontStyle.REGULAR, font, valueColor);
            drawCell(c, row.getWeightedDisplay(), widths, 7, y, rowHeight, FontStyle.REGULAR, font, valueColor);
            y += rowHeight;
            c.drawLine(MARGIN, y, MARGIN + CONTENT_WIDTH, y, RULE, 0.5f);
        }

        float totalHeight = k.rowHeight;
        c.fillRect(MARGIN, y, CONTENT_WIDTH, totalHeight, TINT);
        boolean complete = result.isComplete();
        drawUniformRow(c, new String[]{"", "Total", String.valueOf(result.getMaxTotalMarks()),
                        complete ? String.valueOf(result.getTotalMarks()) : AcademicResult.PENDING,
                        String.valueOf(result.getTotalCredits()), "", "",
                        complete ? String.valueOf(result.getWeightedGradePoints()) : AcademicResult.PENDING},
                widths, y, totalHeight, FontStyle.BOLD, complete ? font : font - 1, INK);
        y += totalHeight;
        c.strokeRect(MARGIN, top, CONTENT_WIDTH, y - top, RULE, 0.8f);
        return y;
    }

    private void drawUniformRow(MarksheetCanvas c, String[] cells, float[] widths, float top,
                                float rowHeight, FontStyle style, float size, Color color) {
        for (int col = 0; col < cells.length; col++) {
            drawCell(c, cells[col], widths, col, top, rowHeight, style, size, color);
        }
    }

    private void drawCell(MarksheetCanvas c, String text, float[] widths, int col,
                          float top, float rowHeight, FontStyle style, float size, Color color) {
        float x = MARGIN;
        for (int i = 0; i < col; i++) {
            x += widths[i];
        }
        float baseline = top + rowHeight / 2 + size * 0.35f;
        String fitted = ellipsize(c, text, style, size, widths[col] - (CENTERED[col] ? 4 : 12));
        if (CENTERED[col]) {
            drawCentered(c, fitted, x, widths[col], baseline, style, size, color);
        } else {
            c.drawText(fitted, x + 8, baseline, style, size, color);
        }
    }

    private float drawSummaryTiles(MarksheetCanvas c, AcademicResult result, float top, Metrics k) {
        float spacing = 8;
        boolean complete = result.isComplete();
        String[][] tiles = {
                {"TOTAL MARKS", complete ? result.getTotalMarks() + " / " + result.getMaxTotalMarks()
                        : AcademicResult.PENDING},
                {"PERCENTAGE", result.getPercentageDisplay()},
                {"TOTAL CREDITS", String.valueOf(result.getTotalCredits())},
                {"WEIGHTED GP", complete ? String.valueOf(result.getWeightedGradePoints()) : AcademicResult.PENDING},
                {"SGPA", result.getSgpaDisplay()},
        };
        float tileWidth = (CONTENT_WIDTH - (tiles.length - 1) * spacing) / tiles.length;
        for (int i = 0; i < tiles.length; i++) {
            float x = MARGIN + i * (tileWidth + spacing);
            boolean sgpaTile = i == tiles.length - 1;
            if (sgpaTile) {
                c.fillRect(x, top, tileWidth, k.tileHeight, TINT);
            }
            c.strokeRect(x, top, tileWidth, k.tileHeight, sgpaTile ? ACCENT : RULE, 0.8f);
            c.drawText(tiles[i][0], x + 9, top + 14, FontStyle.BOLD, 7, sgpaTile ? ACCENT : SUBTLE);
            boolean pending = AcademicResult.PENDING.equals(tiles[i][1]);
            float size = pending ? 12 : 15;
            while (size > 10 && c.textWidth(tiles[i][1], FontStyle.BOLD, size) > tileWidth - 18) {
                size -= 0.5f;
            }
            c.drawText(ellipsize(c, tiles[i][1], FontStyle.BOLD, size, tileWidth - 18), x + 9,
                    top + k.tileHeight - 13, FontStyle.BOLD, size, pending ? PENDING : sgpaTile ? ACCENT : INK);
        }
        return top + k.tileHeight;
    }

    private float drawResultBanner(MarksheetCanvas c, AcademicResult result, float top, Metrics k) {
        Color background;
        Color border;
        Color foreground;
        switch (result.getStatus()) {
            case PASS -> {
                background = PASS_BACKGROUND;
                border = PASS_BORDER;
                foreground = PASS;
            }
            case FAIL -> {
                background = FAIL_BACKGROUND;
                border = FAIL_BORDER;
                foreground = FAIL;
            }
            default -> {
                background = PENDING_BACKGROUND;
                border = PENDING_BORDER;
                foreground = PENDING;
            }
        }
        float height = k.bannerHeight;
        c.fillRect(MARGIN, top, CONTENT_WIDTH, height, background);
        c.strokeRect(MARGIN, top, CONTENT_WIDTH, height, border, 0.8f);
        c.drawText("OVERALL RESULT", MARGIN + 12, top + 14, FontStyle.BOLD, 7, foreground);
        c.drawText(result.getStatus().name(), MARGIN + 12, top + height - 10, FontStyle.BOLD, 14, foreground);
        float divider = MARGIN + 124;
        c.drawLine(divider, top + 8, divider, top + height - 8, border, 0.8f);

        float textX = divider + 12;
        float textWidth = MARGIN + CONTENT_WIDTH - 12 - textX;
        List<String> lines = wrap(c, result.describeOutcome(), FontStyle.REGULAR, 9, textWidth, 2);
        float lineHeight = 11.5f;
        float baseline = top + (height - lines.size() * lineHeight) / 2 + 8.5f;
        for (String line : lines) {
            c.drawText(line, textX, baseline, FontStyle.REGULAR, 9, INK);
            baseline += lineHeight;
        }
        return top + height;
    }

    private float drawRemarks(MarksheetCanvas c, String remarks, float top, Metrics k) {
        c.drawText("REMARKS", MARGIN, top + 8, FontStyle.BOLD, 7.5f, SUBTLE);
        float y = top + 13;
        for (String line : wrap(c, remarks, FontStyle.REGULAR, 10, CONTENT_WIDTH, k.maxRemarkLines)) {
            c.drawText(line, MARGIN, y + 10, FontStyle.REGULAR, 10, INK);
            y += 13.5f;
        }
        return y;
    }

    /** Grading scale, pass rule and SGPA formula, as printed below the result. */
    static String describeRules(Marksheet sheet) {
        GradingPolicy policy = sheet.getGradingPolicy();
        return String.join(DOT, policy.describeScale())
                + ".  A subject is passed with " + Formatters.compactNumber(policy.getMinimumPassPercentage())
                + "% or more; the result is PASS only when every subject is passed.  "
                + "SGPA = Total of (Credits " + TIMES + " Grade Point) \u00F7 Total Credits, to two decimals, "
                + "once every subject has marks.  Percentage = Total Marks \u00F7 Maximum Total " + TIMES + " 100.";
    }

    private float drawGradingScale(MarksheetCanvas c, Marksheet sheet, float top, Metrics k) {
        c.drawText("GRADING SCALE AND SGPA", MARGIN, top + 8, FontStyle.BOLD, 7.5f, SUBTLE);
        float y = top + 13;
        float size = k == NORMAL ? 8.5f : 8;
        for (String line : wrap(c, describeRules(sheet), FontStyle.REGULAR, size, CONTENT_WIDTH, 6)) {
            c.drawText(line, MARGIN, y + 9, FontStyle.REGULAR, size, MUTED);
            y += size + 2.5f;
        }
        return y;
    }

    private void drawSignatures(MarksheetCanvas c, Marksheet sheet) {
        float top = signatureTop();
        float columnWidth = CONTENT_WIDTH / 3;
        String[] labels = {"Class Teacher", "Date of Issue", "Principal"};
        for (int i = 0; i < labels.length; i++) {
            float x = MARGIN + i * columnWidth;
            float lineY = top + 30;
            c.drawLine(x + 18, lineY, x + columnWidth - 18, lineY, MUTED, 0.8f);
            drawCentered(c, labels[i], x, columnWidth, lineY + 13, FontStyle.BOLD, 8.5f, MUTED);
            if (i == 1) {
                drawCentered(c, Formatters.displayDate(sheet.getIssueDate()), x, columnWidth, lineY - 7,
                        FontStyle.REGULAR, 10, INK);
            }
        }
    }

    // ------------------------------------------------------------------ text helpers

    private static void drawCentered(MarksheetCanvas c, String text, float left, float width, float baseline,
                                     FontStyle style, float size, Color color) {
        float textWidth = c.textWidth(text, style, size);
        c.drawText(text, left + (width - textWidth) / 2, baseline, style, size, color);
    }

    private static float fitFontSize(MarksheetCanvas c, String text, float preferred, float minimum) {
        float size = preferred;
        while (size > minimum && c.textWidth(text, FontStyle.BOLD, size) > CONTENT_WIDTH) {
            size -= 0.5f;
        }
        return size;
    }

    /** Shortens text with an ellipsis so it fits {@code maxWidth}. */
    static String ellipsize(MarksheetCanvas c, String text, FontStyle style, float size, float maxWidth) {
        if (c.textWidth(text, style, size) <= maxWidth) {
            return text;
        }
        String trimmed = text;
        while (!trimmed.isEmpty() && c.textWidth(trimmed + ELLIPSIS, style, size) > maxWidth) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed.stripTrailing() + ELLIPSIS;
    }

    /** Word-wraps text to {@code maxWidth}; the last kept line ends with an ellipsis if text was cut. */
    static List<String> wrap(MarksheetCanvas c, String text, FontStyle style, float size, float maxWidth, int maxLines) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\\R")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.trim().split("\\s+")) {
                if (word.isEmpty()) {
                    continue;
                }
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (c.textWidth(candidate, style, size) <= maxWidth) {
                    line.setLength(0);
                    line.append(candidate);
                    continue;
                }
                if (line.length() > 0) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                String rest = word;
                while (rest.length() > 1 && c.textWidth(rest, style, size) > maxWidth) {
                    int cut = rest.length() - 1;
                    while (cut > 1 && c.textWidth(rest.substring(0, cut), style, size) > maxWidth) {
                        cut--;
                    }
                    lines.add(rest.substring(0, cut));
                    rest = rest.substring(cut);
                }
                line.append(rest);
            }
            if (line.length() > 0) {
                lines.add(line.toString());
            }
        }
        if (lines.size() <= maxLines) {
            return lines;
        }
        List<String> kept = new ArrayList<>(lines.subList(0, maxLines));
        String last = kept.get(maxLines - 1);
        while (!last.isEmpty() && c.textWidth(last + ELLIPSIS, style, size) > maxWidth) {
            last = last.substring(0, last.length() - 1);
        }
        kept.set(maxLines - 1, last.stripTrailing() + ELLIPSIS);
        return kept;
    }

    /** Measures text like the real canvas but draws nothing; used to decide between metrics. */
    private static final class MeasuringCanvas implements MarksheetCanvas {
        private final MarksheetCanvas delegate;

        MeasuringCanvas(MarksheetCanvas delegate) {
            this.delegate = delegate;
        }

        @Override
        public float textWidth(String text, FontStyle style, float size) {
            return delegate.textWidth(text, style, size);
        }

        @Override
        public void drawText(String text, float x, float baselineY, FontStyle style, float size, Color color) {
        }

        @Override
        public void fillRect(float x, float y, float width, float height, Color color) {
        }

        @Override
        public void strokeRect(float x, float y, float width, float height, Color color, float lineWidth) {
        }

        @Override
        public void drawLine(float x1, float y1, float x2, float y2, Color color, float lineWidth) {
        }
    }
}
