package com.hrms.service;

import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.AppException;
import com.hrms.exception.DuplicateException;
import com.hrms.model.AccessGrant;
import com.hrms.model.BloodGroup;
import com.hrms.model.ContactUpdate;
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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PatientServiceTest {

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

    private FakePatientDao patientDao;
    private FakeConsentDao consentDao;
    private FakeAuditDao auditDao;
    private PatientService patientService;
    private User adminUser;
    private User patientUser;
    private User otherPatientUser;
    private User doctorUser;
    private Doctor doctor;
    private Patient patient;
    private Patient otherPatient;

    @BeforeEach
    void setUp() {
        FakeUserDao userDao = new FakeUserDao();
        patientDao = new FakePatientDao();
        FakeDoctorDao doctorDao = new FakeDoctorDao();
        consentDao = new FakeConsentDao();
        auditDao = new FakeAuditDao();
        AuditService auditService = new AuditService(auditDao, patientDao);
        AccessPolicy policy = new AccessPolicy(consentDao, doctorDao, auditService);
        patientService = new PatientService(patientDao, doctorDao, userDao, auditService, policy, DIRECT_TX);

        adminUser = new User();
        adminUser.setUsername("admin");
        adminUser.setEmail("admin@hrms.local");
        adminUser.setRole(Role.ADMIN);
        adminUser.setActive(true);
        userDao.add(adminUser);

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

        patient = new Patient();
        patient.setUserId(patientUser.getUserId());
        patient.setPatientCode("PAT-000001");
        patient.setFullName("Asha Kumar");
        patient.setDateOfBirth(LocalDate.of(1981, 4, 12));
        patient.setGender(Gender.FEMALE);
        patient.setBloodGroup(BloodGroup.B_POS);
        patient.setEmail("asha@example.com");
        patient.setPhone("+919800000001");
        patient.setAddress("12 MG Road");
        patient.setEmergencyContactName("Vikram");
        patient.setEmergencyContactPhone("+919800000099");
        patientDao.add(patient);

        otherPatient = new Patient();
        otherPatient.setUserId(otherPatientUser.getUserId());
        otherPatient.setPatientCode("PAT-000002");
        otherPatient.setFullName("Ravi Shah");
        otherPatient.setDateOfBirth(LocalDate.of(1975, 9, 3));
        otherPatient.setGender(Gender.MALE);
        otherPatient.setBloodGroup(BloodGroup.O_POS);
        otherPatient.setEmail("ravi@example.com");
        otherPatient.setPhone("+919800000002");
        patientDao.add(otherPatient);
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

    @Test
    void patientCannotUpdateAnotherPatientsProfile() {
        ContactUpdate upd = new ContactUpdate();
        upd.setEmail("hack@example.com");
        upd.setPhone("+919999999999");

        assertThrows(AccessDeniedException.class,
                () -> patientService.updateContact(otherPatientUser, patient.getPatientId(), upd));
    }

    @Test
    void getByIdAndGetByCodeEnforceAuthorization() {
        // Own patient allowed
        assertEquals("PAT-000001", patientService.getById(patientUser, patient.getPatientId()).getPatientCode());
        assertEquals("Asha Kumar", patientService.getByCode(patientUser, "PAT-000001").getFullName());

        // Other patient denied
        assertThrows(AccessDeniedException.class,
                () -> patientService.getById(otherPatientUser, patient.getPatientId()));
        assertThrows(AccessDeniedException.class,
                () -> patientService.getByCode(otherPatientUser, "PAT-000001"));

        // Doctor without grant denied
        assertThrows(AccessDeniedException.class,
                () -> patientService.getById(doctorUser, patient.getPatientId()));
        assertThrows(AccessDeniedException.class,
                () -> patientService.getByCode(doctorUser, "PAT-000001"));

        // Doctor with grant allowed
        AccessGrant grant = new AccessGrant();
        grant.setDoctorId(doctor.getDoctorId());
        grant.setPatientId(patient.getPatientId());
        grant.setGrantType(GrantType.STANDARD);
        consentDao.insert(grant);
        assertEquals("PAT-000001", patientService.getById(doctorUser, patient.getPatientId()).getPatientCode());
        assertEquals("Asha Kumar", patientService.getByCode(doctorUser, "PAT-000001").getFullName());

        // Admin allowed
        assertEquals("PAT-000001", patientService.getById(adminUser, patient.getPatientId()).getPatientCode());
        assertEquals("Asha Kumar", patientService.getByCode(adminUser, "PAT-000001").getFullName());
    }

    @Test
    void searchVerifiesDoctorIdentityAndSanitizesContactFields() {
        assertThrows(AccessDeniedException.class,
                () -> patientService.search(doctorUser, doctor.getDoctorId() + 1, "Asha"));

        List<Patient> results = patientService.search(doctorUser, doctor.getDoctorId(), "Asha");
        assertEquals(1, results.size());
        Patient hit = results.get(0);
        assertEquals("PAT-000001", hit.getPatientCode());
        assertEquals("Asha Kumar", hit.getFullName());
        assertEquals(LocalDate.of(1981, 4, 12), hit.getDateOfBirth());
        assertNull(hit.getEmail());
        assertNull(hit.getPhone());
        assertNull(hit.getAddress());
        assertNull(hit.getEmergencyContactName());
        assertNull(hit.getEmergencyContactPhone());
    }

    @Test
    void findMinimalByCodeReturnsExactMatchSanitizedAndChecksDoctorIdentity() {
        assertThrows(AccessDeniedException.class,
                () -> patientService.findMinimalByCode(doctorUser, doctor.getDoctorId() + 1, "PAT-000001"));

        Patient hit = patientService.findMinimalByCode(doctorUser, doctor.getDoctorId(), "PAT-000001");
        assertEquals("PAT-000001", hit.getPatientCode());
        assertEquals("Asha Kumar", hit.getFullName());
        assertNull(hit.getEmail());
        assertNull(hit.getPhone());
        assertNull(hit.getAddress());
        assertNull(hit.getEmergencyContactName());
        assertNull(hit.getEmergencyContactPhone());
    }

    @Test
    void updateContactAuditsOnlyActuallyChangedFieldsIncludingClearedOptionalFields() {
        // Keep email & phone identical; clear address and emergency contact fields
        ContactUpdate upd = new ContactUpdate();
        upd.setEmail("asha@example.com");
        upd.setPhone("+919800000001");
        upd.setAddress("   ");
        upd.setEmergencyContactName("");
        upd.setEmergencyContactPhone(null);

        patientService.updateContact(patientUser, patient.getPatientId(), upd);

        assertEquals(1, auditDao.entries.size());
        assertEquals("address,emergency_contact_name,emergency_contact_phone",
                auditDao.entries.get(0).getDetails());

        // Second identical call should record no_fields_changed
        patientService.updateContact(patientUser, patient.getPatientId(), upd);
        assertEquals(2, auditDao.entries.size());
        assertEquals("no_fields_changed", auditDao.entries.get(1).getDetails());
    }
}
