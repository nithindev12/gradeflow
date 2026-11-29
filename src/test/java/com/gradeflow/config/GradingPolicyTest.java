package com.gradeflow.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GradingPolicyTest {

    private final GradingPolicy policy = GradingPolicy.defaults();

    @Test
    void defaultScaleHasEightPassingGradesAndF() {
        assertEquals(List.of("O", "A+", "A", "B+", "B", "C", "D", "Pass", "F"), policy.getGradeLabels());
        assertEquals(List.of(90.0, 80.0, 70.0, 60.0, 55.0, 50.0, 45.0, 40.0),
                policy.getBands().stream().map(GradeBand::getMinPercentage).toList());
        assertEquals(List.of(10, 9, 8, 7, 6, 5, 4, 4),
                policy.getBands().stream().map(GradeBand::getGradePoint).toList());
        assertEquals("F", policy.getFailLabel());
        assertEquals(0, GradingPolicy.FAIL_GRADE_POINT);
        assertEquals(40.0, policy.getMinimumPassPercentage());
    }

    @Test
    void gradePointsFollowTheBands() {
        assertEquals(10, policy.gradePointOf("O"));
        assertEquals(4, policy.gradePointOf("D"));
        assertEquals(4, policy.gradePointOf("Pass"));
        assertEquals(0, policy.gradePointOf("F"));
    }

    @Test
    void passingStartsAtTheLowestBand() {
        assertTrue(policy.isPassing(40));
        assertFalse(policy.isPassing(39.99));
        assertTrue(policy.isFailLabel("f"));
        assertFalse(policy.isFailLabel("Pass"));
    }

    @Test
    void describesTheScaleInWords() {
        assertEquals(List.of("O: 90\u2013100% (10 points)", "A+: 80% to below 90% (9 points)",
                "A: 70% to below 80% (8 points)", "B+: 60% to below 70% (7 points)",
                "B: 55% to below 60% (6 points)", "C: 50% to below 55% (5 points)",
                "D: 45% to below 50% (4 points)", "Pass: 40% to below 45% (4 points)",
                "F: below 40% (0 points)"), policy.describeScale());
    }

    @Test
    void thresholdsMustStrictlyDecreaseSoBandsNeverOverlap() {
        assertThrows(IllegalArgumentException.class, () -> new GradingPolicy(
                List.of(new GradeBand("A", 80, 9), new GradeBand("B", 80, 8)), "F"));
        assertThrows(IllegalArgumentException.class, () -> new GradingPolicy(
                List.of(new GradeBand("B", 40, 6), new GradeBand("A", 80, 9)), "F"));
    }

    @Test
    void aLowerGradeCannotBeWorthMorePoints() {
        assertThrows(IllegalArgumentException.class, () -> new GradingPolicy(
                List.of(new GradeBand("A", 80, 8), new GradeBand("B", 60, 9)), "F"));
        // equal points are allowed (D and Pass are both 4 by default)
        new GradingPolicy(List.of(new GradeBand("D", 45, 4), new GradeBand("Pass", 40, 4)), "F");
    }

    @Test
    void labelsMustBeUniqueIncludingTheFailLabel() {
        assertThrows(IllegalArgumentException.class, () -> new GradingPolicy(
                List.of(new GradeBand("A", 80, 9), new GradeBand("a", 60, 7)), "F"));
        assertThrows(IllegalArgumentException.class, () -> new GradingPolicy(
                List.of(new GradeBand("A", 80, 9), new GradeBand("f", 40, 4)), "F"));
    }

    @Test
    void bandValuesMustBeWithinRange() {
        assertThrows(IllegalArgumentException.class, () -> new GradeBand("A", 0, 9));
        assertThrows(IllegalArgumentException.class, () -> new GradeBand("A", 100.5, 9));
        assertThrows(IllegalArgumentException.class, () -> new GradeBand(" ", 50, 5));
        assertThrows(IllegalArgumentException.class, () -> new GradeBand("A", 50, 0));
        assertThrows(IllegalArgumentException.class, () -> new GradeBand("A", 50, 11));
        assertThrows(IllegalArgumentException.class, () -> new GradingPolicy(List.of(), "F"));
        assertThrows(IllegalArgumentException.class, () -> new GradingPolicy(
                List.of(new GradeBand("A", 50, 5)), " "));
    }
}
