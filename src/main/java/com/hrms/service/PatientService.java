package com.hrms.service;

import com.hrms.dao.DoctorDao;
import com.hrms.dao.PatientDao;
import com.hrms.dao.UserDao;
import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.NotFoundException;
import com.hrms.model.AuditAction;
import com.hrms.model.ContactUpdate;
import com.hrms.model.Doctor;
import com.hrms.model.Patient;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.util.TxRunner;
import com.hrms.util.Validator;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Patient profile lookup, search, and contact updates (M3, M7, FR-3.1, FR-3.2, FR-7.1, BR-12).
 */
public class PatientService {

    private final PatientDao patientDao;
    private final DoctorDao doctorDao;
    private final UserDao userDao;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;
    private final TxRunner txRunner;

    public PatientService(PatientDao patientDao, DoctorDao doctorDao, UserDao userDao,
                          AuditService auditService, AccessPolicy accessPolicy, TxRunner txRunner) {
        this.patientDao = patientDao;
        this.doctorDao = doctorDao;
        this.userDao = userDao;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
        this.txRunner = txRunner;
    }

    /**
     * Retrieves a patient by unique PAT-xxxxxx code after verifying read authorization (FR-3.3, BR-05).
     */
    public Patient getByCode(User actingUser, String code) {
        requireActingUser(actingUser);
        String trimmed = Validator.validateRequiredText(code, "Patient ID", 15);
        Patient patient = patientDao.findByCode(trimmed)
                .orElseThrow(() -> new NotFoundException("No matching record found."));
        authorizeRead(actingUser, patient);
        return patient;
    }

    /**
     * Retrieves a patient by internal ID after verifying read authorization (FR-3.1, BR-05).
     */
    public Patient getById(User actingUser, int patientId) {
        requireActingUser(actingUser);
        Patient patient = patientDao.findById(patientId)
                .orElseThrow(() -> new NotFoundException("No matching record found."));
        authorizeRead(actingUser, patient);
        return patient;
    }

    /**
     * Looks up a patient by exact code for a doctor without requiring an active grant,
     * returning only non-sensitive summary fields (FR-7.1, A11).
     */
    public Patient findMinimalByCode(User actingUser, int doctorId, String code) {
        accessPolicy.requireRole(actingUser, Role.DOCTOR);
        Doctor ownDoctor = doctorDao.findByUserId(actingUser.getUserId())
                .orElseThrow(() -> new AccessDeniedException("Doctor profile not found."));
        if (ownDoctor.getDoctorId() != doctorId) {
            throw new AccessDeniedException("Doctor ID does not match the logged-in user.");
        }
        String trimmed = Validator.validateRequiredText(code, "Patient ID", 15);
        Patient patient = patientDao.findByCode(trimmed)
                .orElseThrow(() -> new NotFoundException("No matching record found."));
        return sanitizeForSearch(patient);
    }

    /**
     * Searches patients by exact code, partial name, or partial phone for doctors,
     * returning only non-sensitive summary fields (FR-7.1, A11).
     */
    public List<Patient> search(User actingUser, int doctorId, String text) {
        accessPolicy.requireRole(actingUser, Role.DOCTOR);
        Doctor ownDoctor = doctorDao.findByUserId(actingUser.getUserId())
                .orElseThrow(() -> new AccessDeniedException("Doctor profile not found."));
        if (ownDoctor.getDoctorId() != doctorId) {
            throw new AccessDeniedException("Doctor ID does not match the logged-in user.");
        }
        return patientDao.search(text).stream()
                .map(this::sanitizeForSearch)
                .toList();
    }

    /**
     * Updates a patient's editable contact fields only (FR-3.2, BR-12).
     * Name, date of birth, and blood group are never modified here.
     */
    public void updateContact(User actingUser, int patientId, ContactUpdate update) {
        accessPolicy.requireRole(actingUser, Role.PATIENT);

        Patient patient = patientDao.findById(patientId)
                .orElseThrow(() -> new NotFoundException("No matching record found."));
        if (patient.getUserId() != actingUser.getUserId()) {
            throw new AccessDeniedException("You can update only your own profile.");
        }

        String email = Validator.validateEmail(update.getEmail());
        String phone = Validator.validatePhone(update.getPhone(), true);
        String address = Validator.validateOptionalText(update.getAddress(), "Address", 255);
        String ecName = Validator.validateOptionalText(update.getEmergencyContactName(), "Emergency contact name", 100);
        String ecPhone = Validator.validatePhone(update.getEmergencyContactPhone(), false);

        String oldEmail = patient.getEmail() != null ? patient.getEmail() : actingUser.getEmail();
        String oldPhone = normalizeOptional(patient.getPhone());
        String oldAddress = normalizeOptional(patient.getAddress());
        String oldEcName = normalizeOptional(patient.getEmergencyContactName());
        String oldEcPhone = normalizeOptional(patient.getEmergencyContactPhone());

        List<String> changed = new ArrayList<>();
        if (!Objects.equals(oldEmail, email)) changed.add("email");
        if (!Objects.equals(oldPhone, phone)) changed.add("phone");
        if (!Objects.equals(oldAddress, address)) changed.add("address");
        if (!Objects.equals(oldEcName, ecName)) changed.add("emergency_contact_name");
        if (!Objects.equals(oldEcPhone, ecPhone)) changed.add("emergency_contact_phone");

        if (changed.isEmpty()) {
            auditService.record(actingUser.getUserId(), patientId, AuditAction.PROFILE_UPDATED,
                    "patient", patientId, "no_fields_changed");
            return;
        }

        txRunner.run(conn -> {
            userDao.updateEmail(conn, actingUser.getUserId(), email);
            patientDao.updateContact(conn, patientId, phone, address, ecName, ecPhone);
            auditService.recordInTx(conn, actingUser.getUserId(), patientId, AuditAction.PROFILE_UPDATED,
                    "patient", patientId, String.join(",", changed));
            return null;
        });
    }

    private void requireActingUser(User actingUser) {
        if (actingUser == null) {
            throw new AccessDeniedException("Authentication required.");
        }
    }

    private void authorizeRead(User actingUser, Patient patient) {
        Role role = actingUser.getRole();
        if (role == Role.ADMIN) {
            return;
        }
        if (role == Role.PATIENT) {
            if (patient.getUserId() != actingUser.getUserId()) {
                throw new AccessDeniedException("You can view only your own profile.");
            }
            return;
        }
        if (role == Role.DOCTOR) {
            Doctor doc = doctorDao.findByUserId(actingUser.getUserId())
                    .orElseThrow(() -> new AccessDeniedException("Doctor profile not found."));
            accessPolicy.requireDoctorAccess(doc.getDoctorId(), patient.getPatientId());
            return;
        }
        throw new AccessDeniedException("Not allowed for your role.");
    }

    private Patient sanitizeForSearch(Patient source) {
        Patient sanitized = new Patient();
        sanitized.setPatientId(source.getPatientId());
        sanitized.setPatientCode(source.getPatientCode());
        sanitized.setFullName(source.getFullName());
        sanitized.setDateOfBirth(source.getDateOfBirth());
        sanitized.setEmail(null);
        sanitized.setPhone(null);
        sanitized.setAddress(null);
        sanitized.setEmergencyContactName(null);
        sanitized.setEmergencyContactPhone(null);
        return sanitized;
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
