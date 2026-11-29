package com.gradeflow.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * A snapshot of the whole class: the configured subjects and every student's
 * calculated result. Used for the CSV export.
 */
public final class ResultsReport {

    private final String institutionName;
    private final String className;
    private final String academicYear;
    private final List<Subject> subjects;
    private final List<StudentResult> results;
    private final LocalDate generatedOn;

    public ResultsReport(String institutionName, String className, String academicYear,
                         List<Subject> subjects, List<StudentResult> results, LocalDate generatedOn) {
        this.institutionName = Objects.requireNonNull(institutionName, "institutionName");
        this.className = Objects.requireNonNull(className, "className");
        this.academicYear = Objects.requireNonNull(academicYear, "academicYear");
        this.subjects = List.copyOf(subjects);
        this.results = List.copyOf(results);
        this.generatedOn = Objects.requireNonNull(generatedOn, "generatedOn");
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

    public List<Subject> getSubjects() {
        return subjects;
    }

    public List<StudentResult> getResults() {
        return results;
    }

    public LocalDate getGeneratedOn() {
        return generatedOn;
    }
}
