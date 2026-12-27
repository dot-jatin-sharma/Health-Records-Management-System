package com.hrms.exception;

/**
 * Base unchecked exception for all domain and application errors.
 */
public class AppException extends RuntimeException {

    public AppException(String message) {
        super(message);
    }

    public AppException(String message, Throwable cause) {
        super(message, cause);
    }
}
