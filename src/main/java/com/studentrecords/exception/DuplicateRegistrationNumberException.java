package com.studentrecords.exception;

/** A student with the same registration number already exists. */
public class DuplicateRegistrationNumberException extends BusinessValidationException {

    public DuplicateRegistrationNumberException(String registrationNumber) {
        super("registrationNumber",
                "Registration number '" + registrationNumber + "' is already assigned to another student.");
    }
}
