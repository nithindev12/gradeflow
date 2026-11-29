package com.gradeflow.export;

import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.ExportException;
import com.gradeflow.model.ResultsReport;
import com.gradeflow.model.Student;
import com.gradeflow.model.StudentResult;
import com.gradeflow.AppContext;
import com.gradeflow.TestFixtures;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.model.Marksheet;
import com.gradeflow.model.Subject;
import com.gradeflow.service.ResultCalculator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.gradeflow.TestFixtures.marks;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvExportServiceTest {

    private final CsvExportService csv = new CsvExportService();
    private final AppSettings settings = AppSettings.defaults();

    /** Two subjects keep the expected lines readable. */
    private final AppSettings twoSubjects = new AppSettings("Institute", "SEM 3 A", "2026-2027", List.of(
            new Subject("data-structures", "Data Structures + Data Structures Lab", 4, 100),
            new Subject("universal-human-values", "Universal Human Values", 2, 100)), GradingPolicy.defaults());

    private ResultsReport report(AppSettings config, Student... students) {
        ResultCalculator calculator = new ResultCalculator();
        List<StudentResult> results = java.util.Arrays.stream(students).map(s -> calculator.evaluate(s, config)).toList();
        return new ResultsReport(config.getInstitutionName(), config.getClassName(), config.getAcademicYear(),
                config.getSubjects(), results, LocalDate.of(2026, 6, 15));
    }

    private ResultsReport report(Student... students) {
        return report(settings, students);
    }

    @Test
    void escapesCommasQuotesAndLineBreaks() {
        assertEquals("plain", CsvExportService.escape("plain"));
        assertEquals("\"Sharma, Aarav\"", CsvExportService.escape("Sharma, Aarav"));
        assertEquals("\"Called \"\"Ace\"\"\"", CsvExportService.escape("Called \"Ace\""));
        assertEquals("\"line one\nline two\"", CsvExportService.escape("line one\nline two"));
        assertEquals("\"carriage\rreturn\"", CsvExportService.escape("carriage\rreturn"));
        assertEquals("\" padded \"", CsvExportService.escape(" padded "));
        assertEquals("", CsvExportService.escape(null));
    }

    @Test
    void protectsSpreadsheetsFromFormulaInjection() {
        assertEquals("'=HYPERLINK(\"x\")", CsvExportService.protectText("=HYPERLINK(\"x\")"));
        assertEquals("'+1", CsvExportService.protectText("+1"));
        assertEquals("Normal remark", CsvExportService.protectText("Normal remark"));
    }

    @Test
    void writesGradesGradePointsSgpaAndPendingValues() {
        Student diya = new Student(2, "Diya Nair", LocalDate.of(2006, 7, 2), "Excellent, \"analytical\"\nthinker",
                Map.of("data-structures", 84, "universal-human-values", 95));
        Student rohan = new Student(3, "Rohan Iyer", LocalDate.of(2005, 11, 21), "",
                Map.of("data-structures", 98, "universal-human-values", 30));
        Student feiFei = new Student(4, "Fei-Fei Li", LocalDate.of(2006, 1, 1), "", Map.of("data-structures", 81));
        String text = csv.toCsv(report(twoSubjects, diya, rohan, feiFei));

        assertTrue(text.startsWith("\uFEFF"), "UTF-8 byte-order mark for Excel");
        String[] lines = text.substring(1).split("\r\n", -1);
        assertEquals("Roll Number,Name,Date of Birth,"
                + "Data Structures + Data Structures Lab Marks (/100),Data Structures + Data Structures Lab Grade,"
                + "Data Structures + Data Structures Lab Grade Point (4 cr),"
                + "Universal Human Values Marks (/100),Universal Human Values Grade,"
                + "Universal Human Values Grade Point (2 cr),"
                + "Subjects Completed,Total Marks,Maximum Total,Percentage,Total Credits,Weighted Grade Points,SGPA,"
                + "Result,Failed Subjects,Pending Subjects,Remarks", lines[0]);
        // (9*4 + 10*2) / 6 = 56 / 6 = 9.33
        assertEquals("2,Diya Nair,2006-07-02,84,A+,9,95,O,10,2 of 2,179,200,89.50,6,56,9.33,PASS,,,"
                + "\"Excellent, \"\"analytical\"\"\nthinker\"", lines[1]);
        // a high grade elsewhere does not hide the F: (10*4 + 0*2) / 6 = 6.67, FAIL
        assertEquals("3,Rohan Iyer,2005-11-21,98,O,10,30,F,0,2 of 2,128,200,64.00,6,40,6.67,FAIL,"
                + "Universal Human Values,,", lines[2]);
        // a missing mark is blank (never 0), and nothing is calculated from part of the semester
        assertEquals("4,Fei-Fei Li,2006-01-01,81,A+,9,,,,1 of 2,Pending,200,Pending,6,Pending,Pending,INCOMPLETE,,"
                + "Universal Human Values,", lines[3]);
        assertEquals("", lines[4], "file ends with a line break");
        assertEquals(5, lines.length);
    }

    @Test
    void userTextInHeadersAndGradesIsProtectedToo() {
        AppSettings risky = new AppSettings("Institute", "SEM 3 A", "2026-2027",
                List.of(new Subject("formula", "=SUM(A1)", 3, 100)), GradingPolicy.defaults());
        String header = csv.toCsv(report(risky)).substring(1).split("\r\n")[0];
        assertTrue(header.contains("'=SUM(A1) Marks (/100)"), header);
    }

    @Test
    void sgpaColumnMatchesTheMarksheetForEveryStudent(@TempDir Path dataFolder) throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getSampleDataService().loadSampleData(false);
        ResultsReport report = context.getMarksheetService().createResultsReport();
        String[] lines = context.getCsvExportService().toCsv(report).substring(1).split("\r\n");
        List<String> header = List.of(lines[0].split(","));
        int sgpaColumn = header.indexOf("SGPA");
        int resultColumn = header.indexOf("Result");
        for (int i = 1; i < lines.length; i++) {
            String[] fields = lines[i].split(",", -1);
            int roll = Integer.parseInt(fields[0]);
            Marksheet marksheet = context.getMarksheetService().createMarksheet(roll);
            assertEquals(marksheet.getResult().getSgpaDisplay(), fields[sgpaColumn], "roll " + roll);
            assertEquals(marksheet.getResult().getStatus().name(), fields[resultColumn], "roll " + roll);
        }
        assertEquals(16, lines.length, "header plus 15 students");
    }

    @Test
    void exportsAUtf8FileThatRoundTripsNonEnglishNames(@TempDir Path folder) throws Exception {
        Student zoe = new Student(1, "Zo\u00EB \u015Ar\u012Bniv\u0101s", LocalDate.of(2006, 1, 1), "",
                marks(70, 70, 70, 70, 70, 70, 70));
        Path target = folder.resolve("results.csv");
        csv.export(report(zoe), target);
        String content = Files.readString(target, StandardCharsets.UTF_8);
        assertTrue(content.contains("Zo\u00EB \u015Ar\u012Bniv\u0101s"));
        try (var files = Files.list(folder)) {
            assertEquals(1, files.count(), "no temporary files left behind");
        }
    }

    @Test
    void emptyClassStillProducesAHeader() {
        String text = csv.toCsv(report());
        assertEquals(1, text.substring(1).split("\r\n").length);
    }

    @Test
    void failureIsReportedAsExportException(@TempDir Path folder) throws Exception {
        Path blocker = folder.resolve("file-not-folder");
        Files.writeString(blocker, "x");
        ExportException error = assertThrows(ExportException.class,
                () -> csv.export(report(), blocker.resolve("results.csv")));
        assertFalse(error.getMessage().isBlank());
    }
}
