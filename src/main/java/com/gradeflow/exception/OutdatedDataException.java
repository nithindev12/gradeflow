package com.gradeflow.exception;

/**
 * Thrown when a data file is readable but was written by an older version of
 * GradeFlow in a format that lacks information the current version needs (for
 * example settings saved before subjects had credits and grades had grade points).
 *
 * <p>Unlike a damaged file, this is an expected situation. The caller backs the
 * old file up and continues with the current defaults.</p>
 */
public class OutdatedDataException extends DataLoadException {

    private static final long serialVersionUID = 1L;

    public OutdatedDataException(String userMessage) {
        super(userMessage);
    }
}
