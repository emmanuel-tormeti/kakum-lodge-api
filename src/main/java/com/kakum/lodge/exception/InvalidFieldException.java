package com.kakum.lodge.exception;

/**
 * A request value that passed Bean Validation but breaks a rule.
 * Answered with 400 and a body naming the field.
 */
public class InvalidFieldException extends RuntimeException {

    private final String field;

    public InvalidFieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() { return field; }
}
