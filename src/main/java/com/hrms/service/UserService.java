package com.hrms.service;

import com.hrms.dao.DoctorDao;
import com.hrms.dao.PatientDao;
import com.hrms.dao.UserDao;
import com.hrms.exception.DuplicateException;
import com.hrms.exception.NotFoundException;
import com.hrms.exception.ValidationException;
import com.hrms.model.AuditAction;
import com.hrms.model.BloodGroup;
import com.hrms.model.Doctor;
import com.hrms.model.DoctorRegistration;
import com.hrms.model.Patient;
import com.hrms.model.PatientRegistration;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.util.PasswordHasher;
import com.hrms.util.Tx;
import com.hrms.util.Validator;
import java.util.Arrays;
import java.util.List;

/**
 * Administrator user management service (M2, FR-2.1 to FR-2.3, FR-3.3, BR-01, BR-02, BR-04, BR-14).
 */
public class UserService {

    private static final int PAGE_SIZE = 10;

    private final UserDao userDao;
    private final DoctorDao doctorDao;
    private final PatientDao patientDao;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;

    public UserService(UserDao userDao, DoctorDao doctorDao, PatientDao patientDao,
                       AuditService auditService, AccessPolicy accessPolicy) {
        this.userDao = userDao;
        this.doctorDao = doctorDao;
        this.patientDao = patientDao;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
    }

    /**
     * Creates a new doctor account with must_change_password=true (FR-2.1, BR-01, BR-02, T1).
     */
    public Doctor createDoctor(User actingAdmin, DoctorRegistration reg) {
        accessPolicy.requireRole(actingAdmin, Role.ADMIN);

        String username = Validator.validateUsername(reg.getUsername());
        String email = Validator.validateEmail(reg.getEmail());
        Validator.validatePassword(reg.getPassword());
        String fullName = Validator.validateRequiredText(reg.getFullName(), "Full name", 100);
        String specialization = Validator.validateRequiredText(reg.getSpecialization(), "Specialization", 100);
        String license = Validator.validateRequiredText(reg.getLicenseNumber(), "License number", 50);
        String phone = Validator.validatePhone(reg.getPhone(), false);

        if (userDao.existsByUsername(username)) {
            throw new DuplicateException("Username '" + username + "' is already taken.");
        }
        if (userDao.existsByEmail(email, null)) {
            throw new DuplicateException("Email '" + email + "' is already registered.");
        }
        if (doctorDao.existsByLicense(license)) {
            throw new DuplicateException("License number '" + license + "' is already registered.");
        }

        String hash = PasswordHasher.hash(reg.getPassword());
        Arrays.fill(reg.getPassword(), '\0');

        return Tx.run(conn -> {
            User user = new User();
            user.setUsername(username);
            user.setPasswordHash(hash);
            user.setRole(Role.DOCTOR);
            user.setEmail(email);
            user.setActive(true);
            user.setMustChangePassword(true);
            int userId = userDao.insert(conn, user);

            Doctor doctor = new Doctor();
            doctor.setUserId(userId);
            doctor.setFullName(fullName);
            doctor.setSpecialization(specialization);
            doctor.setLicenseNumber(license);
            doctor.setPhone(phone);
            doctorDao.insert(conn, doctor);

            auditService.recordInTx(conn, actingAdmin.getUserId(), null, AuditAction.USER_CREATED,
                    "user", userId, "DOCTOR");
            return doctor;
        });
    }

