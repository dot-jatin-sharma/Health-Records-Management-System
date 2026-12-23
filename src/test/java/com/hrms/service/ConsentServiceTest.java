package com.hrms.service;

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
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsentServiceTest {

    private FakeConsentDao consentDao;
    private ConsentService consentService;
    private User patientUser;
    private User doctorUser;
    private Patient patient;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        FakeUserDao userDao = new FakeUserDao();
        FakeDoctorDao doctorDao = new FakeDoctorDao();
        FakePatientDao patientDao = new FakePatientDao();
        consentDao = new FakeConsentDao();
        FakeAuditDao auditDao = new FakeAuditDao();
        AuditService auditService = new AuditService(auditDao);
        AccessPolicy policy = new AccessPolicy(consentDao, doctorDao, auditService);
        consentService = new ConsentService(consentDao, doctorDao, patientDao, userDao, auditService, policy);

        patientUser = new User();
        patientUser.setUsername("asha_k");
        patientUser.setEmail("asha@example.com");
        patientUser.setRole(Role.PATIENT);
        patientUser.setActive(true);
        userDao.add(patientUser);

        patient = new Patient();
        patient.setUserId(patientUser.getUserId());
        patient.setPatientCode("PAT-000001");
        patient.setFullName("Asha Kumar");
        patient.setDateOfBirth(LocalDate.of(1981, 4, 12));
        patient.setGender(Gender.FEMALE);
        patient.setPhone("+919800000001");
        patientDao.add(patient);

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
}
