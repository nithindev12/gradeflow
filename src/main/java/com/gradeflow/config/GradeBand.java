package com.gradeflow.config;

import java.util.Objects;

/**
 * One step of the grading scale: a letter grade, the minimum percentage that
 * earns it, and the grade point it is worth in the SGPA.
 */
public final class GradeBand {

    public static final int MAX_LABEL_LENGTH = 10;
    public static final int MIN_GRADE_POINT = 1;
    public static final int MAX_GRADE_POINT = 10;

    private final String label;
    private final double minPercentage;
    private final int gradePoint;

    public GradeBand(String label, double minPercentage, int gradePoint) {
        if (label == null || label.isBlank()) {
            throw new IllegalArgumentException("Grade label is required");
        }
        if (label.trim().length() > MAX_LABEL_LENGTH) {
            throw new IllegalArgumentException("Grade label must be at most " + MAX_LABEL_LENGTH + " characters");
        }
        if (!Double.isFinite(minPercentage) || minPercentage <= 0 || minPercentage > 100) {
            throw new IllegalArgumentException("Grade threshold must be greater than 0 and at most 100");
        }
        if (gradePoint < MIN_GRADE_POINT || gradePoint > MAX_GRADE_POINT) {
            throw new IllegalArgumentException("Grade points of a passing grade must be between "
                    + MIN_GRADE_POINT + " and " + MAX_GRADE_POINT);
        }
        this.label = label.trim();
        this.minPercentage = minPercentage;
        this.gradePoint = gradePoint;
    }

    public String getLabel() {
        return label;
    }

    /** Lowest percentage (inclusive) that earns this grade. */
    public double getMinPercentage() {
        return minPercentage;
    }

    public int getGradePoint() {
        return gradePoint;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof GradeBand)) {
            return false;
        }
        GradeBand that = (GradeBand) other;
        return Double.compare(minPercentage, that.minPercentage) == 0
                && gradePoint == that.gradePoint && label.equals(that.label);
    }

    @Override
    public int hashCode() {
        return Objects.hash(label, minPercentage, gradePoint);
    }

    @Override
    public String toString() {
        return label + " >= " + minPercentage + " (" + gradePoint + ")";
    }
}
