package com.hrms.service;

import com.hrms.dao.DoctorDao;
import com.hrms.dao.PatientDao;
import com.hrms.dao.SummaryDao;
import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.NotFoundException;
import com.hrms.exception.ValidationException;
import com.hrms.model.AuditAction;
import com.hrms.model.Doctor;
import com.hrms.model.DoctorSummary;
import com.hrms.model.HistoryRow;
import com.hrms.model.Page;
import com.hrms.model.Patient;
import com.hrms.model.PatientSummary;
import com.hrms.model.RecordType;
import com.hrms.model.Role;
import com.hrms.model.User;
import java.time.LocalDate;
import java.util.List;

/**
 * Provides doctor-grouped patient summaries, SQL-paginated history, and patient own summary
 * (M7, F2, FR-7.2, FR-7.3, BR-11, BR-13, T4).
 */
public class SummaryService {

    private static final int RECENT_VISITS_LIMIT = 5;
    private static final int RECENT_LABS_LIMIT = 10;
    private static final int HISTORY_PAGE_SIZE = 10;

    private final SummaryDao summaryDao;
    private final PatientDao patientDao;
    private final DoctorDao doctorDao;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;

    public SummaryService(SummaryDao summaryDao, PatientDao patientDao, DoctorDao doctorDao,
                          AuditService auditService, AccessPolicy accessPolicy) {
        this.summaryDao = summaryDao;
        this.patientDao = patientDao;
        this.doctorDao = doctorDao;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
    }

    /**
     * Lists every doctor who has recorded clinical data for the patient (FR-7.2, Q1).
     */
    public List<DoctorSummary> listTreatingDoctors(User actingUser, int doctorId, int patientId) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, patientId);
        return summaryDao.findTreatingDoctors(patientId);
    }

    /**
     * Returns the full summary of records authored only by treatingDoctorId (FR-7.2, BR-11, T4).
     */
    public PatientSummary fullSummary(User actingUser, int doctorId, int patientId, int treatingDoctorId) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, patientId);

        Patient patient = patientDao.findById(patientId)
                .orElseThrow(() -> new NotFoundException("Patient not found."));
        Doctor treatingDoctor = doctorDao.findById(treatingDoctorId).orElse(null);

        PatientSummary summary = new PatientSummary();
        summary.setPatient(patient);
        summary.setTreatingDoctor(treatingDoctor);
        summary.setAllergies(summaryDao.findActiveAllergies(patientId, treatingDoctorId));
        summary.setConditions(summaryDao.findActiveConditions(patientId, treatingDoctorId));
        summary.setCurrentMedications(summaryDao.findCurrentMedications(patientId, treatingDoctorId));
        summary.setRecentVisits(summaryDao.findRecentVisits(patientId, treatingDoctorId, RECENT_VISITS_LIMIT));
        summary.setRecentLabs(summaryDao.findRecentLabs(patientId, treatingDoctorId, RECENT_LABS_LIMIT));
        summary.setVaccinations(summaryDao.findVaccinations(patientId, treatingDoctorId));

        auditService.record(actingUser.getUserId(), patientId, AuditAction.VIEW_SUMMARY,
                "doctor", treatingDoctorId, "treatingDoctorId=" + treatingDoctorId);
        return summary;
    }

    /**
     * Returns SQL-paginated clinical history for one treating doctor (FR-7.3).
     */
    public Page<HistoryRow> history(User actingUser, int doctorId, int patientId, int treatingDoctorId,
                                    RecordType type, LocalDate from, LocalDate to, int page) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, patientId);

        if (from != null && to != null && to.isBefore(from)) {
            throw new ValidationException("To date cannot be before From date.");
        }

        RecordType effectiveType = type == null ? RecordType.ALL : type;
        int safePage = Math.max(1, page);
        Page<HistoryRow> result = summaryDao.findHistory(
                patientId, treatingDoctorId, effectiveType, from, to, safePage, HISTORY_PAGE_SIZE);

        auditService.record(actingUser.getUserId(), patientId, AuditAction.VIEW_HISTORY,
                "doctor", treatingDoctorId,
                "treatingDoctorId=" + treatingDoctorId + ", type=" + effectiveType.name() + ", page=" + safePage);
        return result;
    }

    /**
     * Returns the patient's own combined health summary across all doctors, shared notes only (F2, BR-13, A5).
     */
    public PatientSummary patientOwnSummary(User actingUser, int patientId) {
        accessPolicy.requireRole(actingUser, Role.PATIENT);

        Patient patient = patientDao.findById(patientId)
                .orElseThrow(() -> new NotFoundException("Patient not found."));
        if (patient.getUserId() != actingUser.getUserId()) {
            throw new AccessDeniedException("You can view only your own summary.");
        }

        PatientSummary summary = new PatientSummary();
        summary.setPatient(patient);
        summary.setTreatingDoctor(null);
        summary.setAllergies(summaryDao.findActiveAllergies(patientId, null));
        summary.setConditions(summaryDao.findActiveConditions(patientId, null));
        summary.setCurrentMedications(summaryDao.findCurrentMedications(patientId, null));
        summary.setRecentVisits(summaryDao.findRecentVisits(patientId, null, 20));
        summary.setRecentLabs(summaryDao.findRecentLabs(patientId, null, 20));
        summary.setVaccinations(summaryDao.findVaccinations(patientId, null));
        summary.setSharedNotes(summaryDao.findSharedNotes(patientId).stream()
                .filter(com.hrms.model.DoctorNote::isSharedWithPatient)
                .toList());
        return summary;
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
