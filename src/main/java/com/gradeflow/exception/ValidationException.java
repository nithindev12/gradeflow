package com.gradeflow.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Thrown when user input is rejected. Carries one message per invalid field so
 * forms can show each message next to the field it belongs to.
 *
 * <p>Field keys are plain strings defined by the validator that produced the
 * exception (for example {@code "name"} or {@code "marks.data-structures"}).</p>
 */
public class ValidationException extends GradeFlowException {

    private static final long serialVersionUID = 1L;

    private final Map<String, String> fieldErrors;

    public ValidationException(Map<String, String> fieldErrors) {
        super(summarise(fieldErrors));
        this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }

    public ValidationException(String field, String message) {
        this(Map.of(field, message));
    }

    /** All field errors, in the order the fields appear on screen. */
    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }

    public Optional<String> errorFor(String field) {
        return Optional.ofNullable(fieldErrors.get(field));
    }

    private static String summarise(Map<String, String> errors) {
        if (errors == null || errors.isEmpty()) {
            throw new IllegalArgumentException("A ValidationException needs at least one field error");
        }
        if (errors.size() == 1) {
            return errors.values().iterator().next();
        }
        return "Please correct the " + errors.size() + " highlighted fields.";
    }
}
