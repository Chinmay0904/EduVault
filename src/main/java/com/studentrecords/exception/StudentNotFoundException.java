package com.studentrecords.exception;

/** Requested student record does not exist. */
public class StudentNotFoundException extends ApplicationException {

    private final long studentId;

    public StudentNotFoundException(long studentId) {
        super("No student record was found for id " + studentId + ".");
        this.studentId = studentId;
    }

    public long getStudentId() {
        return studentId;
    }
}