    /**
     * Creates a new patient account with must_change_password=true (FR-2.1, FR-3.3, BR-01, BR-02).
     */
    public Patient createPatient(User actingAdmin, PatientRegistration reg) {
        accessPolicy.requireRole(actingAdmin, Role.ADMIN);

        String username = Validator.validateUsername(reg.getUsername());
        String email = Validator.validateEmail(reg.getEmail());
        Validator.validatePassword(reg.getPassword());
        String fullName = Validator.validateRequiredText(reg.getFullName(), "Full name", 100);
        Validator.validateNotFutureDate(reg.getDateOfBirth(), "Date of birth");
        if (reg.getGender() == null) {
            throw new ValidationException("Gender is required.");
        }
        BloodGroup bloodGroup = reg.getBloodGroup() == null ? BloodGroup.UNKNOWN : reg.getBloodGroup();
        String phone = Validator.validatePhone(reg.getPhone(), true);
        String address = Validator.validateOptionalText(reg.getAddress(), "Address", 255);
        String ecName = Validator.validateOptionalText(reg.getEmergencyContactName(), "Emergency contact name", 100);
        String ecPhone = Validator.validatePhone(reg.getEmergencyContactPhone(), false);

        if (userDao.existsByUsername(username)) {
            throw new DuplicateException("Username '" + username + "' is already taken.");
        }
        if (userDao.existsByEmail(email, null)) {
            throw new DuplicateException("Email '" + email + "' is already registered.");
        }

        String hash = PasswordHasher.hash(reg.getPassword());
        Arrays.fill(reg.getPassword(), '\0');

        return Tx.run(conn -> {
            User user = new User();
            user.setUsername(username);
            user.setPasswordHash(hash);
            user.setRole(Role.PATIENT);
            user.setEmail(email);
            user.setActive(true);
            user.setMustChangePassword(true);
            int userId = userDao.insert(conn, user);

            Patient patient = new Patient();
            patient.setPatientCode("TMP-" + userId);
            patient.setUserId(userId);
            patient.setFullName(fullName);
            patient.setDateOfBirth(reg.getDateOfBirth());
            patient.setGender(reg.getGender());
            patient.setBloodGroup(bloodGroup);
            patient.setPhone(phone);
            patient.setAddress(address);
            patient.setEmergencyContactName(ecName);
            patient.setEmergencyContactPhone(ecPhone);
            patient.setEmail(email);
            int patientId = patientDao.insert(conn, patient);

            String code = String.format("PAT-%06d", patientId);
            patientDao.updatePatientCode(conn, patientId, code);
            patient.setPatientCode(code);

            auditService.recordInTx(conn, actingAdmin.getUserId(), patientId, AuditAction.USER_CREATED,
                    "user", userId, "PATIENT");
            return patient;
        });
    }

    /**
     * Searches users by username, role, or full name, 10 rows per page (FR-2.2).
     */
    public List<User> search(User actingAdmin, String text, int page) {
        accessPolicy.requireRole(actingAdmin, Role.ADMIN);
        return userDao.search(text, Math.max(1, page), PAGE_SIZE);
    }

    /**
     * Activates or deactivates a user account while protecting self and last active admin (FR-2.3, BR-04, BR-14).
     */
    public void setActive(User actingAdmin, int targetUserId, boolean active) {
        accessPolicy.requireRole(actingAdmin, Role.ADMIN);

        User target = userDao.findById(targetUserId)
                .orElseThrow(() -> new NotFoundException("User not found."));

        if (!active && actingAdmin.getUserId() == targetUserId) {
            throw new ValidationException("You cannot deactivate your own account.");
        }
        if (!active && target.getRole() == Role.ADMIN && target.isActive() && userDao.countActiveAdmins() <= 1) {
            throw new ValidationException("Cannot deactivate the last active administrator.");
        }

        userDao.updateActive(targetUserId, active);
        AuditAction action = active ? AuditAction.USER_ACTIVATED : AuditAction.USER_DEACTIVATED;
        auditService.record(actingAdmin.getUserId(), null, action, "user", targetUserId, null);
    }

    /**
     * Resets a user's password to a 12-character temporary password (FR-2.3).
     */
    public String resetPassword(User actingAdmin, int targetUserId) {
        accessPolicy.requireRole(actingAdmin, Role.ADMIN);

        userDao.findById(targetUserId)
                .orElseThrow(() -> new NotFoundException("User not found."));

        String tempPassword = PasswordHasher.generateTempPassword();
        String hash = PasswordHasher.hash(tempPassword.toCharArray());
        userDao.updatePassword(targetUserId, hash, true);
        auditService.record(actingAdmin.getUserId(), null, AuditAction.PASSWORD_RESET,
                "user", targetUserId, "Target user " + targetUserId);
        return tempPassword;
    }
}
