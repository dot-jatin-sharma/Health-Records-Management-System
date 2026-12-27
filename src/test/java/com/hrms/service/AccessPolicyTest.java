package com.hrms.service;

import com.hrms.exception.AccessDeniedException;
import com.hrms.model.AccessGrant;
import com.hrms.model.Doctor;
import com.hrms.model.GrantType;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.service.fake.FakeAuditDao;
import com.hrms.service.fake.FakeConsentDao;
import com.hrms.service.fake.FakeDoctorDao;
import com.hrms.service.fake.FakePatientDao;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccessPolicyTest {

    private FakeConsentDao consentDao;
    private FakeAuditDao auditDao;
    private AccessPolicy accessPolicy;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        consentDao = new FakeConsentDao();
        FakeDoctorDao doctorDao = new FakeDoctorDao();
        auditDao = new FakeAuditDao();
        AuditService auditService = new AuditService(auditDao, new FakePatientDao());
        accessPolicy = new AccessPolicy(consentDao, doctorDao, auditService);

        doctor = new Doctor();
        doctor.setUserId(2);
        doctor.setFullName("Dr. Rao");
        doctor.setSpecialization("Cardiology");
        doctor.setLicenseNumber("MED-1001");
        doctorDao.add(doctor);
    }

    @Test
    void noGrantThrowsAndAuditsAccessDenied_T3() {
        assertThrows(AccessDeniedException.class,
                () -> accessPolicy.requireDoctorAccess(doctor.getDoctorId(), 99));
        assertEquals(1, auditDao.entries.size());
        assertEquals("ACCESS_DENIED", auditDao.entries.get(0).getAction());
    }

    @Test
    void activeStandardGrantPermitsAccess() {
        AccessGrant g = new AccessGrant();
        g.setDoctorId(doctor.getDoctorId());
        g.setPatientId(1);
        g.setGrantType(GrantType.STANDARD);
        consentDao.insert(g);

        assertDoesNotThrow(() -> accessPolicy.requireDoctorAccess(doctor.getDoctorId(), 1));
    }

    @Test
    void revokedGrantRefused() {
        AccessGrant g = new AccessGrant();
        g.setDoctorId(doctor.getDoctorId());
        g.setPatientId(1);
        g.setGrantType(GrantType.STANDARD);
        int id = consentDao.insert(g);
        consentDao.revoke(id, LocalDateTime.now());

        assertThrows(AccessDeniedException.class,
                () -> accessPolicy.requireDoctorAccess(doctor.getDoctorId(), 1));
    }

    @Test
    void expiredGrantRefused() {
        AccessGrant g = new AccessGrant();
        g.setDoctorId(doctor.getDoctorId());
        g.setPatientId(1);
        g.setGrantType(GrantType.STANDARD);
        g.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        consentDao.insert(g);

        assertThrows(AccessDeniedException.class,
                () -> accessPolicy.requireDoctorAccess(doctor.getDoctorId(), 1));
    }

    @Test
    void activeEmergencyGrantPermitsAccess() {
        AccessGrant g = new AccessGrant();
        g.setDoctorId(doctor.getDoctorId());
        g.setPatientId(1);
        g.setGrantType(GrantType.EMERGENCY);
        g.setReason("Emergency trauma");
        g.setExpiresAt(LocalDateTime.now().plusHours(24));
        consentDao.insert(g);

        assertDoesNotThrow(() -> accessPolicy.requireDoctorAccess(doctor.getDoctorId(), 1));
    }

    @Test
    void ownEntryPermittedAndForeignEntryDenied_T7() {
        assertDoesNotThrow(() -> accessPolicy.requireOwnEntry(1, 1));
        assertThrows(AccessDeniedException.class, () -> accessPolicy.requireOwnEntry(1, 2));
    }

    @Test
    void roleCheckRejectsWrongRole() {
        User admin = new User();
        admin.setRole(Role.ADMIN);
        assertThrows(AccessDeniedException.class, () -> accessPolicy.requireRole(admin, Role.DOCTOR));
    }
}
