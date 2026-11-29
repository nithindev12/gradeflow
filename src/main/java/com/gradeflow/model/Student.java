package com.gradeflow.model;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * A student record: personal details plus the marks obtained in each subject.
 *
 * <p>{@code Student} is <strong>immutable</strong>. Editing a student creates a
 * new {@code Student} with the same roll number. Because no object is ever
 * modified in place, a failed save can never leave a half-edited record in
 * memory, and the same instance can be shared safely between the table,
 * the marksheet preview and a background export.</p>
 *
 * <p>Marks are stored by {@link Subject#getId() subject id}. Derived values
 * (total, average, grade, result) are deliberately <em>not</em> stored here:
 * they are always calculated by {@code ResultCalculator}, so there is exactly
 * one grading formula in the application.</p>
 */
public final class Student {

    private final int rollNumber;
    private final String name;
    private final LocalDate dateOfBirth;
    private final String remarks;
    private final Map<String, Integer> marks;

    public Student(int rollNumber, String name, LocalDate dateOfBirth, String remarks, Map<String, Integer> marks) {
        if (rollNumber < 1) {
            throw new IllegalArgumentException("Roll number must be a positive number");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Student name is required");
        }
        Objects.requireNonNull(dateOfBirth, "Date of birth is required");
        Objects.requireNonNull(marks, "marks");

        Map<String, Integer> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : marks.entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()) {
                throw new IllegalArgumentException("Marks must be recorded against a subject id");
            }
            if (entry.getValue() == null || entry.getValue() < 0) {
                throw new IllegalArgumentException("Marks cannot be negative (" + entry.getKey() + ")");
            }
            copy.put(entry.getKey(), entry.getValue());
        }

        this.rollNumber = rollNumber;
        this.name = name.trim();
        this.dateOfBirth = dateOfBirth;
        this.remarks = remarks == null ? "" : remarks.trim();
        this.marks = Collections.unmodifiableMap(copy);
    }

    public int getRollNumber() {
        return rollNumber;
    }

    public String getName() {
        return name;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    /** Remarks are optional; an empty string means "no remarks". */
    public String getRemarks() {
        return remarks;
    }

    public boolean hasRemarks() {
        return !remarks.isEmpty();
    }

    /** Marks keyed by subject id. The returned map is read-only. */
    public Map<String, Integer> getMarks() {
        return marks;
    }

    /** The marks recorded for one subject, or empty if none were recorded. */
    public OptionalInt getMark(String subjectId) {
        Integer value = marks.get(subjectId);
        return value == null ? OptionalInt.empty() : OptionalInt.of(value);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Student)) {
            return false;
        }
        Student that = (Student) other;
        return rollNumber == that.rollNumber
                && name.equals(that.name)
                && dateOfBirth.equals(that.dateOfBirth)
                && remarks.equals(that.remarks)
                && marks.equals(that.marks);
    }

    @Override
    public int hashCode() {
        return Objects.hash(rollNumber, name, dateOfBirth, remarks, marks);
    }

    @Override
    public String toString() {
        return "Student[roll=" + rollNumber + ", name=" + name + "]";
    }
}
