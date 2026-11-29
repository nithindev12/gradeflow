package com.gradeflow.config;

import com.gradeflow.model.Subject;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Institution details, the semester's subjects and the grading scale.
 *
 * <p>This is the single authoritative configuration: every screen, calculation
 * and export reads its subjects, credits and grade bands from here. It is
 * immutable; the Settings page builds a new {@code AppSettings} and hands it to
 * {@code SettingsService}.</p>
 */
public final class AppSettings {

    /** Defaults for a fresh installation. */
    public static final String DEFAULT_INSTITUTION = "M S Ramaiah Institute of Technology";
    public static final String DEFAULT_CLASS = "SEM 3 A";
    public static final String DEFAULT_ACADEMIC_YEAR = "2026-2027";

    /** Upper limit that keeps every marksheet on a single A4 page. */
    public static final int MAX_SUBJECTS = 10;

    private final String institutionName;
    private final String className;
    private final String academicYear;
    private final List<Subject> subjects;
    private final GradingPolicy gradingPolicy;

    public AppSettings(String institutionName, String className, String academicYear,
                       List<Subject> subjects, GradingPolicy gradingPolicy) {
        this.institutionName = requireText(institutionName, "Institution name");
        this.className = requireText(className, "Class/semester");
        this.academicYear = requireText(academicYear, "Academic year");
        Objects.requireNonNull(subjects, "subjects");
        if (subjects.isEmpty()) {
            throw new IllegalArgumentException("At least one subject is required");
        }
        if (subjects.size() > MAX_SUBJECTS) {
            throw new IllegalArgumentException("At most " + MAX_SUBJECTS + " subjects are supported");
        }
        Set<String> ids = new HashSet<>();
        Set<String> names = new HashSet<>();
        int credits = 0;
        for (Subject subject : subjects) {
            Objects.requireNonNull(subject, "subject");
            if (!ids.add(subject.getId())) {
                throw new IllegalArgumentException("Duplicate subject id: " + subject.getId());
            }
            if (!names.add(subject.getName().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Duplicate subject name: " + subject.getName());
            }
            credits += subject.getCredits();
        }
        if (credits <= 0) {
            throw new IllegalArgumentException("The semester must have at least one credit");
        }
        this.subjects = List.copyOf(subjects);
        this.gradingPolicy = Objects.requireNonNull(gradingPolicy, "gradingPolicy");
    }

    /** The seven default subjects of SEM 3, in order (21 credits, each out of 100). */
    public static List<Subject> defaultSubjects() {
        return List.of(
                new Subject("laplace-transforms", "Laplace Transforms", 3, 100),
                new Subject("discrete-mathematical-structures", "Discrete Mathematical Structures", 3, 100),
                new Subject("digital-design-computer-organization", "Digital Design and Computer Organization", 4, 100),
                new Subject("data-structures", "Data Structures + Data Structures Lab", 4, 100),
                new Subject("object-oriented-programming",
                        "Object Oriented Programming + Object Oriented Programming Lab", 4, 100),
                new Subject("universal-human-values", "Universal Human Values", 2, 100),
                new Subject("unix-shell-programming", "Unix Shell Programming", 1, 100));
    }

    public static AppSettings defaults() {
        return new AppSettings(DEFAULT_INSTITUTION, DEFAULT_CLASS, DEFAULT_ACADEMIC_YEAR,
                defaultSubjects(), GradingPolicy.defaults());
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

    public GradingPolicy getGradingPolicy() {
        return gradingPolicy;
    }

    public Optional<Subject> findSubject(String id) {
        return subjects.stream().filter(s -> s.getId().equals(id)).findFirst();
    }

    /** Sum of the credits of all subjects: the SGPA denominator (21 by default). */
    public int getTotalCredits() {
        return subjects.stream().mapToInt(Subject::getCredits).sum();
    }

    /** Sum of maximum marks across all subjects (700 by default). */
    public int getMaxTotalMarks() {
        return subjects.stream().mapToInt(Subject::getMaxMarks).sum();
    }

    /** True when every subject has the same maximum marks. */
    public boolean hasUniformMaxMarks() {
        return subjects.stream().mapToInt(Subject::getMaxMarks).distinct().count() == 1;
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value.trim();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AppSettings)) {
            return false;
        }
        AppSettings that = (AppSettings) other;
        return institutionName.equals(that.institutionName)
                && className.equals(that.className)
                && academicYear.equals(that.academicYear)
                && subjects.equals(that.subjects)
                && gradingPolicy.equals(that.gradingPolicy);
    }

    @Override
    public int hashCode() {
        return Objects.hash(institutionName, className, academicYear, subjects, gradingPolicy);
    }
}
