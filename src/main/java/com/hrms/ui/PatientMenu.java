package com.hrms.ui;

import com.hrms.exception.AppException;
import com.hrms.model.AccessGrant;
import com.hrms.model.ContactUpdate;
import com.hrms.model.Doctor;
import com.hrms.model.Patient;
import com.hrms.model.User;
import com.hrms.service.AuditService;
import com.hrms.service.AuthService;
import com.hrms.service.ConsentService;
import com.hrms.service.PatientService;
import com.hrms.util.DateUtil;
import com.hrms.util.Session;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Patient console menu (M3, M4, M7, M8, Section 7.2).
 */
public class PatientMenu {

    private static final Logger LOG = Logger.getLogger(PatientMenu.class.getName());

    private final ConsoleIO io;
    private final PatientService patientService;
    private final ConsentService consentService;
    private final AuditService auditService;
    private final AuthService authService;
    private Runnable summaryViewHandler;
    private Runnable visitsViewHandler;
    private Runnable labsVaccinationsViewHandler;
    private Runnable allergiesConditionsViewHandler;

    public PatientMenu(ConsoleIO io, PatientService patientService, ConsentService consentService,
                       AuditService auditService, AuthService authService) {
        this.io = io;
        this.patientService = patientService;
        this.consentService = consentService;
        this.auditService = auditService;
        this.authService = authService;
    }

    public void setSummaryHandlers(Runnable summary, Runnable visits, Runnable labsVacc, Runnable allergiesCond) {
        this.summaryViewHandler = summary;
        this.visitsViewHandler = visits;
        this.labsVaccinationsViewHandler = labsVacc;
        this.allergiesConditionsViewHandler = allergiesCond;
    }

    public void show() {
        while (true) {
            io.printHeader("PATIENT MENU");
            io.println("1. My Profile");
            io.println("2. My Health Summary");
            io.println("3. Visits, Diagnoses, Prescriptions");
            io.println("4. Labs and Vaccinations");
            io.println("5. Allergies and Conditions");
            io.println("6. Manage Doctor Access");
            io.println("7. Who Accessed My Records");
            io.println("8. Change Password");
            io.println("0. Logout");
            int choice = io.readChoice("Choice: ", 0, 8);
            try {
                switch (choice) {
                    case 1 -> myProfile();
                    case 2 -> runOrNotice(summaryViewHandler);
                    case 3 -> runOrNotice(visitsViewHandler);
                    case 4 -> runOrNotice(labsVaccinationsViewHandler);
                    case 5 -> runOrNotice(allergiesConditionsViewHandler);
                    case 6 -> manageDoctorAccess();
                    case 7 -> whoAccessedMyRecords();
                    case 8 -> changePassword();
                    case 0 -> {
                        authService.logout();
                        return;
                    }
                }
            } catch (AppException e) {
                io.println("Error: " + e.getMessage());
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Unexpected error in PatientMenu", e);
                io.println("Operation failed, please try again");
            }
        }
    }

    private void runOrNotice(Runnable handler) {
        if (handler != null) {
            handler.run();
        } else {
            io.println("This view will be available in Phase 6.");
        }
    }

    private void myProfile() {
        Patient p = patientService.getById(Session.currentUser(), Session.currentPatientId());
        io.printHeader("MY PROFILE");
        io.println("Patient ID  : " + p.getPatientCode());
        io.println("Name        : " + p.getFullName());
        io.println("Date of Birth: " + DateUtil.formatDate(p.getDateOfBirth())
                + " (Age: " + DateUtil.calculateAge(p.getDateOfBirth()) + ")");
        io.println("Gender      : " + p.getGender());
        io.println("Blood Group : " + p.getBloodGroup());
        io.println("Email       : " + p.getEmail());
        io.println("Phone       : " + p.getPhone());
        io.println("Address     : " + (p.getAddress() != null ? p.getAddress() : "-"));
        io.println("Emergency   : " + (p.getEmergencyContactName() != null ? p.getEmergencyContactName() : "-")
                + " (" + (p.getEmergencyContactPhone() != null ? p.getEmergencyContactPhone() : "-") + ")");

        if (io.confirm("Update contact details?")) {
            ContactUpdate upd = new ContactUpdate();
            upd.setEmail(io.readString("Email", true, 100));
            upd.setPhone(io.readString("Phone", true, 16));
            upd.setAddress(io.readString("Address (optional)", false, 255));
            upd.setEmergencyContactName(io.readString("Emergency Contact Name (optional)", false, 100));
            upd.setEmergencyContactPhone(io.readString("Emergency Contact Phone (optional)", false, 16));
            patientService.updateContact(Session.currentUser(), p.getPatientId(), upd);
            Session.currentUser().setEmail(upd.getEmail().trim());
            io.println("Contact details updated.");
        }
    }

