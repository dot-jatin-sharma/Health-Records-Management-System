package com.hrms.util;

import com.hrms.model.User;

/**
 * Holds the currently authenticated user and role-specific profile ID (Section 2.4).
 */
public final class Session {

    private static User currentUser;
    private static Integer doctorId;
    private static Integer patientId;

    private Session() {}

    public static void set(User user, Integer docId, Integer patId) {
        currentUser = user;
        doctorId = docId;
        patientId = patId;
    }

    public static User currentUser() {
        return currentUser;
    }

    public static int currentDoctorId() {
        if (doctorId == null) {
            throw new IllegalStateException("No doctor profile in session.");
        }
        return doctorId;
    }

    public static int currentPatientId() {
        if (patientId == null) {
            throw new IllegalStateException("No patient profile in session.");
        }
        return patientId;
    }

    public static boolean isLoggedIn() {
        return currentUser != null;
    }

    public static void clear() {
        currentUser = null;
        doctorId = null;
        patientId = null;
    }
}
