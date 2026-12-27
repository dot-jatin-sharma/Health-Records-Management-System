package com.hrms.model;

import com.hrms.exception.ValidationException;

/**
 * Blood group values matching the database ENUM('A+','A-','B+','B-','AB+','AB-','O+','O-','UNKNOWN').
 */
public enum BloodGroup {
    A_POS("A+"),
    A_NEG("A-"),
    B_POS("B+"),
    B_NEG("B-"),
    AB_POS("AB+"),
    AB_NEG("AB-"),
    O_POS("O+"),
    O_NEG("O-"),
    UNKNOWN("UNKNOWN");

    private final String code;

    BloodGroup(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public static BloodGroup fromCode(String value) {
        if (value == null || value.isBlank()) {
            return UNKNOWN;
        }
        String normalized = value.trim().toUpperCase();
        for (BloodGroup bg : values()) {
            if (bg.code.equals(normalized) || bg.name().equals(normalized)) {
                return bg;
            }
        }
        throw new ValidationException("Invalid blood group: " + value);
    }

    @Override
    public String toString() {
        return code;
    }
}
