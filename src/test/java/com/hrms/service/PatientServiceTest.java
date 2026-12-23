package com.hrms.service;

import com.hrms.exception.DuplicateException;
import com.hrms.model.BloodGroup;
import com.hrms.model.ContactUpdate;
import com.hrms.model.Gender;
import com.hrms.model.Patient;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.service.fake.FakeAuditDao;
import com.hrms.service.fake.FakeConsentDao;
import com.hrms.service.fake.FakeDoctorDao;
import com.hrms.service.fake.FakePatientDao;
import com.hrms.service.fake.FakeUserDao;
import com.hrms.util.Tx;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PatientServiceTest {

    private FakePatientDao patientDao;
    private PatientService patientService;
    private User patientUser;
    private Patient patient;

    @BeforeEach
    void setUp() {
        Tx.setDirectExecutionForTests(true);
        FakeUserDao userDao = new FakeUserDao();
        patientDao = new FakePatientDao();
        FakeAuditDao auditDao = new FakeAuditDao();
        AuditService auditService = new AuditService(auditDao);
        AccessPolicy policy = new AccessPolicy(new FakeConsentDao(), new FakeDoctorDao(), auditService);
        patientService = new PatientService(patientDao, userDao, auditService, policy);

        patientUser = new User();
        patientUser.setUsername("asha_k");
        patientUser.setEmail("asha@example.com");
        patientUser.setRole(Role.PATIENT);
        patientUser.setActive(true);
        userDao.add(patientUser);

        User other = new User();
        other.setUsername("ravi_s");
        other.setEmail("ravi@example.com");
        other.setRole(Role.PATIENT);
        other.setActive(true);
        userDao.add(other);

        patient = new Patient();
        patient.setUserId(patientUser.getUserId());
        patient.setPatientCode("PAT-000001");
        patient.setFullName("Asha Kumar");
        patient.setDateOfBirth(LocalDate.of(1981, 4, 12));
        patient.setGender(Gender.FEMALE);
        patient.setBloodGroup(BloodGroup.B_POS);
        patient.setPhone("+919800000001");
        patientDao.add(patient);
    }

    @AfterEach
    void tearDown() {
        Tx.setDirectExecutionForTests(false);
    }

    @Test
    void contactUpdateChangesOnlyContactFields() {
        ContactUpdate upd = new ContactUpdate();
        upd.setEmail("asha.new@example.com");
        upd.setPhone("+919999999999");
        upd.setAddress("New Address");

        patientService.updateContact(patientUser, patient.getPatientId(), upd);

        Patient updated = patientDao.findById(patient.getPatientId()).orElseThrow();
        assertEquals("+919999999999", updated.getPhone());
        assertEquals("New Address", updated.getAddress());
        assertEquals("Asha Kumar", updated.getFullName());
        assertEquals(BloodGroup.B_POS, updated.getBloodGroup());
    }

    @Test
    void duplicateEmailOnContactUpdateRejected() {
        ContactUpdate upd = new ContactUpdate();
        upd.setEmail("ravi@example.com");
        upd.setPhone("+919999999999");

        assertThrows(DuplicateException.class,
                () -> patientService.updateContact(patientUser, patient.getPatientId(), upd));
    }
}
