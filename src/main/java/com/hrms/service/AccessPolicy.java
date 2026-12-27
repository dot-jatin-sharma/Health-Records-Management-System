package com.hrms.service;

import com.hrms.dao.ConsentDao;
import com.hrms.dao.DoctorDao;
import com.hrms.exception.AccessDeniedException;
import com.hrms.model.AuditAction;
import com.hrms.model.Doctor;
import com.hrms.model.Role;
import com.hrms.model.User;

/**
 * Central access control enforcement for roles, patient consent, and entry ownership (BR-05, BR-08, BR-14).
 */
public class AccessPolicy {

    private final ConsentDao consentDao;
    private final DoctorDao doctorDao;
    private final AuditService auditService;

    public AccessPolicy(ConsentDao consentDao, DoctorDao doctorDao, AuditService auditService) {
        this.consentDao = consentDao;
        this.doctorDao = doctorDao;
        this.auditService = auditService;
    }

    /**
     * Enforces that the acting user has the expected role (Spec 4.2, BR-14).
     */
    public void requireRole(User user, Role expectedRole) {
        if (user == null || user.getRole() != expectedRole) {
            throw new AccessDeniedException("Not allowed for your role.");
        }
    }

    /**
     * Enforces that a doctor has an active standard or emergency grant for a patient (FR-4.3, BR-05, T3).
     */
    public void requireDoctorAccess(int doctorId, int patientId) {
        int active = consentDao.countActive(doctorId, patientId);
        if (active == 0) {
            Integer userId = doctorDao.findById(doctorId).map(Doctor::getUserId).orElse(null);
            auditService.record(userId, patientId, AuditAction.ACCESS_DENIED, "patient", patientId, null);
            throw new AccessDeniedException("You do not have access to this patient's records.");
        }
    }

    /**
     * Enforces that a doctor can only edit clinical entries they authored (FR-5.5, BR-08, T7).
     */
    public void requireOwnEntry(int doctorId, int authorDoctorId) {
        if (doctorId != authorDoctorId) {
            throw new AccessDeniedException("You can edit only your own entries.");
        }
    }
}
