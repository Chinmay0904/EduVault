package com.studentrecords.exception;

/** A search or filter parameter has an unsupported value. */
public class InvalidFilterException extends ApplicationException {

    public InvalidFilterException(String message) {
        super(message);
    }
}
