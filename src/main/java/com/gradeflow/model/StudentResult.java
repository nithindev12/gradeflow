package com.gradeflow.model;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * A student paired with their calculated {@link AcademicResult}.
 *
 * <p>This is the object the student table, statistics, leaderboard, CSV export
 * and marksheets all work with, so every screen and every export shows exactly
 * the same calculated values.</p>
 */
public final class StudentResult {

    private final Student student;
    private final AcademicResult result;

    public StudentResult(Student student, AcademicResult result) {
        this.student = Objects.requireNonNull(student, "student");
        this.result = Objects.requireNonNull(result, "result");
    }

    public Student getStudent() {
        return student;
    }

    public AcademicResult getResult() {
        return result;
    }

    public int getRollNumber() {
        return student.getRollNumber();
    }

    public String getName() {
        return student.getName();
    }

    public int getTotalMarks() {
        return result.getTotalMarks();
    }

    public int getMaxTotalMarks() {
        return result.getMaxTotalMarks();
    }

    public Optional<Sgpa> getSgpa() {
        return result.getSgpa();
    }

    public OptionalDouble getPercentage() {
        return result.getPercentage();
    }

    public boolean isComplete() {
        return result.isComplete();
    }

    public ResultStatus getStatus() {
        return result.getStatus();
    }

    public boolean isPassed() {
        return result.isPassed();
    }
}
