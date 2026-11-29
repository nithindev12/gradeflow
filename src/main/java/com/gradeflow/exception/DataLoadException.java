package com.gradeflow.exception;

/**
 * Thrown when an existing data file is present but cannot be understood, for
 * example because it contains invalid JSON or an impossible record.
 *
 * <p>A repository that fails to load refuses to save until the user explicitly
 * chooses how to recover. This guarantees GradeFlow never overwrites a damaged
 * (but possibly repairable) file with an empty dataset.</p>
 */
public class DataLoadException extends DataAccessException {

    private static final long serialVersionUID = 1L;

    public DataLoadException(String userMessage) {
        super(userMessage);
    }

    public DataLoadException(String userMessage, Throwable cause) {
        super(userMessage, cause);
    }
}
