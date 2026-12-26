package com.hrms.service;

import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.AppException;
import com.hrms.exception.ValidationException;
import com.hrms.model.AccessGrant;
import com.hrms.model.Diagnosis;
import com.hrms.model.DiagnosisStatus;
import com.hrms.model.Doctor;
import com.hrms.model.GrantType;
import com.hrms.model.LabResult;
import com.hrms.model.Prescription;
import com.hrms.model.Role;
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
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClinicalServiceTest {

    private ClinicalService clinicalService;
    private FakeDiagnosisDao diagnosisDao;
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

        FakeVisitDao visitDao = new FakeVisitDao();
        diagnosisDao = new FakeDiagnosisDao(visitDao);
        FakePrescriptionDao rxDao = new FakePrescriptionDao(visitDao);
        FakeConsentDao consentDao = new FakeConsentDao();
        FakeDoctorDao doctorDao = new FakeDoctorDao();
        FakeAuditDao auditDao = new FakeAuditDao();
        AuditService auditService = new AuditService(auditDao, new FakePatientDao());
        AccessPolicy policy = new AccessPolicy(consentDao, doctorDao, auditService);

        clinicalService = new ClinicalService(
                visitDao, diagnosisDao, rxDao, new FakeAllergyDao(), new FakeConditionDao(),
                new FakeLabDao(), new FakeVaccinationDao(), new FakeNoteDao(),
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
