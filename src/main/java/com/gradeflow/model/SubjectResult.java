package com.gradeflow.model;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * One row of a semester grade report: a subject, the marks obtained, the
 * letter grade and grade point those marks earn, and the subject's credit-weighted
 * contribution to the SGPA.
 *
 * <p>Instances are created by {@code GradingService}. When no marks have been
 * entered yet the row is <em>pending</em>: it has no grade, contributes nothing,
 * and is never treated as a score of zero.</p>
 */
public final class SubjectResult {

    /** Shown in place of marks, grade and grade point while marks are missing. */
    public static final String PENDING_LABEL = "\u2014";

    private final Subject subject;
    private final Integer marks;
    private final String grade;
    private final int gradePoint;
    private final boolean passed;

    private SubjectResult(Subject subject, Integer marks, String grade, int gradePoint, boolean passed) {
        this.subject = Objects.requireNonNull(subject, "subject");
        this.marks = marks;
        this.grade = grade;
        this.gradePoint = gradePoint;
        this.passed = passed;
    }

    /** A subject whose marks have been entered and graded. */
    public static SubjectResult graded(Subject subject, int marks, String grade, int gradePoint, boolean passed) {
        return new SubjectResult(subject, marks, Objects.requireNonNull(grade, "grade"), gradePoint, passed);
    }

    /** A subject whose marks have not been entered yet. */
    public static SubjectResult pending(Subject subject) {
        return new SubjectResult(subject, null, null, 0, false);
    }

    public Subject getSubject() {
        return subject;
    }

    public boolean isEntered() {
        return marks != null;
    }

    public OptionalInt getMarks() {
        return marks == null ? OptionalInt.empty() : OptionalInt.of(marks);
    }

    /** Marks obtained, or 0 for a pending subject (only for totals of entered marks). */
    public int getMarksOrZero() {
        return marks == null ? 0 : marks;
    }

    /** Letter grade, or empty while pending. */
    public Optional<String> getGrade() {
        return Optional.ofNullable(grade);
    }

    /** Grade point (0 for the fail grade, and 0 while pending). */
    public int getGradePoint() {
        return gradePoint;
    }

    public int getCredits() {
        return subject.getCredits();
    }

    /** Credits x grade point: this subject's contribution to the SGPA numerator. */
    public int getWeightedGradePoints() {
        return marks == null ? 0 : gradePoint * subject.getCredits();
    }

    public boolean isPassed() {
        return marks != null && passed;
    }

    /** True when marks are entered and earn the fail grade. */
    public boolean isFailed() {
        return marks != null && !passed;
    }

    public ResultStatus getStatus() {
        if (marks == null) {
            return ResultStatus.INCOMPLETE;
        }
        return passed ? ResultStatus.PASS : ResultStatus.FAIL;
    }

    public String getMarksDisplay() {
        return marks == null ? PENDING_LABEL : String.valueOf(marks);
    }

    public String getGradeDisplay() {
        return grade == null ? PENDING_LABEL : grade;
    }

    public String getGradePointDisplay() {
        return marks == null ? PENDING_LABEL : String.valueOf(gradePoint);
    }

    public String getWeightedDisplay() {
        return marks == null ? PENDING_LABEL : String.valueOf(getWeightedGradePoints());
    }
}
