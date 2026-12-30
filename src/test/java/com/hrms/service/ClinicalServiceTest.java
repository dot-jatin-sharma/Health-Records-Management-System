package com.hrms.service;

import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.AppException;
import com.hrms.exception.ValidationException;
import com.hrms.model.AccessGrant;
import com.hrms.model.Allergy;
import com.hrms.model.ChronicCondition;
import com.hrms.model.Diagnosis;
import com.hrms.model.DiagnosisStatus;
import com.hrms.model.Doctor;
import com.hrms.model.DoctorNote;
import com.hrms.model.GrantType;
import com.hrms.model.LabResult;
import com.hrms.model.Prescription;
import com.hrms.model.Role;
import com.hrms.model.Severity;
import com.hrms.model.User;
import com.hrms.model.Vaccination;
import com.hrms.model.Visit;
import com.hrms.service.fake.FakeAuditDao;
import com.hrms.service.fake.FakeClinicalDaos.FakeAllergyDao;
import com.hrms.service.fake.FakeClinicalDaos.FakeConditionDao;
import com.hrms.service.fake.FakeClinicalDaos.FakeDiagnosisDao;
import com.hrms.service.fake.FakeClinicalDaos.FakeLabDao;
import com.hrms.service.fake.FakeClinicalDaos.FakeNoteDao;
import com.hrms.service.fake.FakeClinicalDaos.FakePrescriptionDao;
import com.hrms.service.fake.FakeClinicalDaos.FakeVaccinationDao;
import com.hrms.service.fake.FakeClinicalDaos.FakeVisitDao;
import com.hrms.service.fake.FakeConsentDao;
import com.hrms.service.fake.FakeDoctorDao;
import com.hrms.service.fake.FakePatientDao;
import com.hrms.util.TxRunner;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClinicalServiceTest {

    private ClinicalService clinicalService;
    private FakeVisitDao visitDao;
    private FakeDiagnosisDao diagnosisDao;
    private FakeAllergyDao allergyDao;
    private FakeConditionDao conditionDao;
    private FakeNoteDao noteDao;
    private FakeAuditDao auditDao;
    private AtomicInteger txCount;
    private User drRaoUser;
    private User drMehtaUser;

    @BeforeEach
    void setUp() {
        txCount = new AtomicInteger(0);
        TxRunner countingTx = new TxRunner() {
            @Override
            public <T> T run(com.hrms.util.Tx.SqlWork<T> work) {
                txCount.incrementAndGet();
                try {
                    return work.execute(null);
                } catch (AppException e) {
                    throw e;
                } catch (Exception e) {
                    throw new AppException("Test tx failed", e);
                }
            }
        };

        visitDao = new FakeVisitDao();
        diagnosisDao = new FakeDiagnosisDao(visitDao);
        FakePrescriptionDao rxDao = new FakePrescriptionDao(visitDao);
        allergyDao = new FakeAllergyDao();
        conditionDao = new FakeConditionDao();
        noteDao = new FakeNoteDao();
        FakeConsentDao consentDao = new FakeConsentDao();
        FakeDoctorDao doctorDao = new FakeDoctorDao();
        auditDao = new FakeAuditDao();
        AuditService auditService = new AuditService(auditDao, new FakePatientDao());
        AccessPolicy policy = new AccessPolicy(consentDao, doctorDao, auditService);

        clinicalService = new ClinicalService(
                visitDao, diagnosisDao, rxDao, allergyDao, conditionDao,
                new FakeLabDao(), new FakeVaccinationDao(), noteDao,
                doctorDao, auditService, policy, countingTx);

        drRaoUser = new User();
        drRaoUser.setUserId(2);
        drRaoUser.setRole(Role.DOCTOR);
        Doctor drRao = new Doctor();
        drRao.setUserId(2);
        doctorDao.add(drRao); // id 1

        drMehtaUser = new User();
        drMehtaUser.setUserId(3);
        drMehtaUser.setRole(Role.DOCTOR);
        Doctor drMehta = new Doctor();
        drMehta.setUserId(3);
        doctorDao.add(drMehta); // id 2

        AccessGrant g1 = new AccessGrant();
        g1.setPatientId(1);
        g1.setDoctorId(1);
        g1.setGrantType(GrantType.STANDARD);
        consentDao.insert(g1);

        AccessGrant g2 = new AccessGrant();
        g2.setPatientId(1);
        g2.setDoctorId(2);
        g2.setGrantType(GrantType.STANDARD);
        consentDao.insert(g2);
    }

    @Test
    void mismatchedDoctorIdRejected() {
        Visit v = new Visit();
        v.setPatientId(1);
        v.setVisitDate(LocalDate.now());
        v.setChiefComplaint("Fever");
        assertThrows(AccessDeniedException.class, () -> clinicalService.addVisit(drRaoUser, 2, v));
    }

    @Test
    void doctorWithoutGrantCannotAddClinicalRecordsAndAccessDeniedAudited() {
        int ungrantedPatientId = 99;
        Visit v = new Visit();
        v.setPatientId(ungrantedPatientId);
        v.setVisitDate(LocalDate.now());
        v.setChiefComplaint("Fever");
        assertThrows(AccessDeniedException.class, () -> clinicalService.addVisit(drRaoUser, 1, v));

        Diagnosis dx = new Diagnosis();
        dx.setVisitId(1);
        dx.setDescription("Flu");
        assertThrows(AccessDeniedException.class,
                () -> clinicalService.addDiagnosis(drRaoUser, 1, ungrantedPatientId, dx));

        LabResult lab = new LabResult();
        lab.setPatientId(ungrantedPatientId);
        lab.setTestName("CBC");
        lab.setResultValue("Normal");
        lab.setTestDate(LocalDate.now());
        assertThrows(AccessDeniedException.class, () -> clinicalService.addLab(drRaoUser, 1, lab));

        DoctorNote note = new DoctorNote();
        note.setPatientId(ungrantedPatientId);
        note.setNoteText("Observation");
        assertThrows(AccessDeniedException.class, () -> clinicalService.addNote(drRaoUser, 1, note));

        assertTrue(visitDao.visits.isEmpty());
        assertTrue(diagnosisDao.diagnoses.isEmpty());
        assertTrue(noteDao.notes.isEmpty());
        assertEquals(4, auditDao.entries.size());
        assertTrue(auditDao.entries.stream().allMatch(e -> "ACCESS_DENIED".equals(e.getAction())));
    }

    @Test
    void addVisitPersistsAndAuditsCreateVisit() {
        Visit v = new Visit();
        v.setPatientId(1);
        v.setVisitDate(LocalDate.now());
        v.setChiefComplaint("Routine check");
        v.setObservations("BP stable");

        int id = clinicalService.addVisit(drRaoUser, 1, v);

        assertEquals(1, visitDao.visits.size());
        assertEquals(id, visitDao.visits.get(0).getVisitId());
        assertEquals("CREATE_VISIT", auditDao.entries.get(0).getAction());
    }

    @Test
    void addVisitRejectsObservationsOver2000Chars() {
        Visit v = new Visit();
        v.setPatientId(1);
        v.setVisitDate(LocalDate.now());
        v.setChiefComplaint("Fever");
        v.setObservations("x".repeat(2001));

        assertThrows(ValidationException.class, () -> clinicalService.addVisit(drRaoUser, 1, v));
    }

    @Test
    void editVisitRejectsObservationsOver2000CharsAndPreservesExistingOnBlank() {
        Visit v = new Visit();
        v.setPatientId(1);
        v.setVisitDate(LocalDate.now());
        v.setChiefComplaint("Chest pain");
        v.setObservations("ECG normal");
        int visitId = clinicalService.addVisit(drRaoUser, 1, v);

        assertThrows(ValidationException.class,
                () -> clinicalService.editVisit(drRaoUser, 1, visitId, "Chest pain", "y".repeat(2001)));

        clinicalService.editVisit(drRaoUser, 1, visitId, "Updated complaint", "   ");
        Visit updated = visitDao.findById(visitId).orElseThrow();
        assertEquals("Updated complaint", updated.getChiefComplaint());
        assertEquals("ECG normal", updated.getObservations());
    }

    @Test
    void listNotesByDoctorHidesPrivateNotesFromOtherDoctors() {
        DoctorNote shared = new DoctorNote();
        shared.setPatientId(1);
        shared.setNoteText("Shared advice");
        shared.setSharedWithPatient(true);
        clinicalService.addNote(drMehtaUser, 2, shared);

        DoctorNote priv = new DoctorNote();
        priv.setPatientId(1);
        priv.setNoteText("Private differential");
        priv.setSharedWithPatient(false);
        clinicalService.addNote(drMehtaUser, 2, priv);

        List<DoctorNote> seenByRao = clinicalService.listNotesByDoctor(drRaoUser, 1, 1, 2);
        assertEquals(1, seenByRao.size());
        assertEquals("Shared advice", seenByRao.get(0).getNoteText());

        List<DoctorNote> seenByMehta = clinicalService.listNotesByDoctor(drMehtaUser, 2, 1, 2);
        assertEquals(2, seenByMehta.size());
    }

    @Test
    void futureVisitDateRejected() {
        Visit v = new Visit();
        v.setPatientId(1);
        v.setVisitDate(LocalDate.now().plusDays(1));
        v.setChiefComplaint("Fever");
        assertThrows(ValidationException.class, () -> clinicalService.addVisit(drRaoUser, 1, v));
    }

    @Test
    void prescriptionEndDateBeforeStartDateRejected() {
        Visit v = new Visit();
        v.setPatientId(1);
        v.setVisitDate(LocalDate.now());
        v.setChiefComplaint("Cough");
        int visitId = clinicalService.addVisit(drRaoUser, 1, v);

        Prescription rx = new Prescription();
        rx.setVisitId(visitId);
        rx.setDrugName("Amoxicillin");
        rx.setDosage("500mg");
        rx.setFrequency("3x daily");
        rx.setStartDate(LocalDate.of(2026, 11, 10));
        rx.setEndDate(LocalDate.of(2026, 11, 5));

        assertThrows(ValidationException.class, () -> clinicalService.addPrescription(drRaoUser, 1, 1, rx));
    }

    @Test
    void diagnosisOnForeignVisitRejected() {
        Visit v = new Visit();
        v.setPatientId(1);
        v.setVisitDate(LocalDate.now());
        v.setChiefComplaint("Headache");
        int visitId = clinicalService.addVisit(drRaoUser, 1, v);

        Diagnosis dx = new Diagnosis();
        dx.setVisitId(visitId);
        dx.setDescription("Migraine");

        assertThrows(AccessDeniedException.class, () -> clinicalService.addDiagnosis(drMehtaUser, 2, 1, dx));
    }

    @Test
    void editForeignDiagnosisDeniedAndDataUnchanged_T7() {
        Visit v = new Visit();
        v.setPatientId(1);
        v.setVisitDate(LocalDate.now());
        v.setChiefComplaint("Chest pain");
        int visitId = clinicalService.addVisit(drRaoUser, 1, v);

        Diagnosis dx = new Diagnosis();
        dx.setVisitId(visitId);
        dx.setDescription("Gastritis");
        int dxId = clinicalService.addDiagnosis(drRaoUser, 1, 1, dx);

        assertThrows(AccessDeniedException.class,
                () -> clinicalService.editDiagnosis(drMehtaUser, 2, dxId, "Altered", DiagnosisStatus.RESOLVED));
        assertEquals("Gastritis", diagnosisDao.findById(dxId).orElseThrow().getDescription());
        assertEquals(2, txCount.get());
    }

    @Test
    void updateForeignAllergyAndConditionDeniedAndUnchanged() {
        Allergy allergy = new Allergy();
        allergy.setPatientId(1);
        allergy.setSubstance("Penicillin");
        allergy.setSeverity(Severity.SEVERE);
        int allergyId = clinicalService.saveAllergy(drRaoUser, 1, allergy);

        Allergy foreignAllergyUpdate = new Allergy();
        foreignAllergyUpdate.setAllergyId(allergyId);
        foreignAllergyUpdate.setPatientId(1);
        foreignAllergyUpdate.setSubstance("Peanuts");
        foreignAllergyUpdate.setSeverity(Severity.MILD);
        assertThrows(AccessDeniedException.class,
                () -> clinicalService.saveAllergy(drMehtaUser, 2, foreignAllergyUpdate));
        assertEquals("Penicillin", allergyDao.findById(allergyId).orElseThrow().getSubstance());

        ChronicCondition cond = new ChronicCondition();
        cond.setPatientId(1);
        cond.setConditionName("Hypertension");
        int condId = clinicalService.saveCondition(drRaoUser, 1, cond);

        ChronicCondition foreignCondUpdate = new ChronicCondition();
        foreignCondUpdate.setConditionId(condId);
        foreignCondUpdate.setPatientId(1);
        foreignCondUpdate.setConditionName("Asthma");
        assertThrows(AccessDeniedException.class,
                () -> clinicalService.saveCondition(drMehtaUser, 2, foreignCondUpdate));
        assertEquals("Hypertension", conditionDao.findById(condId).orElseThrow().getConditionName());
    }

    @Test
    void labWithRefLowGreaterThanRefHighRejected() {
        LabResult lab = new LabResult();
        lab.setPatientId(1);
        lab.setTestName("HbA1c");
        lab.setResultValue("6.0");
        lab.setRefLow(new BigDecimal("6.5"));
        lab.setRefHigh(new BigDecimal("4.0"));
        lab.setTestDate(LocalDate.now());

        assertThrows(ValidationException.class, () -> clinicalService.addLab(drRaoUser, 1, lab));
    }

    @Test
    void vaccinationWithNextDueBeforeDateGivenRejected() {
        Vaccination vacc = new Vaccination();
        vacc.setPatientId(1);
        vacc.setVaccineName("Tetanus");
        vacc.setDoseNumber(1);
        vacc.setDateGiven(LocalDate.now());
        vacc.setNextDueDate(LocalDate.now().minusDays(1));

        assertThrows(ValidationException.class, () -> clinicalService.addVaccination(drRaoUser, 1, vacc));
    }
}
