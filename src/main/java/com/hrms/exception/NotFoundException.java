package com.hrms.exception;

/**
 * Thrown when a requested entity does not exist.
 */
public class NotFoundException extends AppException {

    public NotFoundException(String message) {
        super(message);
    }
}
