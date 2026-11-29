package com.gradeflow.export;

import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.model.Marksheet;
import com.gradeflow.model.Student;
import com.gradeflow.model.Subject;
import com.gradeflow.service.ResultCalculator;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.gradeflow.TestFixtures.SGPA_NINE;
import static com.gradeflow.TestFixtures.marks;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shared layout: what a semester grade report shows, and that it always fits on one page. */
class MarksheetLayoutTest {

    private final MarksheetLayout layout = new MarksheetLayout();

    private static MarksheetCanvas measuringCanvas() {
        Graphics2D g = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB).createGraphics();
        return new Graphics2DCanvas(g);
    }

    /** Records every piece of text drawn, measuring with a real font. */
    private static final class RecordingCanvas implements MarksheetCanvas {
        final MarksheetCanvas measure = measuringCanvas();
        final List<String> texts = new ArrayList<>();
        float maxTextRight;

        @Override
        public float textWidth(String text, FontStyle style, float size) {
            return measure.textWidth(text, style, size);
        }

        @Override
        public void drawText(String text, float x, float baselineY, FontStyle style, float size, Color color) {
            texts.add(text);
            maxTextRight = Math.max(maxTextRight, x + textWidth(text, style, size));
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

    private static Marksheet marksheet(AppSettings settings, Student student) {
        return new Marksheet(settings.getInstitutionName(), settings.getClassName(), settings.getAcademicYear(),
                new ResultCalculator().evaluate(student, settings), settings.getGradingPolicy(), LocalDate.of(2026, 6, 15));
    }

    private RecordingCanvas render(AppSettings settings, Student student) {
        RecordingCanvas canvas = new RecordingCanvas();
        layout.render(marksheet(settings, student), canvas);
        return canvas;
    }

    @Test
    void showsTheSemesterReportTableAndSummary() {
        AppSettings settings = AppSettings.defaults();
        RecordingCanvas canvas = render(settings, new Student(1, "Satya Nadella", LocalDate.of(2005, 8, 19), "",
                marks(SGPA_NINE)));
        List<String> texts = canvas.texts;
        assertTrue(texts.contains("M S Ramaiah Institute of Technology"), texts.toString());
        assertTrue(texts.contains("SEMESTER GRADE REPORT"));
        for (String column : List.of("S.No", "Subject", "Max", "Obtained", "Credits", "Grade", "GP", "C\u00D7GP")) {
            assertTrue(texts.contains(column), "column " + column);
        }
        for (String label : List.of("TOTAL MARKS", "PERCENTAGE", "TOTAL CREDITS", "WEIGHTED GP", "SGPA")) {
            assertTrue(texts.contains(label), "summary " + label);
        }
        assertTrue(texts.contains("599 / 700"));
        assertTrue(texts.contains("85.57%"));
        assertTrue(texts.contains("21"));
        assertTrue(texts.contains("189"));
        assertTrue(texts.contains("9.00"));
        assertTrue(texts.contains("PASS"));
        assertTrue(texts.contains("36"), "C\u00D7GP of OOP: 4 credits \u00D7 9");
        assertFalse(texts.contains("Pending"));
        assertTrue(canvas.maxTextRight <= MarksheetLayout.PAGE_WIDTH - MarksheetLayout.MARGIN + 0.5f,
                "no text runs into the right margin: " + canvas.maxTextRight);
    }

    @Test
    void longSubjectNamesWrapInsteadOfBeingCut() {
        RecordingCanvas canvas = render(AppSettings.defaults(), new Student(1, "Satya Nadella",
                LocalDate.of(2005, 8, 19), "", marks(SGPA_NINE)));
        String joined = String.join(" ", canvas.texts);
        assertTrue(joined.contains("Object Oriented Programming"), joined);
        assertTrue(joined.contains("Programming Lab"), "the end of the long name is printed too");
        assertFalse(canvas.texts.stream().anyMatch(t -> t.startsWith("Object Oriented") && t.endsWith("\u2026")),
                "the default subject names are never shortened with an ellipsis");
    }

    @Test
    void incompleteRecordsShowPendingInsteadOfFigures() {
        RecordingCanvas canvas = render(AppSettings.defaults(), new Student(11, "Fei-Fei Li", LocalDate.of(2006, 4, 2),
                "", marks(81, 79, null, 85, 90, null, 88)));
        List<String> texts = canvas.texts;
        assertTrue(texts.contains("INCOMPLETE"));
        assertTrue(texts.stream().filter("Pending"::equals).count() >= 6,
                "two subject rows, totals and SGPA read Pending: " + texts);
        assertFalse(texts.contains("PASS"));
        assertTrue(texts.stream().anyMatch(t -> t.contains("Marks pending")), texts.toString());
    }

    @Test
    void failedSubjectIsShownEvenWithAHighSgpa() {
        RecordingCanvas canvas = render(AppSettings.defaults(), new Student(6, "Linus Torvalds",
                LocalDate.of(2005, 12, 28), "", marks(95, 95, 95, 95, 95, 30, 95)));
        assertTrue(canvas.texts.contains("FAIL"));
        assertTrue(canvas.texts.contains("9.05"));
        assertTrue(canvas.texts.contains("F"));
    }

    @Test
    void printsTheScaleAndTheSgpaFormula() {
        Marksheet sheet = marksheet(AppSettings.defaults(), new Student(1, "Satya Nadella", LocalDate.of(2005, 8, 19),
                "", marks(SGPA_NINE)));
        String rules = MarksheetLayout.describeRules(sheet);
        assertTrue(rules.contains("O: 90\u2013100% (10 points)"), rules);
        assertTrue(rules.contains("F: below 40% (0 points)"), rules);
        assertTrue(rules.contains("SGPA = Total of (Credits \u00D7 Grade Point) \u00F7 Total Credits"), rules);
    }

    @Test
    void defaultMarksheetFitsAboveTheSignatures() {
        Student student = new Student(1, "Satya Nadella", LocalDate.of(2005, 8, 19), "Consistent performer.",
                marks(SGPA_NINE));
        float bottom = layout.measureContentBottom(marksheet(AppSettings.defaults(), student), measuringCanvas());
        assertTrue(bottom < MarksheetLayout.signatureTop() - 12, "content ends at " + bottom);
    }

    @Test
    void largestPossibleMarksheetStillFitsOnOnePage() {
        List<Subject> subjects = new ArrayList<>();
        Map<String, Integer> marks = new LinkedHashMap<>();
        for (int i = 1; i <= AppSettings.MAX_SUBJECTS; i++) {
            String name = ("Very Long Combined Theory And Laboratory Course Name Number " + i
                    + " With Extra Words To Wrap").substring(0, Subject.MAX_NAME_LENGTH - 3) + " " + String.format("%02d", i);
            subjects.add(new Subject("subject-" + i, name, 20, 1000));
            marks.put("subject-" + i, 500 + i * 37);
        }
        AppSettings settings = new AppSettings("A Very Long Institution Name For Testing Wrapping And Shrinking Of Titles",
                "SEM 3 A", "2026-2027", subjects, GradingPolicy.defaults());
        Student student = new Student(1, "An Exceptionally Long Student Name That Goes On And On For Testing",
                LocalDate.of(2006, 3, 14), "Remark ".repeat(42).trim(), marks);
        float bottom = layout.measureContentBottom(marksheet(settings, student), measuringCanvas());
        assertTrue(bottom <= MarksheetLayout.signatureTop() - 12, "content ends at " + bottom);
    }

    @Test
    void titleIsSemesterGradeReport() {
        assertEquals("SEMESTER GRADE REPORT", MarksheetLayout.TITLE);
    }
}
