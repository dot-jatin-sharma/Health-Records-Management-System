package com.hrms.service;

import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.AppException;
import com.hrms.exception.DuplicateException;
import com.hrms.exception.ValidationException;
import com.hrms.model.DoctorRegistration;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.service.fake.FakeAuditDao;
import com.hrms.service.fake.FakeConsentDao;
import com.hrms.service.fake.FakeDoctorDao;
import com.hrms.service.fake.FakePatientDao;
import com.hrms.service.fake.FakeUserDao;
import com.hrms.util.PasswordHasher;
import com.hrms.util.TxRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserServiceTest {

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
    private UserService userService;
    private User admin;
    private User doctorUser;

    @BeforeEach
    void setUp() {
        userDao = new FakeUserDao();
        FakeDoctorDao doctorDao = new FakeDoctorDao();
        FakePatientDao patientDao = new FakePatientDao();
        FakeAuditDao auditDao = new FakeAuditDao();
        AuditService auditService = new AuditService(auditDao, patientDao);
        AccessPolicy policy = new AccessPolicy(new FakeConsentDao(), doctorDao, auditService);
        userService = new UserService(userDao, doctorDao, patientDao, auditService, policy, DIRECT_TX);

        admin = new User();
        admin.setUsername("admin");
        admin.setPasswordHash(PasswordHasher.hash("Admin@1234".toCharArray()));
        admin.setRole(Role.ADMIN);
        admin.setEmail("admin@hrms.local");
        admin.setActive(true);
        userDao.add(admin);

        doctorUser = new User();
        doctorUser.setUsername("dr_rao");
        doctorUser.setPasswordHash(PasswordHasher.hash("Demo@1234".toCharArray()));
        doctorUser.setRole(Role.DOCTOR);
        doctorUser.setEmail("rao@hrms.local");
        doctorUser.setActive(true);
        userDao.add(doctorUser);
    }

    @Test
    void nonAdminRejected() {
        assertThrows(AccessDeniedException.class,
                () -> userService.createDoctor(doctorUser, buildDoctorReg("dr_new", "new@hrms.local", "MED-2001")));
        assertThrows(AccessDeniedException.class,
                () -> userService.setActive(doctorUser, admin.getUserId(), false));
        assertThrows(AccessDeniedException.class,
                () -> userService.resetPassword(doctorUser, admin.getUserId()));
    }

    @Test
    void duplicateUsernameEmailAndLicenseRejected() {
        userService.createDoctor(admin, buildDoctorReg("dr_one", "one@hrms.local", "MED-1001"));

        DuplicateException dupUser = assertThrows(DuplicateException.class,
                () -> userService.createDoctor(admin, buildDoctorReg("dr_one", "two@hrms.local", "MED-1002")));
        assertTrue(dupUser.getMessage().contains("dr_one"));

        DuplicateException dupEmail = assertThrows(DuplicateException.class,
                () -> userService.createDoctor(admin, buildDoctorReg("dr_two", "one@hrms.local", "MED-1002")));
        assertTrue(dupEmail.getMessage().contains("one@hrms.local"));

        DuplicateException dupLic = assertThrows(DuplicateException.class,
                () -> userService.createDoctor(admin, buildDoctorReg("dr_two", "two@hrms.local", "MED-1001")));
        assertTrue(dupLic.getMessage().contains("MED-1001"));
    }

    @Test
    void adminCannotDeactivateSelf() {
        assertThrows(ValidationException.class,
                () -> userService.setActive(admin, admin.getUserId(), false));
    }

    @Test
    void cannotDeactivateLastActiveAdmin() {
        User secondAdmin = new User();
        secondAdmin.setUsername("admin2");
        secondAdmin.setRole(Role.ADMIN);
        secondAdmin.setEmail("admin2@hrms.local");
        secondAdmin.setActive(true);
        userDao.add(secondAdmin);

        userService.setActive(secondAdmin, admin.getUserId(), false);
        assertEquals(1, userDao.countActiveAdminsForUpdate(null));

        assertThrows(ValidationException.class,
                () -> userService.setActive(admin, secondAdmin.getUserId(), false));
    }

    @Test
    void resetPasswordSetsMustChangePasswordTrue() {
        String temp = userService.resetPassword(admin, doctorUser.getUserId());
        assertNotNull(temp);
        User updated = userDao.findById(doctorUser.getUserId()).orElseThrow();
        assertTrue(updated.isMustChangePassword());
        assertTrue(PasswordHasher.verify(temp.toCharArray(), updated.getPasswordHash()));
    }

    private DoctorRegistration buildDoctorReg(String username, String email, String license) {
        DoctorRegistration reg = new DoctorRegistration();
        reg.setUsername(username);
        reg.setEmail(email);
        reg.setPassword("Demo@1234".toCharArray());
        reg.setFullName("Dr. Test");
        reg.setSpecialization("General");
        reg.setLicenseNumber(license);
        return reg;
    }
}