    private void manageDoctorAccess() {
        while (true) {
            io.printHeader("MANAGE DOCTOR ACCESS");
            io.println("1. Grant Access");
            io.println("2. Revoke Access");
            io.println("3. List Grants");
            io.println("0. Back");
            int choice = io.readChoice("Choice: ", 0, 3);
            try {
                switch (choice) {
                    case 1 -> grantAccess();
                    case 2 -> revokeAccess();
                    case 3 -> listGrants();
                    case 0 -> { return; }
                }
            } catch (AppException e) {
                io.println("Error: " + e.getMessage());
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Unexpected error in Manage Doctor Access", e);
                io.println("Operation failed, please try again");
            }
        }
    }

    private void grantAccess() {
        String query = io.readString("Search doctor by name or specialization (blank for all)", false, 100);
        List<Doctor> doctors = consentService.searchActiveDoctors(Session.currentUser(), query);
        if (doctors.isEmpty()) {
            io.println("No active doctors found.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (int i = 0; i < doctors.size(); i++) {
            Doctor d = doctors.get(i);
            rows.add(new String[]{String.valueOf(i + 1), d.getFullName(), d.getSpecialization(), d.getLicenseNumber()});
        }
        TablePrinter.print(io, new String[]{"#", "Doctor", "Specialization", "License"}, rows);
        int idx = io.readChoice("Select doctor (0 to cancel): ", 0, doctors.size());
        if (idx == 0) {
            return;
        }
        Doctor selected = doctors.get(idx - 1);
        LocalDate expiryDate = io.readDate("Expiry Date (leave blank for no expiry / Never)", false, true);
        LocalDateTime expiresAt = expiryDate != null ? expiryDate.atTime(23, 59, 59) : null;
        consentService.grant(Session.currentUser(), Session.currentPatientId(), selected.getDoctorId(), expiresAt);
        io.println("Access granted to " + selected.getFullName() + ".");
    }

    private void revokeAccess() {
        LocalDateTime now = LocalDateTime.now();
        List<AccessGrant> active = consentService.listGrants(Session.currentUser(), Session.currentPatientId())
                .stream()
                .filter(g -> g.isActiveAt(now))
                .toList();
        if (active.isEmpty()) {
            io.println("No active grants to revoke.");
            return;
        }
        printGrantTable(active);
        int idx = io.readChoice("Select grant # to revoke (0 to cancel): ", 0, active.size());
        if (idx == 0) {
            return;
        }
        AccessGrant selected = active.get(idx - 1);
        if (io.confirm("Revoke access for " + selected.getDoctorName() + "?")) {
            consentService.revoke(Session.currentUser(), Session.currentPatientId(), selected.getGrantId());
            io.println("Access revoked. Existing clinical entries remain.");
        }
    }

    private void listGrants() {
        List<AccessGrant> grants = consentService.listGrants(Session.currentUser(), Session.currentPatientId());
        printGrantTable(grants);
    }

    private void printGrantTable(List<AccessGrant> grants) {
        LocalDateTime now = LocalDateTime.now();
        List<String[]> rows = new ArrayList<>();
        for (int i = 0; i < grants.size(); i++) {
            AccessGrant g = grants.get(i);
            rows.add(new String[]{
                    String.valueOf(i + 1),
                    g.getDoctorName(),
                    g.getGrantType().name(),
                    g.getStatusLabel(now),
                    DateUtil.formatDateTime(g.getGrantedAt()),
                    g.getExpiresAt() != null ? DateUtil.formatDateTime(g.getExpiresAt()) : "Never",
                    g.getReason() != null ? g.getReason() : ""
            });
        }
        TablePrinter.print(io, new String[]{"#", "Doctor", "Type", "Status", "Granted", "Expires", "Reason"}, rows);
    }

    private void whoAccessedMyRecords() {
        int patientId = Session.currentPatientId();
        String[] headers = {"Time", "Doctor", "Action", "Details"};
        Pager.browse(io, "WHO ACCESSED MY RECORDS", headers,
                page -> auditService.accessLogForPatient(Session.currentUser(), patientId, page),
                a -> new String[]{
                        DateUtil.formatDateTime(a.getCreatedAt()),
                        a.getActorName() != null ? a.getActorName() : "-",
                        a.getAction(),
                        a.getDetails() != null ? a.getDetails() : ""
                });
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
}
