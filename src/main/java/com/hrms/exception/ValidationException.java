package com.hrms.exception;

/**
 * Thrown when user-supplied input fails validation rules (Section 10.1).
 */
public class ValidationException extends AppException {

    public ValidationException(String message) {
        super(message);
    }
}
