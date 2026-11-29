package com.gradeflow.model;

/**
 * Outcome of a subject or of the whole semester.
 *
 * <p>{@link #INCOMPLETE} means marks are still missing. It is deliberately
 * different from {@link #FAIL}: a missing mark is never treated as zero.</p>
 */
public enum ResultStatus {
    PASS("Pass"),
    FAIL("Fail"),
    INCOMPLETE("Incomplete");

    private final String displayName;

    ResultStatus(String displayName) {
        this.displayName = displayName;
    }

    /** Title-case label, e.g. "Pass". Use {@link #name()} for the upper-case form. */
    public String getDisplayName() {
        return displayName;
    }
}
