package com.gradeflow;

import com.gradeflow.model.Marksheet;
import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.Student;
import com.gradeflow.model.StudentResult;
import com.gradeflow.repository.JsonSettingsRepositoryTestAccess;
import com.gradeflow.service.ClassStatistics;
import com.gradeflow.service.RankedResult;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.gradeflow.TestFixtures.SGPA_NINE;
import static com.gradeflow.TestFixtures.all;
import static com.gradeflow.TestFixtures.input;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** End-to-end use of the real services on a temporary data folder, as the application wires them. */
class SemesterWorkflowTest {

    @TempDir
    Path dataFolder;

    @Test
    void createEditSearchRankDeleteAndRestart() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getStudentService().addStudent(input("Satya Nadella", SGPA_NINE));
        context.getStudentService().addStudent(input("Lisa Su", all(95)));
        Student partial = context.getStudentService().addStudent(input("Fei-Fei Li", 81, 79, null, 85, 90, null, 88));

        assertEquals(ResultStatus.INCOMPLETE, context.getMarksheetService().findResult(3).orElseThrow().getStatus());
        assertEquals(List.of(3), context.getStudentService().search("fei").stream().map(Student::getRollNumber).toList());

        // Ranking: complete records only, highest SGPA first.
        ClassStatistics before = stats(context);
        assertEquals(List.of(2, 1), before.getLeaderboard().stream().map(r -> r.result().getRollNumber()).toList());
        assertEquals(1, before.getIncompleteCount());

        // Completing the record ranks it.
        context.getStudentService().updateStudent(partial.getRollNumber(), input("Fei-Fei Li", 81, 79, 72, 85, 90, 91, 88));
        ClassStatistics after = stats(context);
        assertEquals(0, after.getIncompleteCount());
        assertEquals(3, after.getLeaderboard().size());
        RankedResult fei = after.getLeaderboard().stream().filter(r -> r.result().getRollNumber() == 3).findFirst()
                .orElseThrow();
        // 9*3 + 8*3 + 8*4 + 9*4 + 10*4 + 10*2 + 9*1 = 188 -> 188 / 21 = 8.95
        assertEquals("8.95", fei.sgpa().format());

        context.getStudentService().deleteStudent(2);
        AppContext restarted = TestFixtures.openContext(dataFolder);
        assertEquals(2, restarted.getStudentService().count());
        assertEquals("9.00", restarted.getMarksheetService().findResult(1).orElseThrow().getResult().getSgpaDisplay());
        assertEquals(4, restarted.getStudentService().peekNextRollNumber(), "deleted roll numbers are not reused");
    }

    @Test
    void marksheetCsvAndPdfAgreeWithTheDashboard() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getSampleDataService().loadSampleData(false);
        ClassStatistics stats = stats(context);
        StudentResult top = stats.getHighestSgpa().get(0);

        Marksheet marksheet = context.getMarksheetService().createMarksheet(top.getRollNumber());
        assertEquals(stats.getHighestSgpaValue().orElseThrow().format(), marksheet.getResult().getSgpaDisplay());

        String csv = context.getCsvExportService().toCsv(context.getMarksheetService().createResultsReport());
        assertTrue(csv.contains(top.getName() + ","), "CSV lists the top student");

        Path pdf = dataFolder.resolve("exports").resolve("all.pdf");
        context.getPdfExportService().export(context.getMarksheetService().createAllMarksheets(), pdf);
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            assertEquals(stats.getTotalStudents(), document.getNumberOfPages());
        }
    }

    @Test
    void settingsChangesNeverRemoveStudentRecords() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getSampleDataService().loadSampleData(false);
        byte[] before = Files.readAllBytes(dataFolder.resolve("students.json"));
        context.getSettingsService().updateSettings(new com.gradeflow.config.AppSettings("Another Institute",
                "SEM 4 B", "2027-2028", com.gradeflow.config.AppSettings.defaultSubjects().subList(0, 3),
                com.gradeflow.config.GradingPolicy.defaults()));
        context.getSettingsService().updateSettings(com.gradeflow.config.AppSettings.defaults());
        assertEquals(15, context.getStudentService().count());
        assertArrayEquals(before, Files.readAllBytes(dataFolder.resolve("students.json")),
                "changing settings does not rewrite student records");
    }

    @Test
    void upgradingFromTheSchoolVersionKeepsEveryRecord() throws Exception {
        Files.createDirectories(dataFolder);
        Files.writeString(dataFolder.resolve("settings.json"), JsonSettingsRepositoryTestAccess.VERSION_1_FILE);
        TestFixtures.seedStudents(dataFolder,
                new Student(1, "Aarav Sharma", LocalDate.of(2008, 3, 14), "", Map.of("physics", 95, "english", 91)),
                new Student(2, "Diya Nair", LocalDate.of(2008, 7, 2), "", Map.of("physics", 90, "english", 90)));
        byte[] studentsBefore = Files.readAllBytes(dataFolder.resolve("students.json"));

        AppContext context = TestFixtures.openContext(dataFolder);
        assertEquals(com.gradeflow.config.AppSettings.defaults(), context.getSettingsService().getSettings());
        assertEquals(2, context.getStudentService().count());
        assertEquals(2, context.getStudentService().countRecordsFromEarlierSubjectList());
        StudentResult aarav = context.getMarksheetService().findResult(1).orElseThrow();
        assertEquals(ResultStatus.INCOMPLETE, aarav.getStatus(), "old marks do not count as new subjects");
        assertEquals("Pending", aarav.getResult().getSgpaDisplay());
        assertEquals(95, context.getStudentService().getStudent(1).getMark("physics").getAsInt(), "old marks kept");
        assertArrayEquals(studentsBefore, Files.readAllBytes(dataFolder.resolve("students.json")));
        try (var backups = Files.list(dataFolder.resolve("backups"))) {
            assertTrue(backups.anyMatch(p -> p.getFileName().toString().contains("before-upgrade")));
        }
    }

    private static ClassStatistics stats(AppContext context) {
        return context.getStatisticsService().compute(context.getMarksheetService().getAllResults(),
                context.getSettingsService().getSettings());
    }
}
