package com.gradeflow.service;

import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.model.AcademicResult;
import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.Sgpa;
import com.gradeflow.model.Subject;
import com.gradeflow.model.SubjectResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static com.gradeflow.TestFixtures.SGPA_NINE;
import static com.gradeflow.TestFixtures.all;
import static com.gradeflow.TestFixtures.marks;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SgpaCalculatorTest {

    private final SgpaCalculator calculator = new SgpaCalculator();
    private final GradingService grading = new GradingService();
    private final ResultCalculator results = new ResultCalculator();
    private final List<Subject> subjects = AppSettings.defaultSubjects();
    private final GradingPolicy policy = GradingPolicy.defaults();

    private List<SubjectResult> graded(Integer... marks) {
        List<SubjectResult> rows = new ArrayList<>();
        for (int i = 0; i < subjects.size(); i++) {
            rows.add(grading.grade(subjects.get(i), i < marks.length ? marks[i] : null, policy));
        }
        return rows;
    }

    @Test
    void specificationExampleGives189Over21Equals9() {
        List<SubjectResult> rows = graded(SGPA_NINE);
        assertEquals(List.of(9, 8, 10, 8, 9, 10, 10), rows.stream().map(SubjectResult::getGradePoint).toList());
        Sgpa sgpa = calculator.calculate(rows).orElseThrow();
        assertEquals(189, sgpa.getWeightedGradePoints());
        assertEquals(21, sgpa.getTotalCredits());
        assertEquals("9.00", sgpa.format());
        assertEquals(0, new BigDecimal("9").compareTo(sgpa.value()));
    }

    @Test
    void sgpaIsWeightedByCreditsNotAPlainAverage() {
        // O (10) in the 1-credit subject, Pass (4) in everything else:
        // (4*3 + 4*3 + 4*4 + 4*4 + 4*4 + 4*2 + 10*1) / 21 = 90 / 21 = 4.2857...
        Sgpa sgpa = calculator.calculate(graded(40, 40, 40, 40, 40, 40, 95)).orElseThrow();
        assertEquals(90, sgpa.getWeightedGradePoints());
        assertEquals("4.29", sgpa.format());
    }

    @Test
    void displayRoundsHalfUpToTwoDecimalsFromTheExactFraction() {
        assertEquals("9.76", new Sgpa(205, 21).format()); // 9.7619...
        assertEquals("8.14", new Sgpa(171, 21).format()); // 8.1428...
        assertEquals("0.13", new Sgpa(1, 8).format());    // 0.125 rounds up
        assertEquals("10.00", new Sgpa(210, 21).format());
    }

    @Test
    void comparisonUsesTheExactValue() {
        assertEquals(0, new Sgpa(189, 21).compareTo(new Sgpa(9, 1)));
        assertEquals(new Sgpa(189, 21), new Sgpa(18, 2));
        assertEquals(new Sgpa(189, 21).hashCode(), new Sgpa(18, 2).hashCode());
        assertTrue(new Sgpa(190, 21).compareTo(new Sgpa(189, 21)) > 0);
    }

    @Test
    void anyMissingSubjectMeansNoSgpa() {
        List<SubjectResult> rows = graded(84, 76, 93, 72, 88, 95, null);
        assertTrue(calculator.calculate(rows).isEmpty());
        // the completed subjects are never divided by their own credits instead of 21
        assertEquals(179, calculator.weightedGradePoints(rows));
        assertEquals(21, calculator.totalCredits(rows));
    }

    @Test
    void zeroCreditsNeverDivideByZero() {
        Subject seminar = new Subject("seminar", "Seminar", 0, 100);
        List<SubjectResult> rows = List.of(grading.grade(seminar, 80, policy));
        assertTrue(calculator.calculate(rows).isEmpty());
        assertTrue(calculator.calculate(List.of()).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new Sgpa(10, 0));
    }

    @Test
    void zeroCreditSubjectsDoNotChangeTheSgpa() {
        List<Subject> withAudit = new ArrayList<>(subjects);
        withAudit.add(new Subject("audit-course", "Audit Course", 0, 100));
        List<SubjectResult> rows = graded(SGPA_NINE);
        rows.add(grading.grade(withAudit.get(7), 20, policy));
        assertEquals("9.00", calculator.calculate(rows).orElseThrow().format());
    }

    @Test
    void incompleteResultShowsPendingAndIsNotAFail() {
        AcademicResult result = results.evaluate(marks(84, 76, 93, 72, 88, null, null), subjects, policy);
        assertEquals(ResultStatus.INCOMPLETE, result.getStatus());
        assertFalse(result.isComplete());
        assertEquals("5 of 7", result.getCompletionDisplay());
        assertTrue(result.getSgpa().isEmpty());
        assertTrue(result.getPercentage().isEmpty());
        assertEquals("Pending", result.getSgpaDisplay());
        assertEquals("Pending", result.getPercentageDisplay());
        assertEquals(2, result.getPendingSubjects().size());
        assertTrue(result.getFailedSubjects().isEmpty());
    }

    @Test
    void incompleteWithAFailedSubjectIsStillIncomplete() {
        AcademicResult result = results.evaluate(marks(20, 76, 93, 72, 88, 95, null), subjects, policy);
        assertEquals(ResultStatus.INCOMPLETE, result.getStatus());
        assertEquals(1, result.getFailedSubjects().size());
        assertTrue(result.describeOutcome().contains("Grade F so far"), result.describeOutcome());
    }

    @Test
    void aHighSgpaDoesNotHideAFailedSubject() {
        // O in six subjects, F in Universal Human Values: SGPA is high but the result is FAIL.
        AcademicResult result = results.evaluate(marks(95, 95, 95, 95, 95, 30, 95), subjects, policy);
        assertEquals(ResultStatus.FAIL, result.getStatus());
        assertEquals("9.05", result.getSgpaDisplay()); // (10*19 + 0*2) / 21 = 190/21
        assertEquals(List.of("Universal Human Values"),
                result.getFailedSubjects().stream().map(Subject::getName).toList());
    }

    @Test
    void completePassingResult() {
        AcademicResult result = results.evaluate(marks(SGPA_NINE), subjects, policy);
        assertEquals(ResultStatus.PASS, result.getStatus());
        assertEquals(599, result.getTotalMarks());
        assertEquals(700, result.getMaxTotalMarks());
        assertEquals("85.57%", result.getPercentageDisplay());
        assertEquals(21, result.getTotalCredits());
        assertEquals(189, result.getWeightedGradePoints());
        assertEquals("9.00", result.getSgpaDisplay());
    }

    @Test
    void percentageAndSgpaAreSeparateFigures() {
        AcademicResult result = results.evaluate(marks(all(40)), subjects, policy);
        assertEquals("40.00%", result.getPercentageDisplay());
        assertEquals("4.00", result.getSgpaDisplay());
        assertEquals(ResultStatus.PASS, result.getStatus());
        AcademicResult zero = results.evaluate(marks(all(0)), subjects, policy);
        assertEquals("0.00", zero.getSgpaDisplay());
        assertEquals(ResultStatus.FAIL, zero.getStatus());
    }
}
