package com.hrms.service;

import com.hrms.dao.ConsentDao;
import com.hrms.dao.DoctorDao;
import com.hrms.dao.PatientDao;
import com.hrms.dao.UserDao;
import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.DuplicateException;
import com.hrms.exception.NotFoundException;
import com.hrms.exception.ValidationException;
import com.hrms.model.AccessGrant;
import com.hrms.model.AuditAction;
import com.hrms.model.Doctor;
import com.hrms.model.GrantType;
import com.hrms.model.Patient;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.util.DateUtil;
import com.hrms.util.TxRunner;
import com.hrms.util.Validator;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Manages patient-controlled doctor access grants and 24-hour emergency access
 * (M4, FR-4.1, FR-4.2, FR-4.4, BR-06, BR-07, A7, A8).
 */
public class ConsentService {

    private final ConsentDao consentDao;
    private final DoctorDao doctorDao;
    private final PatientDao patientDao;
    private final UserDao userDao;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;
    private final TxRunner txRunner;

    public ConsentService(ConsentDao consentDao, DoctorDao doctorDao, PatientDao patientDao,
                          UserDao userDao, AuditService auditService, AccessPolicy accessPolicy,
                          TxRunner txRunner) {
        this.consentDao = consentDao;
        this.doctorDao = doctorDao;
        this.patientDao = patientDao;
        this.userDao = userDao;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
        this.txRunner = txRunner;
    }

    /**
     * Grants a doctor standard access to the patient's own records (FR-4.1, A8).
     */
    public AccessGrant grant(User actingUser, int patientId, int doctorId, LocalDateTime expiresAt) {
        requireOwnPatient(actingUser, patientId);

        Doctor doctor = doctorDao.findById(doctorId)
                .orElseThrow(() -> new NotFoundException("Doctor not found."));
        User doctorUser = userDao.findById(doctor.getUserId())
                .orElseThrow(() -> new NotFoundException("Doctor account not found."));
        if (!doctorUser.isActive()) {
            throw new ValidationException("Selected doctor account is not active.");
        }
        if (expiresAt != null && !expiresAt.isAfter(LocalDateTime.now())) {
            throw new ValidationException("Expiry date must be in the future.");
        }
        if (consentDao.countActive(doctorId, patientId) > 0) {
            throw new DuplicateException("An active access grant already exists for this doctor.");
        }

        return txRunner.run(conn -> {
            AccessGrant grant = new AccessGrant();
            grant.setPatientId(patientId);
            grant.setDoctorId(doctorId);
            grant.setGrantType(GrantType.STANDARD);
            grant.setExpiresAt(expiresAt);
            int grantId = consentDao.insert(conn, grant);

            String details = "doctorId=" + doctorId + ", grantId=" + grantId
                    + (expiresAt != null ? ", expires=" + DateUtil.formatDateTime(expiresAt) : "");
            auditService.recordInTx(conn, actingUser.getUserId(), patientId, AuditAction.GRANT_ACCESS,
                    "access_grant", grantId, details);
            return grant;
        });
    }

    /**
     * Revokes a standard or emergency access grant belonging to the patient (FR-4.2, BR-06, T5).
     */
    public void revoke(User actingUser, int patientId, int grantId) {
        requireOwnPatient(actingUser, patientId);

        AccessGrant grant = consentDao.findById(grantId)
                .orElseThrow(() -> new NotFoundException("Access grant not found."));
        if (grant.getPatientId() != patientId) {
            throw new AccessDeniedException("You can revoke only your own access grants.");
        }
        if (grant.getRevokedAt() != null) {
            throw new ValidationException("This grant is already revoked.");
        }

        txRunner.run(conn -> {
            consentDao.revoke(conn, grantId, LocalDateTime.now());
            auditService.recordInTx(conn, actingUser.getUserId(), patientId, AuditAction.REVOKE_ACCESS,
                    "access_grant", grantId, "doctorId=" + grant.getDoctorId() + ", grantId=" + grantId);
            return null;
        });
    }

    /**
     * Lists all standard and emergency grants for the acting patient (FR-4.2).
     */
    public List<AccessGrant> listGrants(User actingUser, int patientId) {
        requireOwnPatient(actingUser, patientId);
        return consentDao.findByPatient(patientId);
    }

    /**
     * Searches active doctors for a patient to grant access (Flow 8.4).
     */
    public List<Doctor> searchActiveDoctors(User actingUser, String text) {
        accessPolicy.requireRole(actingUser, Role.PATIENT);
        return doctorDao.searchActive(text);
    }

    /**
     * Lists patients with an active grant for the logged-in doctor (Doctor menu 2).
     */
    public List<Patient> myPatients(User actingUser, int doctorId) {
        requireOwnDoctor(actingUser, doctorId);
        return consentDao.findActivePatientsForDoctor(doctorId);
    }

    /**
     * Creates a 24-hour emergency access grant with a mandatory reason >= 10 chars (FR-4.4, BR-07, T6, A7).
     */
    public AccessGrant requestEmergency(User actingUser, int doctorId, int patientId, String reason) {
        requireOwnDoctor(actingUser, doctorId);

        String cleanReason = Validator.validateEmergencyReason(reason);
        patientDao.findById(patientId)
                .orElseThrow(() -> new NotFoundException("No matching record found."));

        return txRunner.run(conn -> {
            AccessGrant grant = new AccessGrant();
            grant.setPatientId(patientId);
            grant.setDoctorId(doctorId);
            grant.setGrantType(GrantType.EMERGENCY);
            grant.setReason(cleanReason);
            grant.setExpiresAt(LocalDateTime.now().plusHours(24));
            int grantId = consentDao.insert(conn, grant);

            auditService.recordInTx(conn, actingUser.getUserId(), patientId, AuditAction.EMERGENCY_ACCESS,
                    "access_grant", grantId, cleanReason);
            return grant;
        });
    }

    private void requireOwnPatient(User actingUser, int patientId) {
        accessPolicy.requireRole(actingUser, Role.PATIENT);
        Patient ownPatient = patientDao.findByUserId(actingUser.getUserId())
                .orElseThrow(() -> new AccessDeniedException("Patient profile not found."));
        if (ownPatient.getPatientId() != patientId) {
            throw new AccessDeniedException("You can manage consent only for your own records.");
        }
    }

    private void requireOwnDoctor(User actingUser, int doctorId) {
        accessPolicy.requireRole(actingUser, Role.DOCTOR);
        Doctor ownDoctor = doctorDao.findByUserId(actingUser.getUserId())
                .orElseThrow(() -> new AccessDeniedException("Doctor profile not found."));
        if (ownDoctor.getDoctorId() != doctorId) {
            throw new AccessDeniedException("Doctor ID does not match the logged-in user.");
        }
    }
}
