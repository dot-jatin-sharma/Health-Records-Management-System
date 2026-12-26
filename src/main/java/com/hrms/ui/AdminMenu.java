package com.hrms.ui;

import com.hrms.exception.AppException;
import com.hrms.model.AuditCounts;
import com.hrms.model.BloodGroup;
import com.hrms.model.Doctor;
import com.hrms.model.DoctorRegistration;
import com.hrms.model.Gender;
import com.hrms.model.Patient;
import com.hrms.model.PatientRegistration;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.service.AuditService;
import com.hrms.service.AuthService;
import com.hrms.service.UserService;
import com.hrms.util.DateUtil;
import com.hrms.util.Session;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Administrator console menu (M2, M8, Section 7.2).
 */
public class AdminMenu {

    private static final Logger LOG = Logger.getLogger(AdminMenu.class.getName());

    private final ConsoleIO io;
    private final UserService userService;
    private final AuditService auditService;
    private final AuthService authService;

    public AdminMenu(ConsoleIO io, UserService userService, AuditService auditService, AuthService authService) {
        this.io = io;
        this.userService = userService;
        this.auditService = auditService;
        this.authService = authService;
    }

    public void show() {
        while (true) {
            io.printHeader("ADMIN MENU");
            io.println("1. Manage Users");
            io.println("2. View Audit Log");
            io.println("3. Change Password");
            io.println("0. Logout");
            int choice = io.readChoice("Choice: ", 0, 3);
            try {
                switch (choice) {
                    case 1 -> manageUsers();
                    case 2 -> viewAuditLog();
                    case 3 -> changePassword();
                    case 0 -> {
                        authService.logout();
                        return;
                    }
                }
            } catch (AppException e) {
                io.println("Error: " + e.getMessage());
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Unexpected error in AdminMenu", e);
                io.println("Operation failed, please try again");
            }
        }
    }

    private void manageUsers() {
        while (true) {
            io.printHeader("MANAGE USERS");
            io.println("1. Create Doctor");
            io.println("2. Create Patient");
            io.println("3. List or Search Users");
            io.println("4. Activate or Deactivate User");
            io.println("5. Reset Password");
            io.println("0. Back");
            int choice = io.readChoice("Choice: ", 0, 5);
            try {
                switch (choice) {
                    case 1 -> createDoctor();
                    case 2 -> createPatient();
                    case 3 -> searchUsers();
                    case 4 -> toggleActive();
                    case 5 -> resetPassword();
                    case 0 -> { return; }
                }
            } catch (AppException e) {
                io.println("Error: " + e.getMessage());
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Unexpected error in Manage Users", e);
                io.println("Operation failed, please try again");
            }
        }
    }

