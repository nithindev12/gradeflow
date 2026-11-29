package com.gradeflow.exception;

/**
 * Thrown when a roll number is already taken, or was used by a student who has
 * since been deleted. Roll numbers are never reused.
 */
public class DuplicateRollNumberException extends DataAccessException {

    private static final long serialVersionUID = 1L;

    private final int rollNumber;

    public DuplicateRollNumberException(int rollNumber) {
        super("Roll number " + rollNumber + " has already been used. Roll numbers are never reused.");
        this.rollNumber = rollNumber;
    }

    public int getRollNumber() {
        return rollNumber;
    }
}
