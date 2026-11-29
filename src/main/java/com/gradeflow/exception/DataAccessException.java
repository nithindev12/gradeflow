package com.gradeflow.exception;

/**
 * Thrown when records cannot be read from, or written to, local storage.
 * The message explains the problem to the user; the cause holds the I/O detail.
 */
public class DataAccessException extends GradeFlowException {

    private static final long serialVersionUID = 1L;

    public DataAccessException(String userMessage) {
        super(userMessage);
    }

    public DataAccessException(String userMessage, Throwable cause) {
        super(userMessage, cause);
    }
}
