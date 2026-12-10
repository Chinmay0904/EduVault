package com.studentrecords.exception;

/** A student with the same email address already exists (case-insensitive). */
public class DuplicateEmailException extends BusinessValidationException {

    public DuplicateEmailException(String email) {
        super("email", "Email address '" + email + "' is already registered to another student.");
    }
}
