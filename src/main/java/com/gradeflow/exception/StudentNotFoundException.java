package com.gradeflow.exception;

/** Thrown when an operation refers to a roll number that does not exist. */
public class StudentNotFoundException extends GradeFlowException {

    private static final long serialVersionUID = 1L;

    private final int rollNumber;

    public StudentNotFoundException(int rollNumber) {
        super("No student with roll number " + rollNumber + " exists. It may have been deleted.");
        this.rollNumber = rollNumber;
    }

    public int getRollNumber() {
        return rollNumber;
    }
}
