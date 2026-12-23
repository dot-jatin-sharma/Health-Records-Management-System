package com.hrms.service;

import com.hrms.dao.PatientDao;
import com.hrms.dao.UserDao;
import com.hrms.exception.DuplicateException;
import com.hrms.exception.NotFoundException;
import com.hrms.model.AuditAction;
import com.hrms.model.ContactUpdate;
import com.hrms.model.Patient;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.util.Tx;
import com.hrms.util.Validator;
import java.util.ArrayList;
import java.util.List;

/**
 * Patient profile lookup, search, and contact updates (M3, M7, FR-3.1, FR-3.2, FR-7.1, BR-12).
 */
public class PatientService {

    private final PatientDao patientDao;
    private final UserDao userDao;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;

    public PatientService(PatientDao patientDao, UserDao userDao,
                          AuditService auditService, AccessPolicy accessPolicy) {
        this.patientDao = patientDao;
        this.userDao = userDao;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
    }

    /**
     * Retrieves a patient by unique PAT-xxxxxx code (FR-3.3).
     */
    public Patient getByCode(String code) {
        String trimmed = Validator.validateRequiredText(code, "Patient ID", 15);
        return patientDao.findByCode(trimmed)
                .orElseThrow(() -> new NotFoundException("No matching record found."));
    }

    /**
     * Retrieves a patient by internal ID (FR-3.1).
     */
    public Patient getById(int patientId) {
        return patientDao.findById(patientId)
                .orElseThrow(() -> new NotFoundException("No matching record found."));
    }

    /**
     * Searches patients by exact code, partial name, or partial phone for doctors (FR-7.1, A11).
     */
    public List<Patient> search(User actingUser, int doctorId, String text) {
        accessPolicy.requireRole(actingUser, Role.DOCTOR);
        return patientDao.search(text);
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
            throw new com.hrms.exception.AccessDeniedException("You can update only your own profile.");
        }

        String email = Validator.validateEmail(update.getEmail());
        String phone = Validator.validatePhone(update.getPhone(), true);
        String address = Validator.validateOptionalText(update.getAddress(), "Address", 255);
        String ecName = Validator.validateOptionalText(update.getEmergencyContactName(), "Emergency contact name", 100);
        String ecPhone = Validator.validatePhone(update.getEmergencyContactPhone(), false);

        if (userDao.existsByEmail(email, actingUser.getUserId())) {
            throw new DuplicateException("Email '" + email + "' is already registered.");
        }

        List<String> changed = new ArrayList<>();
        changed.add("email");
        changed.add("phone");
        if (address != null) changed.add("address");
        if (ecName != null) changed.add("emergency_contact_name");
        if (ecPhone != null) changed.add("emergency_contact_phone");

        Tx.run(conn -> {
            userDao.updateEmail(conn, actingUser.getUserId(), email);
            patientDao.updateContact(conn, patientId, phone, address, ecName, ecPhone);
            auditService.recordInTx(conn, actingUser.getUserId(), patientId, AuditAction.PROFILE_UPDATED,
                    "patient", patientId, String.join(",", changed));
            return null;
        });
    }
}
