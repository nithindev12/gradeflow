package com.gradeflow.exception;

/** Thrown when a PDF or CSV export, or a print job, cannot be completed. */
public class ExportException extends GradeFlowException {

    private static final long serialVersionUID = 1L;

    public ExportException(String userMessage) {
        super(userMessage);
    }

    public ExportException(String userMessage, Throwable cause) {
        super(userMessage, cause);
    }
}
