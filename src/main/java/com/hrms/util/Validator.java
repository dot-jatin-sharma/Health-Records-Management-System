package com.hrms.util;

import com.hrms.exception.ValidationException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.regex.Pattern;

/**
 * Input validation rules (Section 10.1, Assumption A3).
 */
public final class Validator {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{4,30}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9]{10,15}$");

    public static final BigDecimal MIN_TEMP_C = new BigDecimal("30.0");
    public static final BigDecimal MAX_TEMP_C = new BigDecimal("45.0");
    public static final int MIN_PULSE = 20;
    public static final int MAX_PULSE = 250;
    public static final int MIN_SYSTOLIC = 50;
    public static final int MAX_SYSTOLIC = 260;
    public static final int MIN_DIASTOLIC = 30;
    public static final int MAX_DIASTOLIC = 150;
    public static final BigDecimal MIN_WEIGHT_KG = new BigDecimal("1.0");
    public static final BigDecimal MAX_WEIGHT_KG = new BigDecimal("500.0");
    public static final BigDecimal MIN_HEIGHT_CM = new BigDecimal("30.0");
    public static final BigDecimal MAX_HEIGHT_CM = new BigDecimal("250.0");

    private Validator() {}

    public static String validateUsername(String username) {
        String trimmed = trimOrNull(username);
        if (trimmed == null || !USERNAME_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("Username must be 4 to 30 characters (letters, digits, underscore).");
        }
        return trimmed;
    }

    public static String validateEmail(String email) {
        String trimmed = trimOrNull(email);
        if (trimmed == null || trimmed.length() > 100 || !EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("Email must be a valid address (max 100 characters).");
        }
        return trimmed;
    }

    public static String validatePhone(String phone, boolean required) {
        String trimmed = trimOrNull(phone);
        if (trimmed == null) {
            if (required) {
                throw new ValidationException("Phone number is required.");
            }
            return null;
        }
        if (!PHONE_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("Phone must be 10 to 15 digits with an optional leading '+'.");
        }
        return trimmed;
    }

    public static void validatePassword(char[] password) {
        if (password == null || password.length < 8) {
            throw new ValidationException("Password must be at least 8 characters.");
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (char c : password) {
            if (Character.isLetter(c)) {
                hasLetter = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            }
        }
        if (!hasLetter || !hasDigit) {
            throw new ValidationException("Password must contain at least one letter and one digit.");
        }
    }

    public static String validateRequiredText(String value, String fieldName, int maxLen) {
        String trimmed = trimOrNull(value);
        if (trimmed == null) {
            throw new ValidationException(fieldName + " is required.");
        }
        if (trimmed.length() > maxLen) {
            throw new ValidationException(fieldName + " must be at most " + maxLen + " characters.");
        }
        return trimmed;
    }

    public static String validateOptionalText(String value, String fieldName, int maxLen) {
        String trimmed = trimOrNull(value);
        if (trimmed != null && trimmed.length() > maxLen) {
            throw new ValidationException(fieldName + " must be at most " + maxLen + " characters.");
        }
        return trimmed;
    }

    public static String validateEmergencyReason(String reason) {
        String trimmed = trimOrNull(reason);
        if (trimmed == null || trimmed.length() < 10) {
            throw new ValidationException("Emergency access reason must be at least 10 characters.");
        }
        if (trimmed.length() > 255) {
            throw new ValidationException("Emergency access reason must be at most 255 characters.");
        }
        return trimmed;
    }

    public static void validateNotFutureDate(LocalDate date, String fieldName) {
        if (date == null) {
            throw new ValidationException(fieldName + " is required.");
        }
        if (date.isAfter(LocalDate.now())) {
            throw new ValidationException(fieldName + " cannot be in the future.");
        }
    }

    public static void validatePrescriptionDates(LocalDate startDate, LocalDate endDate) {
        if (startDate == null) {
            throw new ValidationException("Start date is required.");
        }
        if (endDate != null && endDate.isBefore(startDate)) {
            throw new ValidationException("End date cannot be before start date.");
        }
    }

    public static void validateVitals(BigDecimal tempC, Integer systolic, Integer diastolic,
                                      Integer pulse, BigDecimal weightKg, BigDecimal heightCm) {
        if (tempC != null && (tempC.compareTo(MIN_TEMP_C) < 0 || tempC.compareTo(MAX_TEMP_C) > 0)) {
            throw new ValidationException("Temperature must be between 30.0 and 45.0 C.");
        }
        if (systolic != null && (systolic < MIN_SYSTOLIC || systolic > MAX_SYSTOLIC)) {
            throw new ValidationException("Systolic BP must be between 50 and 260.");
        }
        if (diastolic != null && (diastolic < MIN_DIASTOLIC || diastolic > MAX_DIASTOLIC)) {
            throw new ValidationException("Diastolic BP must be between 30 and 150.");
        }
        if (pulse != null && (pulse < MIN_PULSE || pulse > MAX_PULSE)) {
            throw new ValidationException("Pulse must be between 20 and 250.");
        }
        if (weightKg != null && (weightKg.compareTo(MIN_WEIGHT_KG) < 0 || weightKg.compareTo(MAX_WEIGHT_KG) > 0)) {
            throw new ValidationException("Weight must be between 1.0 and 500.0 kg.");
        }
        if (heightCm != null && (heightCm.compareTo(MIN_HEIGHT_CM) < 0 || heightCm.compareTo(MAX_HEIGHT_CM) > 0)) {
            throw new ValidationException("Height must be between 30.0 and 250.0 cm.");
        }
    }

    private static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
