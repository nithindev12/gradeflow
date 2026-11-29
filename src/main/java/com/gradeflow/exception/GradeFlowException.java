package com.gradeflow.exception;

/**
 * Base class for every expected, recoverable failure in GradeFlow.
 *
 * <p>The message of a {@code GradeFlowException} is always written for the end
 * user (a teacher or administrator), so the UI can show it directly. Technical
 * details, such as an {@link java.io.IOException}, are kept as the cause and
 * written to the log file instead of being shown on screen.</p>
 *
 * <p>Subclasses form a small hierarchy ({@link ValidationException},
 * {@link DataAccessException}, {@link StudentNotFoundException}, ...) so callers
 * can catch exactly the failures they know how to handle.</p>
 */
public class GradeFlowException extends Exception {

    private static final long serialVersionUID = 1L;

    public GradeFlowException(String userMessage) {
        super(userMessage);
    }

    public GradeFlowException(String userMessage, Throwable cause) {
        super(userMessage, cause);
    }
}