    private void createDoctor() {
        io.printHeader("CREATE DOCTOR");
        DoctorRegistration reg = new DoctorRegistration();
        reg.setFullName(io.readString("Full Name", true, 100));
        reg.setSpecialization(io.readString("Specialization", true, 100));
        reg.setLicenseNumber(io.readString("License Number", true, 50));
        reg.setPhone(io.readString("Phone (optional)", false, 16));
        reg.setEmail(io.readString("Email", true, 100));
        reg.setUsername(io.readString("Username", true, 30));
        char[] password = io.readPassword("Temporary Password");
        reg.setPassword(password);
        try {
            Doctor doc = userService.createDoctor(Session.currentUser(), reg);
            io.println("Doctor created. ID: " + doc.getDoctorId() + ", Name: " + doc.getFullName());
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private void createPatient() {
        io.printHeader("CREATE PATIENT");
        PatientRegistration reg = new PatientRegistration();
        reg.setFullName(io.readString("Full Name", true, 100));
        reg.setDateOfBirth(io.readDate("Date of Birth", true, false));
        reg.setGender(readGender());
        reg.setBloodGroup(readBloodGroup());
        reg.setPhone(io.readString("Phone", true, 16));
        reg.setAddress(io.readString("Address (optional)", false, 255));
        reg.setEmergencyContactName(io.readString("Emergency Contact Name (optional)", false, 100));
        reg.setEmergencyContactPhone(io.readString("Emergency Contact Phone (optional)", false, 16));
        reg.setEmail(io.readString("Email", true, 100));
        reg.setUsername(io.readString("Username", true, 30));
        char[] password = io.readPassword("Temporary Password");
        reg.setPassword(password);
        try {
            Patient pat = userService.createPatient(Session.currentUser(), reg);
            io.println("Patient created. Patient ID: " + pat.getPatientCode());
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private void searchUsers() {
        String query = io.readString("Search text (blank for all)", false, 50);
        String[] headers = {"ID", "Username", "Role", "Email", "Active", "Last Login"};
        Pager.browse(io, "USERS", headers,
                page -> userService.search(Session.currentUser(), query, page),
                u -> new String[]{
                        String.valueOf(u.getUserId()),
                        u.getUsername(),
                        u.getRole().name(),
                        u.getEmail(),
                        u.isActive() ? "YES" : "NO",
                        DateUtil.formatDateTime(u.getLastLogin())
                });
    }

    private void toggleActive() {
        int userId = io.readInt("User ID", 1, Integer.MAX_VALUE, true);
        io.println("1. Activate | 2. Deactivate | 0. Cancel");
        int action = io.readChoice("Choice: ", 0, 2);
        if (action == 0) {
            return;
        }
        boolean activate = action == 1;
        if (!activate && !io.confirm("Deactivate user " + userId + "?")) {
            return;
        }
        userService.setActive(Session.currentUser(), userId, activate);
        io.println("User " + userId + (activate ? " activated." : " deactivated."));
    }

    private void resetPassword() {
        int userId = io.readInt("User ID", 1, Integer.MAX_VALUE, true);
        if (!io.confirm("Reset password for user " + userId + "?")) {
            return;
        }
        String temp = userService.resetPassword(Session.currentUser(), userId);
        io.println("Temporary password (share securely with user): " + temp);
    }

    private void viewAuditLog() {
        while (true) {
            io.printHeader("VIEW AUDIT LOG");
            io.println("1. Filter and Browse");
            io.println("2. Basic Counts");
            io.println("0. Back");
            int choice = io.readChoice("Choice: ", 0, 2);
            try {
                switch (choice) {
                    case 1 -> filterAuditLog();
                    case 2 -> showCounts();
                    case 0 -> { return; }
                }
            } catch (AppException e) {
                io.println("Error: " + e.getMessage());
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Unexpected error in View Audit Log", e);
                io.println("Operation failed, please try again");
            }
        }
    }

    private void filterAuditLog() {
        Integer userId = io.readInt("Filter User ID", 1, Integer.MAX_VALUE, false);
        String action = io.readString("Filter Action (optional)", false, 50);
        LocalDate from = io.readDate("From Date", false, true);
        LocalDate to = io.readDate("To Date", false, true);
        String[] headers = {"Time", "User", "Action", "Entity", "PatientID", "Details"};
        Pager.browse(io, "AUDIT LOG", headers,
                page -> auditService.filter(Session.currentUser(), userId, action, from, to, page),
                a -> new String[]{
                        DateUtil.formatDateTime(a.getCreatedAt()),
                        a.getActorName() != null ? a.getActorName() : "-",
                        a.getAction(),
                        a.getEntityType() != null ? a.getEntityType() + "#" + a.getEntityId() : "-",
                        a.getPatientId() != null ? String.valueOf(a.getPatientId()) : "-",
                        a.getDetails() != null ? a.getDetails() : ""
                });
    }

    private void showCounts() {
        AuditCounts counts = auditService.counts(Session.currentUser());
        io.printHeader("SYSTEM COUNTS");
        for (Role role : Role.values()) {
            io.println(role.name() + " users: " + counts.getUsersByRole().getOrDefault(role, 0));
        }
        io.println("Visits this month: " + counts.getVisitsThisMonth());
        io.println("Emergency accesses this month: " + counts.getEmergencyAccessesThisMonth());
    }

    private void changePassword() {
        char[] current = io.readPassword("Current Password");
        char[] next = io.readPassword("New Password");
        try {
            User currentUser = Session.currentUser();
            authService.changePassword(currentUser, currentUser.getUserId(), current, next);
            io.println("Password updated.");
        } finally {
            Arrays.fill(current, '\0');
            Arrays.fill(next, '\0');
        }
    }

    private Gender readGender() {
        io.println("Gender: 1. MALE | 2. FEMALE | 3. OTHER");
        int g = io.readChoice("Choice: ", 1, 3);
        return Gender.values()[g - 1];
    }

    private BloodGroup readBloodGroup() {
        String raw = io.readString("Blood Group (A+, A-, B+, B-, AB+, AB-, O+, O-, UNKNOWN; blank for UNKNOWN)",
                false, 10);
        return BloodGroup.fromCode(raw);
    }
}
