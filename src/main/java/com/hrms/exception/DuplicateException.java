package com.hrms.exception;

/**
 * Thrown when a unique constraint (username, email, license, active grant) is violated (BR-01, T1).
 */
public class DuplicateException extends AppException {

    public DuplicateException(String message) {
        super(message);
    }
}
