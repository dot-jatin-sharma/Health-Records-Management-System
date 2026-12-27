package com.hrms.service;

import com.hrms.dao.AuditDao;
import com.hrms.dao.PatientDao;
import com.hrms.exception.AccessDeniedException;
import com.hrms.model.AuditAction;
import com.hrms.model.AuditCounts;
import com.hrms.model.AuditEntry;
import com.hrms.model.Page;
import com.hrms.model.Patient;
import com.hrms.model.Role;
import com.hrms.model.User;
import java.sql.Connection;
import java.time.LocalDate;

/**
 * Append-only audit logging and reporting service (FR-8.1 to FR-8.4, BR-14).
 */
public class AuditService {

    private static final int PAGE_SIZE = 10;

    private final AuditDao auditDao;
    private final PatientDao patientDao;

    public AuditService(AuditDao auditDao, PatientDao patientDao) {
        this.auditDao = auditDao;
        this.patientDao = patientDao;
    }

    /**
     * Records an audit entry on its own connection (FR-8.1).
     */
    public void record(Integer userId, Integer patientId, AuditAction action,
                       String entityType, Integer entityId, String details) {
        AuditEntry entry = buildEntry(userId, patientId, action, entityType, entityId, details);
        auditDao.insert(entry);
    }

    /**
     * Records an audit entry inside an existing transaction (FR-8.1, BR-08).
     */
    public void recordInTx(Connection conn, Integer userId, Integer patientId, AuditAction action,
                           String entityType, Integer entityId, String details) {
        AuditEntry entry = buildEntry(userId, patientId, action, entityType, entityId, details);
        auditDao.insert(conn, entry);
    }

    /**
     * Filters audit log entries for administrators (FR-8.2, BR-14).
     */
    public Page<AuditEntry> filter(User actingUser, Integer userId, String action,
                                   LocalDate from, LocalDate to, int page) {
        requireAdmin(actingUser);
        return auditDao.filter(userId, action, from, to, Math.max(1, page), PAGE_SIZE);
    }

    /**
     * Returns doctor access entries for the given patient after verifying ownership (FR-8.3).
     */
    public Page<AuditEntry> accessLogForPatient(User actingUser, int patientId, int page) {
        if (actingUser == null || actingUser.getRole() != Role.PATIENT) {
            throw new AccessDeniedException("Not allowed for your role.");
        }
        Patient ownPatient = patientDao.findByUserId(actingUser.getUserId())
                .orElseThrow(() -> new AccessDeniedException("Patient profile not found."));
        if (ownPatient.getPatientId() != patientId) {
            throw new AccessDeniedException("You can view only your own access log.");
        }
        return auditDao.accessLogForPatient(patientId, Math.max(1, page), PAGE_SIZE);
    }

    /**
     * Returns basic system counts for administrators (FR-8.4, A1).
     */
    public AuditCounts counts(User actingUser) {
        requireAdmin(actingUser);
        return auditDao.counts();
    }

    private void requireAdmin(User actingUser) {
        if (actingUser == null || actingUser.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Not allowed for your role.");
        }
    }

    private AuditEntry buildEntry(Integer userId, Integer patientId, AuditAction action,
                                  String entityType, Integer entityId, String details) {
        AuditEntry entry = new AuditEntry();
        entry.setUserId(userId);
        entry.setPatientId(patientId);
        entry.setAction(action.name());
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(details);
        return entry;
    }
}
