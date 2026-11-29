package com.gradeflow.service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Raw, unvalidated text exactly as typed into the student form.
 *
 * <p>Keeping the raw strings (rather than parsed numbers and dates) lets
 * {@link StudentValidator} produce precise messages such as "Marks must be a
 * whole number" and keeps all validation rules testable without Swing.</p>
 */
public final class StudentInput {

    private final String name;
    private final String dateOfBirth;
    private final String remarks;
    private final Map<String, String> marks;

    /**
     * @param marks text typed for each subject, keyed by subject id
     */
    public StudentInput(String name, String dateOfBirth, String remarks, Map<String, String> marks) {
        this.name = name == null ? "" : name;
        this.dateOfBirth = dateOfBirth == null ? "" : dateOfBirth;
        this.remarks = remarks == null ? "" : remarks;
        this.marks = Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(marks, "marks")));
    }

    public String getName() {
        return name;
    }

    public String getDateOfBirth() {
        return dateOfBirth;
    }

    public String getRemarks() {
        return remarks;
    }

    public Map<String, String> getMarks() {
        return marks;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof StudentInput)) {
            return false;
        }
        StudentInput that = (StudentInput) other;
        return name.equals(that.name) && dateOfBirth.equals(that.dateOfBirth)
                && remarks.equals(that.remarks) && marks.equals(that.marks);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, dateOfBirth, remarks, marks);
    }
}
