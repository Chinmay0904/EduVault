package com.studentrecords.exception;

/** No attempt exists for this id, or it does not belong to the signed-in student. */
public class QuizAttemptNotFoundException extends ApplicationException {

    public QuizAttemptNotFoundException() {
        super("That quiz attempt was not found.");
    }
}
