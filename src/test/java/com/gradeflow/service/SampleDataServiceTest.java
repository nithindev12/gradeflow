package com.gradeflow.service;

import com.gradeflow.AppContext;
import com.gradeflow.TestFixtures;
import com.gradeflow.model.Student;
import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.StudentResult;
import com.gradeflow.model.Subject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.gradeflow.TestFixtures.input;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SampleDataServiceTest {

    private static final List<String> EXPECTED_NAMES = List.of("Satya Nadella", "Sundar Pichai", "Jensen Huang",
            "Lisa Su", "Tim Cook", "Linus Torvalds", "Grace Hopper", "Ada Lovelace", "Steve Wozniak",
            "Margaret Hamilton", "Fei-Fei Li", "Demis Hassabis", "Mark Zuckerberg", "Sam Altman", "Radia Perlman");

    @TempDir
    Path dataFolder;

    @Test
    void aFreshInstallStartsEmptyUntilSampleDataIsRequested() throws Exception {
        assertEquals(0, TestFixtures.openContext(dataFolder).getStudentService().count());
        assertEquals(0, TestFixtures.openContext(dataFolder).getStudentService().count(), "restarting adds nothing");
    }

    @Test
    void loadsTheFifteenFictionalSampleRecords() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        List<Student> loaded = context.getSampleDataService().loadSampleData(false);
        assertEquals(EXPECTED_NAMES, loaded.stream().map(Student::getName).toList());
        assertEquals(15, context.getStudentService().count());
        assertEquals(15, loaded.stream().map(Student::getRollNumber).distinct().count(), "unique roll numbers");
        for (Student student : loaded) {
            assertEquals(SampleDataService.SAMPLE_REMARK, student.getRemarks(), "clearly marked as sample data");
            assertTrue(student.getDateOfBirth().getYear() >= 2004 && student.getDateOfBirth().getYear() <= 2007,
                    student.getName() + " " + student.getDateOfBirth());
        }
        assertEquals(15, TestFixtures.openContext(dataFolder).getStudentService().count(), "saved like any record");
    }

    @Test
    void sampleResultsAreVariedAndIncludeIncompleteRecords() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getSampleDataService().loadSampleData(false);
        List<StudentResult> results = context.getMarksheetService().getAllResults();
        Map<ResultStatus, Long> byStatus = results.stream()
                .collect(Collectors.groupingBy(StudentResult::getStatus, Collectors.counting()));
        assertEquals(11L, byStatus.get(ResultStatus.PASS));
        assertEquals(2L, byStatus.get(ResultStatus.FAIL));
        assertEquals(2L, byStatus.get(ResultStatus.INCOMPLETE));
        assertTrue(results.stream().map(r -> r.getResult().getSgpaDisplay()).distinct().count() >= 10, "varied SGPAs");

        StudentResult satya = results.get(0);
        assertEquals("Satya Nadella", satya.getName());
        assertEquals("9.00", satya.getResult().getSgpaDisplay());
        StudentResult feiFei = results.stream().filter(r -> r.getName().equals("Fei-Fei Li")).findFirst().orElseThrow();
        assertEquals("5 of 7", feiFei.getResult().getCompletionDisplay());
        assertEquals("Pending", feiFei.getResult().getSgpaDisplay());
    }

    @Test
    void sampleMarksFitOtherSubjectConfigurations() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        AppSettings custom = new AppSettings("Institute", "SEM 3 A", "2026-2027", List.of(
                new Subject("theory", "Theory", 4, 100), new Subject("lab", "Lab", 2, 50)),
                GradingPolicy.defaults());
        context.getSettingsService().updateSettings(custom);
        context.getSampleDataService().loadSampleData(false);
        for (Student student : context.getStudentService().getAllStudents()) {
            student.getMark("lab").ifPresent(mark -> assertTrue(mark >= 0 && mark <= 50, student.getName() + ": " + mark));
        }
        assertEquals(15, context.getStudentService().count());
    }

    @Test
    void neverMixesDemoDataIntoRealRecordsSilently() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        Student real = context.getStudentService().addStudent(input("Real Student", 70, 70, 70, 70, 70, 70, 70));
        assertThrows(IllegalStateException.class, () -> context.getSampleDataService().loadSampleData(false));
        assertEquals(List.of(real), context.getStudentService().getAllStudents());
    }

    @Test
    void replacingRealRecordsBacksThemUpFirstAndDoesNotReuseRollNumbers() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getStudentService().addStudent(input("Real Student", 70, 70, 70, 70, 70, 70, 70));
        List<Student> loaded = context.getSampleDataService().loadSampleData(true);
        assertEquals(15, context.getStudentService().count());
        assertEquals(2, loaded.get(0).getRollNumber(), "roll 1 belonged to the replaced student");
        try (var backups = Files.list(dataFolder.resolve("backups"))) {
            assertTrue(backups.anyMatch(p -> p.getFileName().toString().startsWith("students-before-sample")));
        }
    }
}
