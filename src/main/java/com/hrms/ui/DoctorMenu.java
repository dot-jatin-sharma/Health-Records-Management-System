package com.hrms.ui;

import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.AppException;
import com.hrms.exception.NotFoundException;
import com.hrms.model.Patient;
import com.hrms.model.User;
import com.hrms.service.AccessPolicy;
import com.hrms.service.AuthService;
import com.hrms.service.ConsentService;
import com.hrms.service.PatientService;
import com.hrms.util.DateUtil;
import com.hrms.util.Session;
import com.hrms.util.Validator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Doctor console menu (M4, M5, M7, Section 7.2).
 */
public class DoctorMenu {

    private static final Logger LOG = Logger.getLogger(DoctorMenu.class.getName());

    private final ConsoleIO io;
    private final PatientService patientService;
    private final ConsentService consentService;
    private final AccessPolicy accessPolicy;
    private final AuthService authService;
    private final PatientWorkspaceMenu workspaceMenu;

    public DoctorMenu(ConsoleIO io, PatientService patientService, ConsentService consentService,
                      AccessPolicy accessPolicy, AuthService authService, PatientWorkspaceMenu workspaceMenu) {
        this.io = io;
        this.patientService = patientService;
        this.consentService = consentService;
        this.accessPolicy = accessPolicy;
        this.authService = authService;
        this.workspaceMenu = workspaceMenu;
    }

    public void show() {
        while (true) {
            io.printHeader("DOCTOR MENU");
            io.println("1. Search Patient");
            io.println("2. My Patients");
            io.println("3. Open Patient");
            io.println("4. Emergency Access");
            io.println("5. Change Password");
            io.println("0. Logout");
            int choice = io.readChoice("Choice: ", 0, 5);
            try {
                switch (choice) {
                    case 1 -> searchPatient();
                    case 2 -> myPatients();
                    case 3 -> openPatientByCode();
                    case 4 -> emergencyAccess();
                    case 5 -> changePassword();
                    case 0 -> {
                        authService.logout();
                        return;
                    }
                }
            } catch (AppException e) {
                io.println("Error: " + e.getMessage());
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Unexpected error in DoctorMenu", e);
                io.println("Operation failed, please try again");
            }
        }
    }

    private void searchPatient() {
        String query = io.readString("Search by Patient ID, name, or phone", true, 100);
        List<Patient> results = patientService.search(Session.currentUser(), Session.currentDoctorId(), query);
        pickAndOpen(results, "SEARCH RESULTS");
    }

    private void myPatients() {
        List<Patient> patients = consentService.myPatients(Session.currentUser(), Session.currentDoctorId());
        pickAndOpen(patients, "MY PATIENTS");
    }

    private void pickAndOpen(List<Patient> patients, String title) {
        io.printHeader(title);
        if (patients.isEmpty()) {
            io.println("No matching patients found.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (int i = 0; i < patients.size(); i++) {
            Patient p = patients.get(i);
            rows.add(new String[]{
                    String.valueOf(i + 1),
                    p.getPatientCode(),
                    p.getFullName(),
                    String.valueOf(DateUtil.calculateAge(p.getDateOfBirth()))
            });
        }
        TablePrinter.print(io, new String[]{"#", "Patient ID", "Name", "Age"}, rows);
        int idx = io.readChoice("Select patient to open (0 to back): ", 0, patients.size());
        if (idx > 0) {
            openWithAccessCheck(patients.get(idx - 1));
        }
    }

    private void openPatientByCode() {
        Patient patient = findPatientByExactCode();
        openWithAccessCheck(patient);
    }

    private void openWithAccessCheck(Patient patient) {
        int doctorId = Session.currentDoctorId();
        try {
            accessPolicy.requireDoctorAccess(doctorId, patient.getPatientId());
            workspaceMenu.open(patient);
        } catch (AccessDeniedException e) {
            io.println(e.getMessage());
            if (io.confirm("Request 24-hour Emergency Access?")) {
                String reason = io.readString("Emergency Reason (min 10 chars)", true, 255);
                consentService.requestEmergency(Session.currentUser(), doctorId, patient.getPatientId(), reason);
                io.println("Emergency access granted for 24 hours and logged.");
                workspaceMenu.open(patient);
            }
        }
    }

    private void emergencyAccess() {
        Patient patient = findPatientByExactCode();
        String reason = io.readString("Emergency Reason (min 10 chars)", true, 255);
        consentService.requestEmergency(
                Session.currentUser(), Session.currentDoctorId(), patient.getPatientId(), reason);
        io.println("Emergency access granted for 24 hours and logged.");
        workspaceMenu.open(patient);
    }

    private Patient findPatientByExactCode() {
        String code = Validator.validateRequiredText(
                io.readString("Patient ID (e.g. PAT-000001)", true, 15), "Patient ID", 15);
        return patientService.search(Session.currentUser(), Session.currentDoctorId(), code).stream()
                .filter(p -> code.equalsIgnoreCase(p.getPatientCode()))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("No matching record found."));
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
