package com.hrms.service;

import com.hrms.exception.AccessDeniedException;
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
import com.hrms.util.Tx;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    private FakeUserDao userDao;
    private FakePatientDao patientDao;
    private FakeAuditDao auditDao;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        Tx.setDirectExecutionForTests(true);
        userDao = new FakeUserDao();
        patientDao = new FakePatientDao();
        auditDao = new FakeAuditDao();
        AuditService auditService = new AuditService(auditDao);
        authService = new AuthService(userDao, patientDao, new FakeDoctorDao(), auditService);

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
        Tx.setDirectExecutionForTests(false);
    }

    @Test
    void unknownUserFailsWithGenericMessage() {
        assertThrows(AccessDeniedException.class,
                () -> authService.login("nobody", "Admin@1234".toCharArray()));
        assertEquals("LOGIN_FAILED", auditDao.entries.get(0).getAction());
    }

    @Test
    void inactiveUserRefused() {
        User u = userDao.findByUsername("admin").orElseThrow();
        u.setActive(false);
        assertThrows(AccessDeniedException.class,
                () -> authService.login("admin", "Admin@1234".toCharArray()));
    }

    @Test
    void fiveWrongPasswordsLockAccountEvenForCorrectPassword_T2() {
        for (int i = 0; i < 5; i++) {
            assertThrows(AccessDeniedException.class,
                    () -> authService.login("admin", "Wrong@1234".toCharArray()));
        }
        assertThrows(AccessDeniedException.class,
                () -> authService.login("admin", "Admin@1234".toCharArray()));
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
