package com.hrms.ui;

import com.hrms.exception.AppException;
import com.hrms.model.BloodGroup;
import com.hrms.model.Gender;
import com.hrms.model.Patient;
import com.hrms.model.PatientRegistration;
import com.hrms.model.User;
import com.hrms.service.AuthService;
import com.hrms.util.Session;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Welcome menu handling login, patient self-registration, forced password change,
 * and role-based routing (M1, FR-1.1 to FR-1.5, FR-2.4).
 */
public class AuthMenu {

    private static final Logger LOG = Logger.getLogger(AuthMenu.class.getName());

    private final ConsoleIO io;
    private final AuthService authService;
    private final AdminMenu adminMenu;
    private Runnable doctorMenuHandler;
    private Runnable patientMenuHandler;

    public AuthMenu(ConsoleIO io, AuthService authService, AdminMenu adminMenu) {
        this.io = io;
        this.authService = authService;
        this.adminMenu = adminMenu;
    }

    public void setDoctorMenuHandler(Runnable doctorMenuHandler) {
        this.doctorMenuHandler = doctorMenuHandler;
    }

    public void setPatientMenuHandler(Runnable patientMenuHandler) {
        this.patientMenuHandler = patientMenuHandler;
    }

    public void start() {
        while (true) {
            io.printHeader("HEALTH RECORDS MANAGEMENT SYSTEM");
            io.println("1. Login");
            io.println("2. Register as Patient");
            io.println("0. Exit");
            int choice = io.readChoice("Choice: ", 0, 2);
            try {
                switch (choice) {
                    case 1 -> handleLogin();
                    case 2 -> handleSelfRegister();
                    case 0 -> {
                        io.println("Goodbye.");
                        return;
                    }
                }
            } catch (AppException e) {
                io.println("Error: " + e.getMessage());
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Unexpected error in AuthMenu", e);
                io.println("Operation failed, please try again");
            }
        }
    }

    private void handleLogin() {
        String username = io.readString("Username", true, 30);
        char[] password = io.readPassword("Password");
        User user;
        try {
            user = authService.login(username, password);
        } finally {
            Arrays.fill(password, '\0');
        }
        io.println("Welcome, " + user.getUsername() + " (" + user.getRole() + ").");

        if (user.isMustChangePassword()) {
            io.println("You must change your password before continuing.");
            forcePasswordChange(user);
        }

        switch (user.getRole()) {
            case ADMIN -> adminMenu.show();
            case DOCTOR -> {
                if (doctorMenuHandler != null) {
                    doctorMenuHandler.run();
                } else {
                    io.println("Doctor menu is not yet available.");
                    authService.logout();
                }
            }
            case PATIENT -> {
                if (patientMenuHandler != null) {
                    patientMenuHandler.run();
                } else {
                    io.println("Patient menu is not yet available.");
                    authService.logout();
                }
            }
        }
    }

    private void forcePasswordChange(User user) {
        while (true) {
            char[] current = io.readPassword("Current Password");
            char[] next = io.readPassword("New Password");
            try {
                authService.changePassword(user, user.getUserId(), current, next);
                io.println("Password changed successfully.");
                return;
            } catch (AppException e) {
                io.println("Error: " + e.getMessage());
            } finally {
                Arrays.fill(current, '\0');
                Arrays.fill(next, '\0');
            }
        }
    }

    private void handleSelfRegister() {
        io.printHeader("PATIENT REGISTRATION");
        PatientRegistration reg = new PatientRegistration();
        reg.setFullName(io.readString("Full Name", true, 100));
        reg.setDateOfBirth(io.readDate("Date of Birth", true, false));
        io.println("Gender: 1. MALE | 2. FEMALE | 3. OTHER");
        int g = io.readChoice("Choice: ", 1, 3);
        reg.setGender(Gender.values()[g - 1]);
        String bg = io.readString("Blood Group (A+, A-, B+, B-, AB+, AB-, O+, O-, UNKNOWN; blank for UNKNOWN)",
                false, 10);
        reg.setBloodGroup(BloodGroup.fromCode(bg));
        reg.setPhone(io.readString("Phone", true, 16));
        reg.setAddress(io.readString("Address (optional)", false, 255));
        reg.setEmergencyContactName(io.readString("Emergency Contact Name (optional)", false, 100));
        reg.setEmergencyContactPhone(io.readString("Emergency Contact Phone (optional)", false, 16));
        reg.setEmail(io.readString("Email", true, 100));
        reg.setUsername(io.readString("Username", true, 30));
        char[] password = io.readPassword("Password");
        reg.setPassword(password);

        try {
            Patient patient = authService.selfRegisterPatient(reg);
            io.println("Registration successful! Your Patient ID is: " + patient.getPatientCode());
            Session.clear();
        } finally {
            Arrays.fill(password, '\0');
        }
    }
}
