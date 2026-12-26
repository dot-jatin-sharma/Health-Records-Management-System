package com.hrms.service;

import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.AppException;
import com.hrms.exception.DuplicateException;
import com.hrms.exception.ValidationException;
import com.hrms.model.AccessGrant;
import com.hrms.model.Doctor;
import com.hrms.model.Gender;
import com.hrms.model.GrantType;
import com.hrms.model.Patient;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.service.fake.FakeAuditDao;
import com.hrms.service.fake.FakeConsentDao;
import com.hrms.service.fake.FakeDoctorDao;
import com.hrms.service.fake.FakePatientDao;
import com.hrms.service.fake.FakeUserDao;
import com.hrms.util.TxRunner;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsentServiceTest {

    private FakeConsentDao consentDao;
    private FakeAuditDao auditDao;
    private ConsentService consentService;
    private AtomicInteger txCount;
    private User patientUser;
    private User otherPatientUser;
    private User doctorUser;
    private Patient patient;
    private Doctor doctor;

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

        FakeUserDao userDao = new FakeUserDao();
        FakeDoctorDao doctorDao = new FakeDoctorDao();
        FakePatientDao patientDao = new FakePatientDao();
        consentDao = new FakeConsentDao();
        auditDao = new FakeAuditDao();
        AuditService auditService = new AuditService(auditDao, patientDao);
        AccessPolicy policy = new AccessPolicy(consentDao, doctorDao, auditService);
        consentService = new ConsentService(
                consentDao, doctorDao, patientDao, userDao, auditService, policy, countingTx);

        patientUser = new User();
        patientUser.setUsername("asha_k");
        patientUser.setEmail("asha@example.com");
        patientUser.setRole(Role.PATIENT);
        patientUser.setActive(true);
        userDao.add(patientUser);

        otherPatientUser = new User();
        otherPatientUser.setUsername("ravi_s");
        otherPatientUser.setEmail("ravi@example.com");
        otherPatientUser.setRole(Role.PATIENT);
        otherPatientUser.setActive(true);
        userDao.add(otherPatientUser);

        patient = new Patient();
        patient.setUserId(patientUser.getUserId());
        patient.setPatientCode("PAT-000001");
        patient.setFullName("Asha Kumar");
        patient.setDateOfBirth(LocalDate.of(1981, 4, 12));
        patient.setGender(Gender.FEMALE);
        patient.setPhone("+919800000001");
        patientDao.add(patient);

        Patient otherPatient = new Patient();
        otherPatient.setUserId(otherPatientUser.getUserId());
        otherPatient.setPatientCode("PAT-000002");
        otherPatient.setFullName("Ravi Shah");
        otherPatient.setDateOfBirth(LocalDate.of(1975, 9, 3));
        otherPatient.setGender(Gender.MALE);
        otherPatient.setPhone("+919800000002");
        patientDao.add(otherPatient);

        doctorUser = new User();
        doctorUser.setUsername("dr_rao");
        doctorUser.setEmail("rao@hrms.local");
        doctorUser.setRole(Role.DOCTOR);
        doctorUser.setActive(true);
        userDao.add(doctorUser);

        doctor = new Doctor();
        doctor.setUserId(doctorUser.getUserId());
        doctor.setFullName("Dr. Rao");
        doctor.setSpecialization("Cardiology");
        doctor.setLicenseNumber("MED-1001");
        doctorDao.add(doctor);
    }

    @Test
    void duplicateActiveGrantRefused() {
        consentService.grant(patientUser, patient.getPatientId(), doctor.getDoctorId(), null);
        assertThrows(DuplicateException.class,
                () -> consentService.grant(patientUser, patient.getPatientId(), doctor.getDoctorId(), null));
    }

    @Test
    void pastExpiryRefused() {
        LocalDateTime past = LocalDateTime.now().minusDays(1);
        assertThrows(ValidationException.class,
                () -> consentService.grant(patientUser, patient.getPatientId(), doctor.getDoctorId(), past));
    }

    @Test
    void revokeEndsActiveGrant_T5() {
        AccessGrant g = consentService.grant(patientUser, patient.getPatientId(), doctor.getDoctorId(), null);
        consentService.revoke(patientUser, patient.getPatientId(), g.getGrantId());
        assertEquals(0, consentDao.countActive(doctor.getDoctorId(), patient.getPatientId()));
    }

    @Test
    void emergencyReasonTooShortRejected_T6() {
        assertThrows(ValidationException.class,
                () -> consentService.requestEmergency(doctorUser, doctor.getDoctorId(), patient.getPatientId(), "short"));
    }

    @Test
    void emergencyGrantExpiresIn24Hours_T6() {
        AccessGrant g = consentService.requestEmergency(
                doctorUser, doctor.getDoctorId(), patient.getPatientId(), "Patient arrived unconscious in ER");
        assertEquals(GrantType.EMERGENCY, g.getGrantType());
        assertNotNull(g.getExpiresAt());
        assertTrue(g.getExpiresAt().isAfter(LocalDateTime.now().plusHours(23)));
        assertTrue(g.getExpiresAt().isBefore(LocalDateTime.now().plusHours(25)));
    }

    @Test
    void crossPatientGrantRevokeAndListRejected() {
        AccessGrant g = consentService.grant(patientUser, patient.getPatientId(), doctor.getDoctorId(), null);

        assertThrows(AccessDeniedException.class,
                () -> consentService.grant(otherPatientUser, patient.getPatientId(), doctor.getDoctorId(), null));
        assertThrows(AccessDeniedException.class,
                () -> consentService.revoke(otherPatientUser, patient.getPatientId(), g.getGrantId()));
        assertThrows(AccessDeniedException.class,
                () -> consentService.listGrants(otherPatientUser, patient.getPatientId()));
    }

    @Test
    void mismatchedDoctorIdRejectedOnMyPatientsAndEmergency() {
        int wrongDoctorId = doctor.getDoctorId() + 1;
        assertThrows(AccessDeniedException.class,
                () -> consentService.myPatients(doctorUser, wrongDoctorId));
        assertThrows(AccessDeniedException.class,
                () -> consentService.requestEmergency(
                        doctorUser, wrongDoctorId, patient.getPatientId(), "Patient unconscious in ER"));
    }

    @Test
    void grantRevokeAndEmergencyExecuteInsideTxRunnerWithAudit() {
        AccessGrant g = consentService.grant(patientUser, patient.getPatientId(), doctor.getDoctorId(), null);
        assertEquals(1, txCount.get());
        assertEquals("GRANT_ACCESS", auditDao.entries.get(0).getAction());

        consentService.revoke(patientUser, patient.getPatientId(), g.getGrantId());
        assertEquals(2, txCount.get());
        assertEquals("REVOKE_ACCESS", auditDao.entries.get(1).getAction());

        consentService.requestEmergency(
                doctorUser, doctor.getDoctorId(), patient.getPatientId(), "Emergency trauma response");
        assertEquals(3, txCount.get());
        assertEquals("EMERGENCY_ACCESS", auditDao.entries.get(2).getAction());
    }
}
