package com.hrms.service;

import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.AppException;
import com.hrms.exception.DuplicateException;
import com.hrms.model.Gender;
import com.hrms.model.Patient;
import com.hrms.model.PatientRegistration;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.service.fake.FakeAuditDao;
import com.hrms.service.fake.FakeDoctorDao;
import com.hrms.service.fake.FakePatientDao;
import com.hrms.service.fake.FakeUserDao;
import com.hrms.util.PasswordHasher;
import com.hrms.util.Session;
import com.hrms.util.TxRunner;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    private static final TxRunner DIRECT_TX = new TxRunner() {
        @Override
        public <T> T run(com.hrms.util.Tx.SqlWork<T> work) {
            try {
                return work.execute(null);
            } catch (AppException e) {
                throw e;
            } catch (Exception e) {
                throw new AppException("Test tx failed", e);
            }
        }
    };

    private FakeUserDao userDao;
    private FakePatientDao patientDao;
    private FakeAuditDao auditDao;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userDao = new FakeUserDao();
        patientDao = new FakePatientDao();
        auditDao = new FakeAuditDao();
        AuditService auditService = new AuditService(auditDao, patientDao);
        authService = new AuthService(userDao, patientDao, new FakeDoctorDao(), auditService, DIRECT_TX);

        User admin = new User();
        admin.setUsername("admin");
        admin.setPasswordHash(PasswordHasher.hash("Admin@1234".toCharArray()));
        admin.setRole(Role.ADMIN);
        admin.setEmail("admin@hrms.local");
        admin.setActive(true);
        admin.setMustChangePassword(true);
        userDao.add(admin);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void unknownUserFailsWithGenericMessage() {
        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> authService.login("nobody", "Admin@1234".toCharArray()));
        assertEquals("Invalid username or password.", ex.getMessage());
        assertEquals("LOGIN_FAILED", auditDao.entries.get(0).getAction());
        assertEquals("UNKNOWN_USER", auditDao.entries.get(0).getDetails());
    }

    @Test
    void inactiveUserRefusedWithGenericMessageAndAudited() {
        User u = userDao.findByUsername("admin").orElseThrow();
        u.setActive(false);
        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> authService.login("admin", "Admin@1234".toCharArray()));
        assertEquals("Invalid username or password.", ex.getMessage());
        assertEquals("INACTIVE", auditDao.entries.get(0).getDetails());
    }

    @Test
    void fiveWrongPasswordsLockAccountEvenForCorrectPassword_T2() {
        for (int i = 0; i < 5; i++) {
            AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                    () -> authService.login("admin", "Wrong@1234".toCharArray()));
            assertEquals("Invalid username or password.", ex.getMessage());
            assertEquals("WRONG_PASSWORD", auditDao.entries.get(i).getDetails());
        }
        AccessDeniedException lockedEx = assertThrows(AccessDeniedException.class,
                () -> authService.login("admin", "Admin@1234".toCharArray()));
        assertEquals("Invalid username or password.", lockedEx.getMessage());
        assertEquals("LOCKED", auditDao.entries.get(5).getDetails());
    }

    @Test
    void doctorWithoutProfileRefusedAndSessionNotPopulated() {
        User orphanDoc = new User();
        orphanDoc.setUsername("orphan_doc");
        orphanDoc.setPasswordHash(PasswordHasher.hash("Demo@1234".toCharArray()));
        orphanDoc.setRole(Role.DOCTOR);
        orphanDoc.setEmail("orphan@hrms.local");
        orphanDoc.setActive(true);
        userDao.add(orphanDoc);

        assertThrows(AccessDeniedException.class,
                () -> authService.login("orphan_doc", "Demo@1234".toCharArray()));
        assertFalse(Session.isLoggedIn());
        assertEquals("MISSING_DOCTOR_PROFILE", auditDao.entries.get(0).getDetails());
    }

    @Test
    void patientWithoutProfileRefusedAndSessionNotPopulated() {
        User orphanPat = new User();
        orphanPat.setUsername("orphan_pat");
        orphanPat.setPasswordHash(PasswordHasher.hash("Demo@1234".toCharArray()));
        orphanPat.setRole(Role.PATIENT);
        orphanPat.setEmail("orphanpat@hrms.local");
        orphanPat.setActive(true);
        userDao.add(orphanPat);

        assertThrows(AccessDeniedException.class,
                () -> authService.login("orphan_pat", "Demo@1234".toCharArray()));
        assertFalse(Session.isLoggedIn());
        assertEquals("MISSING_PATIENT_PROFILE", auditDao.entries.get(0).getDetails());
    }

    @Test
    void changePasswordRejectsDifferentActingUser() {
        User admin = userDao.findByUsername("admin").orElseThrow();
        User other = new User();
        other.setUserId(99);
        other.setRole(Role.ADMIN);

        assertThrows(AccessDeniedException.class,
                () -> authService.changePassword(other, admin.getUserId(),
                        "Admin@1234".toCharArray(), "NewPass@123".toCharArray()));
    }

    @Test
    void successfulLoginResetsCountersAndReturnsMustChangeFlag() {
        assertThrows(AccessDeniedException.class,
                () -> authService.login("admin", "Wrong@1234".toCharArray()));
        User loggedIn = authService.login("admin", "Admin@1234".toCharArray());
        assertEquals(0, loggedIn.getFailedAttempts());
        assertTrue(loggedIn.isMustChangePassword());
    }

    @Test
    void duplicateUsernameRegistrationRejected_T1() {
        PatientRegistration reg = new PatientRegistration();
        reg.setUsername("admin");
        reg.setPassword("Demo@1234".toCharArray());
        reg.setEmail("new@example.com");
        reg.setFullName("New Patient");
        reg.setDateOfBirth(LocalDate.of(1990, 1, 1));
        reg.setGender(Gender.FEMALE);
        reg.setPhone("+919800001111");

        DuplicateException ex = assertThrows(DuplicateException.class,
                () -> authService.selfRegisterPatient(reg));
        assertTrue(ex.getMessage().contains("admin"));
    }

    @Test
    void selfRegistrationGeneratesPatCode() {
        PatientRegistration reg = new PatientRegistration();
        reg.setUsername("new_pat");
        reg.setPassword("Demo@1234".toCharArray());
        reg.setEmail("newpat@example.com");
        reg.setFullName("New Patient");
        reg.setDateOfBirth(LocalDate.of(1990, 1, 1));
        reg.setGender(Gender.MALE);
        reg.setPhone("+919800001112");

        Patient p = authService.selfRegisterPatient(reg);
        assertTrue(p.getPatientCode().startsWith("PAT-"));
    }
}
