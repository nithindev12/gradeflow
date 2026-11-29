package com.gradeflow.export;

import com.gradeflow.AppContext;
import com.gradeflow.TestFixtures;
import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.exception.ExportException;
import com.gradeflow.model.Marksheet;
import com.gradeflow.model.Student;
import com.gradeflow.service.ResultCalculator;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static com.gradeflow.TestFixtures.SGPA_NINE;
import static com.gradeflow.TestFixtures.marks;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfExportServiceTest {

    @TempDir
    Path folder;

    private static Marksheet marksheet(Student student) {
        AppSettings settings = AppSettings.defaults();
        return new Marksheet(settings.getInstitutionName(), settings.getClassName(), settings.getAcademicYear(),
                new ResultCalculator().evaluate(student, settings), GradingPolicy.defaults(), LocalDate.of(2026, 6, 15));
    }

    private static String text(Path pdf) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            return new PDFTextStripper().getText(document);
        }
    }

    @Test
    void singleMarksheetIsOneA4PageWithTheCalculatedValues() throws Exception {
        Student satya = new Student(1, "Satya Nadella", LocalDate.of(2005, 8, 19), "Consistent performer.",
                marks(SGPA_NINE));
        Path target = folder.resolve("satya.pdf");
        new PdfExportService(false).export(List.of(marksheet(satya)), target);

        try (PDDocument document = Loader.loadPDF(target.toFile())) {
            assertEquals(1, document.getNumberOfPages());
            PDRectangle size = document.getPage(0).getMediaBox();
            assertEquals(PDRectangle.A4.getWidth(), size.getWidth(), 0.01);
            assertEquals(PDRectangle.A4.getHeight(), size.getHeight(), 0.01);
        }
        String text = text(target).replaceAll("\\s+", " "); // line breaks depend on wrapping
        for (String expected : List.of("M S Ramaiah Institute of Technology", "SEM 3 A", "2026-2027",
                "SEMESTER GRADE REPORT", "Satya Nadella", "Laplace Transforms", "Unix Shell Programming",
                "599 / 700", "85.57%", "189", "9.00", "PASS", "Class Teacher", "Principal",
                "Consistent performer.", "19 Aug 2005", "SGPA = Total of (Credits")) {
            assertTrue(text.contains(expected), "PDF should contain: " + expected + "\n" + text);
        }
    }

    @Test
    void failedSubjectIsShownEvenWithAHighSgpa() throws Exception {
        Student student = new Student(6, "Linus Torvalds", LocalDate.of(2005, 12, 28), "",
                marks(95, 95, 95, 95, 95, 30, 95));
        Path target = folder.resolve("fail.pdf");
        new PdfExportService(false).export(List.of(marksheet(student)), target);
        String text = text(target);
        assertTrue(text.contains("FAIL"));
        assertTrue(text.contains("9.05"));
        assertTrue(text.contains("Universal Human Values."), text);
    }

    @Test
    void incompleteMarksheetSaysPending() throws Exception {
        Student student = new Student(11, "Fei-Fei Li", LocalDate.of(2006, 4, 2), "",
                marks(81, 79, null, 85, 90, null, 88));
        Path target = folder.resolve("pending.pdf");
        new PdfExportService(false).export(List.of(marksheet(student)), target);
        String text = text(target);
        assertTrue(text.contains("INCOMPLETE"));
        assertTrue(text.contains("Pending"));
        assertTrue(text.lines().noneMatch("PASS"::equals), "no PASS result line");
    }

    @Test
    void exportAllWritesOnePagePerStudent() throws Exception {
        AppContext context = TestFixtures.openContext(folder.resolve("data"));
        context.getSampleDataService().loadSampleData(false);
        Path target = folder.resolve("all.pdf");
        context.getPdfExportService().export(context.getMarksheetService().createAllMarksheets(), target);
        try (PDDocument document = Loader.loadPDF(target.toFile())) {
            assertEquals(15, document.getNumberOfPages());
        }
        String text = text(target);
        assertTrue(text.contains("Jensen Huang") && text.contains("10.00"));
        assertTrue(text.contains("Demis Hassabis") && text.contains("INCOMPLETE"));
    }

    @Test
    void charactersMissingFromTheBuiltInFontDoNotBreakTheExport() throws Exception {
        Student student = new Student(1, "\u015Ar\u012Bniv\u0101s \u674E\u660E", LocalDate.of(2008, 1, 1), "Remarks with \u2713 tick",
                marks(70, 70, 70, 70, 70, 70, 70));
        Path target = folder.resolve("unicode.pdf");
        new PdfExportService(false).export(List.of(marksheet(student)), target);
        assertTrue(Files.size(target) > 0);
    }

    @Test
    void emptyExportAndUnwritableDestinationsAreReported() throws Exception {
        PdfExportService pdf = new PdfExportService(false);
        assertThrows(ExportException.class, () -> pdf.export(List.of(), folder.resolve("empty.pdf")));

        Path blocker = folder.resolve("file-not-folder");
        Files.writeString(blocker, "x");
        Student student = new Student(1, "Asha Rao", LocalDate.of(2008, 1, 1), "", marks(70, 70, 70, 70, 70, 70, 70));
        assertThrows(ExportException.class, () -> pdf.export(List.of(marksheet(student)), blocker.resolve("out.pdf")));
        assertFalse(Files.exists(blocker.resolve("out.pdf")));
    }
}
