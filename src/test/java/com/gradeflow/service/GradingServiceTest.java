package com.gradeflow.service;

import com.gradeflow.config.GradingPolicy;
import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.Subject;
import com.gradeflow.model.SubjectResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GradingServiceTest {

    private final GradingService grading = new GradingService();
    private final GradingPolicy policy = GradingPolicy.defaults();
    private final Subject subject = new Subject("data-structures", "Data Structures + Data Structures Lab", 4, 100);

    /** Every boundary from the specification: marks out of 100, expected grade and grade point. */
    static Stream<Arguments> boundaries() {
        return Stream.of(
                Arguments.of(100, "O", 10), Arguments.of(90, "O", 10),
                Arguments.of(89, "A+", 9), Arguments.of(80, "A+", 9),
                Arguments.of(79, "A", 8), Arguments.of(70, "A", 8),
                Arguments.of(69, "B+", 7), Arguments.of(60, "B+", 7),
                Arguments.of(59, "B", 6), Arguments.of(55, "B", 6),
                Arguments.of(54, "C", 5), Arguments.of(50, "C", 5),
                Arguments.of(49, "D", 4), Arguments.of(45, "D", 4),
                Arguments.of(44, "Pass", 4), Arguments.of(40, "Pass", 4),
                Arguments.of(39, "F", 0), Arguments.of(0, "F", 0));
    }

    @ParameterizedTest(name = "{0} marks -> {1} ({2} points)")
    @MethodSource("boundaries")
    void boundaryMarksGetTheRightGradeAndPoints(int marks, String grade, int points) {
        SubjectResult result = grading.grade(subject, marks, policy);
        assertEquals(grade, result.getGrade().orElseThrow());
        assertEquals(points, result.getGradePoint());
        assertEquals(points * 4, result.getWeightedGradePoints());
        assertEquals(marks >= 40, result.isPassed());
        assertEquals(marks >= 40 ? ResultStatus.PASS : ResultStatus.FAIL, result.getStatus());
    }

    @Test
    void gradesUseThePercentageOfTheSubjectsMaximum() {
        Subject outOf50 = new Subject("unix-lab", "Unix Lab", 1, 50);
        assertEquals("O", grading.grade(outOf50, 45, policy).getGrade().orElseThrow());   // 90%
        assertEquals("A+", grading.grade(outOf50, 44, policy).getGrade().orElseThrow());  // 88%
        assertEquals("F", grading.grade(outOf50, 19, policy).getGrade().orElseThrow());   // 38%
        assertEquals("Pass", grading.grade(outOf50, 20, policy).getGrade().orElseThrow()); // 40%
    }

    @Test
    void missingMarksArePendingNotZero() {
        SubjectResult pending = grading.grade(subject, null, policy);
        assertFalse(pending.isEntered());
        assertTrue(pending.getGrade().isEmpty());
        assertTrue(pending.getMarks().isEmpty());
        assertEquals(0, pending.getWeightedGradePoints());
        assertFalse(pending.isPassed());
        assertFalse(pending.isFailed(), "pending is not a fail");
        assertEquals(ResultStatus.INCOMPLETE, pending.getStatus());
        assertEquals(SubjectResult.PENDING_LABEL, pending.getGradeDisplay());
        assertEquals(4, pending.getCredits(), "credits still count towards the semester total");
    }
}
