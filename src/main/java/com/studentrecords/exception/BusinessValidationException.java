package com.studentrecords.exception;

/**
 * Validation failure discovered in the service layer (uniqueness, reference data,
 * cross-field rules). Carries the form field name so the controller can attach the
 * message to the right input.
 */
public class BusinessValidationException extends ApplicationException {

    private final String field;

    public BusinessValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
