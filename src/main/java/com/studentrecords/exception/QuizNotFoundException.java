package com.studentrecords.exception;

/** Requested quiz or question does not exist. */
public class QuizNotFoundException extends ApplicationException {

    public QuizNotFoundException(String message) {
        super(message);
    }
}
