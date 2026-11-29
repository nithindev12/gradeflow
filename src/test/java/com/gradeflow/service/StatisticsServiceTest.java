package com.gradeflow.service;

import com.gradeflow.AppContext;
import com.gradeflow.TestFixtures;
import com.gradeflow.config.AppSettings;
import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.Sgpa;
import com.gradeflow.model.Student;
import com.gradeflow.model.StudentResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.gradeflow.TestFixtures.SGPA_NINE;
import static com.gradeflow.TestFixtures.all;
import static com.gradeflow.TestFixtures.student;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatisticsServiceTest {

    private final StatisticsService statistics = new StatisticsService();
    private final ResultCalculator calculator = new ResultCalculator();
    private final AppSettings settings = AppSettings.defaults();

    private List<StudentResult> results(Student... students) {
        List<StudentResult> results = new ArrayList<>();
        for (Student student : students) {
            results.add(calculator.evaluate(student, settings));
        }
        return results;
    }

    private static String rounded(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    @Test
    void emptyClassHasNoMisleadingFigures() {
        ClassStatistics stats = statistics.compute(List.of(), settings);
        assertTrue(stats.isEmpty());
        assertEquals(0, stats.getTotalStudents());
        assertEquals(21, stats.getTotalCredits());
        assertTrue(stats.getClassAverageSgpa().isEmpty());
        assertTrue(stats.getClassAveragePercentage().isEmpty());
        assertTrue(stats.getHighestSgpa().isEmpty());
        assertTrue(stats.getLowestSgpa().isEmpty());
        assertTrue(stats.getLeaderboard().isEmpty());
        assertEquals(0.0, stats.getPassPercentageOfComplete());
        assertTrue(stats.getGradeDistribution().values().stream().allMatch(count -> count == 0));
    }

    @Test
    void averagesAndExtremesUseCompleteRecordsOnly() {
        ClassStatistics stats = statistics.compute(results(
                student(1, "Complete Nine", SGPA_NINE),            // 9.00, 85.57%
                student(2, "Complete Four", all(40)),              // 4.00, 40.00%
                student(3, "Pending One", 100, 100, 100, 100, 100, 100, null)), settings);
        assertEquals(3, stats.getTotalStudents());
        assertEquals(2, stats.getCompleteCount());
        assertEquals(1, stats.getIncompleteCount());
        assertEquals("6.50", rounded(stats.getClassAverageSgpa().orElseThrow()), "mean of 9.00 and 4.00");
        assertEquals(62.79, stats.getClassAveragePercentage().getAsDouble(), 0.005);
        assertEquals("Complete Nine", stats.getHighestSgpa().get(0).getName());
        assertEquals("Complete Four", stats.getLowestSgpa().get(0).getName());
        assertEquals(new Sgpa(189, 21), stats.getHighestSgpaValue().orElseThrow());
        assertEquals(List.of(3), stats.getPendingResults().stream().map(StudentResult::getRollNumber).toList());
    }

    @Test
    void resultDistributionKeepsIncompleteSeparateFromFail() {
        ClassStatistics stats = statistics.compute(results(
                student(1, "Passes", SGPA_NINE),
                student(2, "Fails", 95, 95, 95, 95, 95, 30, 95),
                student(3, "Incomplete", 95, 95, null)), settings);
        Map<ResultStatus, Integer> distribution = stats.getResultDistribution();
        assertEquals(1, distribution.get(ResultStatus.PASS));
        assertEquals(1, distribution.get(ResultStatus.FAIL));
        assertEquals(1, distribution.get(ResultStatus.INCOMPLETE));
        assertEquals(50.0, stats.getPassPercentageOfComplete(), 1e-9);
    }

    @Test
    void leaderboardUsesCompetitionRankingOnTheExactSgpa() {
        ClassStatistics stats = statistics.compute(results(
                student(1, "Third", all(80)),                 // 9.00 exactly
                student(2, "Tied First B", all(95)),          // 10.00
                student(3, "Tied First A", all(90)),          // 10.00
                student(4, "Fourth", SGPA_NINE),              // 9.00 exactly: ties with roll 1
                student(5, "Pending", all(99)[0], null)), settings);
        List<RankedResult> board = stats.getLeaderboard();
        assertEquals(List.of(2, 3, 1, 4), board.stream().map(r -> r.result().getRollNumber()).toList(),
                "equal SGPAs are listed by roll number");
        assertEquals(List.of(1, 1, 3, 3), board.stream().map(RankedResult::rank).toList());
        assertFalse(board.stream().anyMatch(r -> r.result().getRollNumber() == 5), "incomplete records are not ranked");
        assertEquals(1, stats.getPendingResults().size());
    }

    @Test
    void topRankedIncludesTiesAtTheCutOff() {
        ClassStatistics stats = statistics.compute(results(
                student(1, "A", all(95)), student(2, "B", all(85)), student(3, "C", all(85)),
                student(4, "D", all(75))), settings);
        assertEquals(List.of(1, 2, 3), stats.getTopRanked(2).stream().map(r -> r.result().getRollNumber()).toList());
    }

    @Test
    void gradeDistributionCountsEveryEnteredSubjectGrade() {
        ClassStatistics stats = statistics.compute(results(
                student(1, "Nine", SGPA_NINE),                // O x3, A+ x2, A x2
                student(2, "Partial", 39, 40, null)), settings); // F, Pass
        Map<String, Integer> grades = stats.getGradeDistribution();
        assertEquals(List.of("O", "A+", "A", "B+", "B", "C", "D", "Pass", "F"), List.copyOf(grades.keySet()));
        assertEquals(3, grades.get("O"));
        assertEquals(2, grades.get("A+"));
        assertEquals(2, grades.get("A"));
        assertEquals(1, grades.get("Pass"));
        assertEquals(1, grades.get("F"));
        assertEquals(9, grades.values().stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void sgpaDistributionUsesTheDisplayedValue() {
        ClassStatistics stats = statistics.compute(results(
                student(1, "Ten", all(95)), student(2, "Nine", SGPA_NINE),
                student(3, "Four", all(40)), student(4, "Pending", 50, null)), settings);
        Map<String, Integer> bands = new java.util.LinkedHashMap<>();
        stats.getSgpaDistribution().forEach(band -> bands.put(band.label(), band.count()));
        assertEquals(List.of("Below 5.00", "5.00\u20135.99", "6.00\u20136.99", "7.00\u20137.99", "8.00\u20138.99",
                "9.00\u201310.00"), List.copyOf(bands.keySet()));
        assertEquals(2, bands.get("9.00\u201310.00"));
        assertEquals(1, bands.get("Below 5.00"));
        assertEquals(3, bands.values().stream().mapToInt(Integer::intValue).sum(), "pending records are not banded");
        // 188.9/21 would be 8.995...; a value displayed as 9.00 must be counted in the 9-10 band
        assertEquals("9.00\u201310.00", StatisticsService.sgpaBandOf(new Sgpa(17995, 2000)));
        assertEquals("8.00\u20138.99", StatisticsService.sgpaBandOf(new Sgpa(17989, 2000)));
    }

    @Test
    void subjectStatisticsCoverAverageExtremesPassFailAndPending() {
        ClassStatistics stats = statistics.compute(results(
                student(1, "Grace", 90, 60, 70),
                student(2, "Ada", 90, 35, null),
                student(3, "Linus", 60, 80, 50)), settings);
        SubjectStatistic laplace = stats.getSubjectStatistics().get(0);
        assertEquals("Laplace Transforms", laplace.subject().getName());
        assertEquals(3, laplace.studentsWithMarks());
        assertEquals(80.0, laplace.averageMarks().getAsDouble(), 1e-9);
        assertEquals(90, laplace.highestMarks().getAsInt());
        assertEquals(60, laplace.lowestMarks().getAsInt());
        assertEquals(List.of("Grace", "Ada"), laplace.topScorers().stream().map(Student::getName).toList());

        SubjectStatistic discrete = stats.getSubjectStatistics().get(1);
        assertEquals(2, discrete.passedCount());
        assertEquals(1, discrete.failedCount());

        SubjectStatistic ddco = stats.getSubjectStatistics().get(2);
        assertEquals(2, ddco.studentsWithMarks());
        assertEquals(1, ddco.pendingCount());
        assertEquals(60.0, ddco.averageMarks().getAsDouble(), 1e-9, "pending marks are not averaged as zero");

        SubjectStatistic unix = stats.getSubjectStatistics().get(6);
        assertTrue(unix.averageMarks().isEmpty());
        assertTrue(unix.highestMarks().isEmpty());
        assertEquals(3, unix.pendingCount());
    }

    @Test
    void sampleClassDashboardFigures(@TempDir Path dataFolder) throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getSampleDataService().loadSampleData(false);
        ClassStatistics stats = context.getStatisticsService()
                .compute(context.getMarksheetService().getAllResults(), context.getSettingsService().getSettings());
        assertEquals(15, stats.getTotalStudents());
        assertEquals(13, stats.getCompleteCount());
        assertEquals(2, stats.getIncompleteCount());
        assertEquals(11, stats.getPassedCount());
        assertEquals(2, stats.getFailedCount());
        assertEquals(21, stats.getTotalCredits());
        assertEquals("10.00", stats.getHighestSgpaValue().orElseThrow().format());
        assertEquals("Jensen Huang", stats.getHighestSgpa().get(0).getName());
        assertEquals("4.86", stats.getLowestSgpaValue().orElseThrow().format());
        assertEquals("Sam Altman", stats.getLowestSgpa().get(0).getName());

        BigDecimal expectedAverage = stats.getLeaderboard().stream().map(r -> r.sgpa().value())
                .reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(13), 10, RoundingMode.HALF_UP);
        assertEquals(0, expectedAverage.compareTo(stats.getClassAverageSgpa().orElseThrow()));

        List<RankedResult> board = stats.getLeaderboard();
        RankedResult grace = board.stream().filter(r -> r.result().getName().equals("Grace Hopper")).findFirst().orElseThrow();
        RankedResult margaret = board.stream().filter(r -> r.result().getName().equals("Margaret Hamilton"))
                .findFirst().orElseThrow();
        assertEquals(grace.rank(), margaret.rank(), "equal SGPAs share a rank");
    }
}
