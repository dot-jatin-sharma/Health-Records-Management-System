package com.hrms.service;

import com.hrms.dao.SummaryDao;
import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.ValidationException;
import com.hrms.model.AccessGrant;
import com.hrms.model.Allergy;
import com.hrms.model.ChronicCondition;
import com.hrms.model.Doctor;
import com.hrms.model.DoctorNote;
import com.hrms.model.DoctorSummary;
import com.hrms.model.Gender;
import com.hrms.model.GrantType;
import com.hrms.model.HistoryRow;
import com.hrms.model.LabResult;
import com.hrms.model.Page;
import com.hrms.model.Patient;
import com.hrms.model.PatientSummary;
import com.hrms.model.Prescription;
import com.hrms.model.RecordType;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.model.Vaccination;
import com.hrms.model.Visit;
import com.hrms.service.fake.FakeAuditDao;
import com.hrms.service.fake.FakeConsentDao;
import com.hrms.service.fake.FakeDoctorDao;
import com.hrms.service.fake.FakePatientDao;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SummaryServiceTest {

    private RecordingSummaryDao summaryDao;
    private FakeConsentDao consentDao;
    private FakeAuditDao auditDao;
    private SummaryService summaryService;
    private User drRaoUser;
    private User patientUser;
    private Patient patient;

    @BeforeEach
    void setUp() {
        summaryDao = new RecordingSummaryDao();
        FakePatientDao patientDao = new FakePatientDao();
        FakeDoctorDao doctorDao = new FakeDoctorDao();
        consentDao = new FakeConsentDao();
        auditDao = new FakeAuditDao();
        AuditService auditService = new AuditService(auditDao, patientDao);
        AccessPolicy policy = new AccessPolicy(consentDao, doctorDao, auditService);
        summaryService = new SummaryService(summaryDao, patientDao, doctorDao, auditService, policy);

        drRaoUser = new User();
        drRaoUser.setUserId(2);
        drRaoUser.setRole(Role.DOCTOR);

        Doctor drRao = new Doctor();
        drRao.setUserId(2);
        drRao.setFullName("Dr. Rao");
        doctorDao.add(drRao); // id 1

        Doctor drMehta = new Doctor();
        drMehta.setUserId(3);
        drMehta.setFullName("Dr. Mehta");
        doctorDao.add(drMehta); // id 2

        patientUser = new User();
        patientUser.setUserId(4);
        patientUser.setRole(Role.PATIENT);

        patient = new Patient();
        patient.setUserId(4);
        patient.setPatientCode("PAT-000001");
        patient.setFullName("Asha Kumar");
        patient.setDateOfBirth(LocalDate.of(1981, 4, 12));
        patient.setGender(Gender.FEMALE);
        patientDao.add(patient); // id 1
    }

    @Test
    void listTreatingDoctorsRequiresActiveGrant() {
        assertThrows(AccessDeniedException.class,
                () -> summaryService.listTreatingDoctors(drRaoUser, 1, patient.getPatientId()));
    }

    @Test
    void mismatchedDoctorIdRejected() {
        assertThrows(AccessDeniedException.class,
                () -> summaryService.listTreatingDoctors(drRaoUser, 2, patient.getPatientId()));
    }

    @Test
    void fullSummaryRequestsDataOnlyForSelectedTreatingDoctor_T4() {
        AccessGrant g = new AccessGrant();
        g.setPatientId(patient.getPatientId());
        g.setDoctorId(1);
        g.setGrantType(GrantType.STANDARD);
        consentDao.insert(g);

        PatientSummary summary = summaryService.fullSummary(drRaoUser, 1, patient.getPatientId(), 2);

        assertEquals(2, summaryDao.lastRequestedDoctorId);
        assertEquals("Dr. Mehta", summary.getTreatingDoctor().getFullName());
        assertEquals("VIEW_SUMMARY", auditDao.entries.get(0).getAction());
    }

    @Test
    void historyValidatesDateRangeAndUsesPagination() {
        AccessGrant g = new AccessGrant();
        g.setPatientId(patient.getPatientId());
        g.setDoctorId(1);
        g.setGrantType(GrantType.STANDARD);
        consentDao.insert(g);

        assertThrows(ValidationException.class, () -> summaryService.history(
                drRaoUser, 1, patient.getPatientId(), 1, RecordType.ALL,
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1), 1));

        Page<HistoryRow> page = summaryService.history(
                drRaoUser, 1, patient.getPatientId(), 1, RecordType.VISIT, null, null, 2);
        assertTrue(page.hasNext());
        assertEquals(2, summaryDao.lastPage);
        assertEquals(10, summaryDao.lastPageSize);
        assertEquals("VIEW_HISTORY", auditDao.entries.get(0).getAction());
    }

    @Test
    void patientOwnSummaryCombinesAllDoctorsAndSharedNotesOnly() {
        DoctorNote shared = new DoctorNote();
        shared.setPatientId(patient.getPatientId());
        shared.setNoteText("Shared advice");
        shared.setSharedWithPatient(true);
        summaryDao.notes.add(shared);

        DoctorNote priv = new DoctorNote();
        priv.setPatientId(patient.getPatientId());
        priv.setNoteText("Private clinician note");
        priv.setSharedWithPatient(false);
        summaryDao.notes.add(priv);

        PatientSummary summary = summaryService.patientOwnSummary(patientUser, patient.getPatientId());
        assertNull(summaryDao.lastRequestedDoctorId);
        assertEquals(1, summary.getSharedNotes().size());
        assertEquals("Shared advice", summary.getSharedNotes().get(0).getNoteText());
    }

    private static class RecordingSummaryDao implements SummaryDao {
        Integer lastRequestedDoctorId;
        int lastPage;
        int lastPageSize;
        final List<DoctorNote> notes = new java.util.ArrayList<>();

        @Override public List<DoctorSummary> findTreatingDoctors(int patientId) { return List.of(); }
        @Override public List<Allergy> findActiveAllergies(int patientId, Integer doctorId) {
            lastRequestedDoctorId = doctorId;
            return List.of();
        }
        @Override public List<ChronicCondition> findActiveConditions(int patientId, Integer doctorId) {
            lastRequestedDoctorId = doctorId;
            return List.of();
        }
        @Override public List<Prescription> findCurrentMedications(int patientId, Integer doctorId) {
            lastRequestedDoctorId = doctorId;
            return List.of();
        }
        @Override public List<Visit> findRecentVisits(int patientId, Integer doctorId, int limit) {
            lastRequestedDoctorId = doctorId;
            return List.of();
        }
        @Override public List<LabResult> findRecentLabs(int patientId, Integer doctorId, int limit) {
            lastRequestedDoctorId = doctorId;
            return List.of();
        }
        @Override public List<Vaccination> findVaccinations(int patientId, Integer doctorId) {
            lastRequestedDoctorId = doctorId;
            return List.of();
        }
        @Override public List<DoctorNote> findSharedNotes(int patientId) {
            return notes.stream()
                    .filter(n -> n.getPatientId() == patientId && n.isSharedWithPatient())
                    .toList();
        }
        @Override public Page<HistoryRow> findHistory(int patientId, Integer doctorId, RecordType type,
                                                      LocalDate from, LocalDate to, int page, int pageSize) {
            lastRequestedDoctorId = doctorId;
            lastPage = page;
            lastPageSize = pageSize;
            return new Page<>(List.of(), true);
        }
    }
}
