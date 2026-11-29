package com.gradeflow.model;

import com.gradeflow.config.GradingPolicy;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Everything printed on one report card: the institution header, the student's
 * calculated result, the grading scale used, and the date of issue.
 *
 * <p>The on-screen preview, the printed page and the PDF are all drawn from the
 * same {@code Marksheet} object by the same layout code, so they cannot
 * disagree with each other.</p>
 */
public final class Marksheet {

    private final String institutionName;
    private final String className;
    private final String academicYear;
    private final StudentResult studentResult;
    private final GradingPolicy gradingPolicy;
    private final LocalDate issueDate;

    public Marksheet(String institutionName, String className, String academicYear,
                     StudentResult studentResult, GradingPolicy gradingPolicy, LocalDate issueDate) {
        this.institutionName = Objects.requireNonNull(institutionName, "institutionName");
        this.className = Objects.requireNonNull(className, "className");
        this.academicYear = Objects.requireNonNull(academicYear, "academicYear");
        this.studentResult = Objects.requireNonNull(studentResult, "studentResult");
        this.gradingPolicy = Objects.requireNonNull(gradingPolicy, "gradingPolicy");
        this.issueDate = Objects.requireNonNull(issueDate, "issueDate");
    }

    public String getInstitutionName() {
        return institutionName;
    }

    public String getClassName() {
        return className;
    }

    public String getAcademicYear() {
        return academicYear;
    }

    public StudentResult getStudentResult() {
        return studentResult;
    }

    public Student getStudent() {
        return studentResult.getStudent();
    }

    public AcademicResult getResult() {
        return studentResult.getResult();
    }

    public GradingPolicy getGradingPolicy() {
        return gradingPolicy;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }
}
