package com.hrms.exception;

/**
 * Thrown when a user lacks role or consent permission (BR-05, BR-08, BR-14).
 */
public class AccessDeniedException extends AppException {

    public AccessDeniedException(String message) {
        super(message);
    }
}
