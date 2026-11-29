package com.gradeflow.service;

import java.util.List;

/** Raw text from the Settings page, validated by {@link SettingsValidator}. */
public final class SettingsInput {

    private final String institutionName;
    private final String className;
    private final String academicYear;
    private final List<SubjectInput> subjects;
    private final List<GradeBandInput> gradeBands;
    private final String failLabel;

    public SettingsInput(String institutionName, String className, String academicYear,
                         List<SubjectInput> subjects, List<GradeBandInput> gradeBands, String failLabel) {
        this.institutionName = nullToEmpty(institutionName);
        this.className = nullToEmpty(className);
        this.academicYear = nullToEmpty(academicYear);
        this.subjects = List.copyOf(subjects);
        this.gradeBands = List.copyOf(gradeBands);
        this.failLabel = nullToEmpty(failLabel);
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

    public List<SubjectInput> getSubjects() {
        return subjects;
    }

    public List<GradeBandInput> getGradeBands() {
        return gradeBands;
    }

    public String getFailLabel() {
        return failLabel;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** One subject row; {@code id} is null for a subject that has just been added. */
    public static final class SubjectInput {
        private final String id;
        private final String name;
        private final String credits;
        private final String maxMarks;

        public SubjectInput(String id, String name, String credits, String maxMarks) {
            this.id = id;
            this.name = nullToEmpty(name);
            this.credits = nullToEmpty(credits);
            this.maxMarks = nullToEmpty(maxMarks);
        }

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public String getCredits() {
            return credits;
        }

        public String getMaxMarks() {
            return maxMarks;
        }
    }

    /** One grade-band row: letter grade, minimum percentage and grade point. */
    public static final class GradeBandInput {
        private final String label;
        private final String minPercentage;
        private final String gradePoint;

        public GradeBandInput(String label, String minPercentage, String gradePoint) {
            this.label = nullToEmpty(label);
            this.minPercentage = nullToEmpty(minPercentage);
            this.gradePoint = nullToEmpty(gradePoint);
        }

        public String getLabel() {
            return label;
        }

        public String getMinPercentage() {
            return minPercentage;
        }

        public String getGradePoint() {
            return gradePoint;
        }
    }
}
