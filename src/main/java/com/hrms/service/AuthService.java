package com.hrms.service;

import com.hrms.dao.DoctorDao;
import com.hrms.dao.PatientDao;
import com.hrms.dao.UserDao;
import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.NotFoundException;
import com.hrms.exception.ValidationException;
import com.hrms.model.AuditAction;
import com.hrms.model.BloodGroup;
import com.hrms.model.Doctor;
import com.hrms.model.Patient;
import com.hrms.model.PatientRegistration;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.util.PasswordHasher;
import com.hrms.util.Session;
import com.hrms.util.TxRunner;
import com.hrms.util.Validator;
import java.time.LocalDateTime;
import java.util.Arrays;

/**
 * Handles authentication, password changes, lockout, and patient self-registration
 * (M1, FR-1.1 to FR-1.6, FR-2.4, FR-3.3, BR-01 to BR-04).
 */
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCK_MINUTES = 15;
    private static final String INVALID_CREDENTIALS_MSG = "Invalid username or password.";

    private final UserDao userDao;
    private final PatientDao patientDao;
    private final DoctorDao doctorDao;
    private final AuditService auditService;
    private final TxRunner txRunner;

    public AuthService(UserDao userDao, PatientDao patientDao, DoctorDao doctorDao,
                       AuditService auditService, TxRunner txRunner) {
        this.userDao = userDao;
        this.patientDao = patientDao;
        this.doctorDao = doctorDao;
        this.auditService = auditService;
        this.txRunner = txRunner;
    }

    /**
     * Authenticates a user, enforces active status, lockout, and profile presence, and initializes Session
     * (FR-1.1, FR-1.3, BR-03, BR-04, T2).
     */
    public User login(String username, char[] password) {
        String cleanUsername = username == null ? "" : username.trim();
        User user = userDao.findByUsername(cleanUsername).orElse(null);
        if (user == null) {
            auditService.record(null, null, AuditAction.LOGIN_FAILED, "user", null, "UNKNOWN_USER");
            throw new AccessDeniedException(INVALID_CREDENTIALS_MSG);
        }
        if (!user.isActive()) {
            auditService.record(user.getUserId(), null, AuditAction.LOGIN_FAILED,
                    "user", user.getUserId(), "INACTIVE");
            throw new AccessDeniedException(INVALID_CREDENTIALS_MSG);
        }
        LocalDateTime now = LocalDateTime.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            auditService.record(user.getUserId(), null, AuditAction.LOGIN_FAILED,
                    "user", user.getUserId(), "LOCKED");
            throw new AccessDeniedException(INVALID_CREDENTIALS_MSG);
        }

        if (!PasswordHasher.verify(password, user.getPasswordHash())) {
            int attempts = user.getFailedAttempts() + 1;
            LocalDateTime lockedUntil = attempts >= MAX_FAILED_ATTEMPTS ? now.plusMinutes(LOCK_MINUTES) : null;
            userDao.updateLoginFailure(user.getUserId(), attempts, lockedUntil);
            auditService.record(user.getUserId(), null, AuditAction.LOGIN_FAILED,
                    "user", user.getUserId(), "WRONG_PASSWORD");
            throw new AccessDeniedException(INVALID_CREDENTIALS_MSG);
        }

        Integer doctorId = null;
        Integer patientId = null;
        if (user.getRole() == Role.DOCTOR) {
            doctorId = doctorDao.findByUserId(user.getUserId()).map(Doctor::getDoctorId).orElse(null);
            if (doctorId == null) {
                auditService.record(user.getUserId(), null, AuditAction.LOGIN_FAILED,
                        "user", user.getUserId(), "MISSING_DOCTOR_PROFILE");
                throw new AccessDeniedException("Doctor profile not found. Contact administrator.");
            }
        } else if (user.getRole() == Role.PATIENT) {
            patientId = patientDao.findByUserId(user.getUserId()).map(Patient::getPatientId).orElse(null);
            if (patientId == null) {
                auditService.record(user.getUserId(), null, AuditAction.LOGIN_FAILED,
                        "user", user.getUserId(), "MISSING_PATIENT_PROFILE");
                throw new AccessDeniedException("Patient profile not found. Contact administrator.");
            }
        }

        userDao.updateLoginSuccess(user.getUserId(), now);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setLastLogin(now);

        Session.set(user, doctorId, patientId);
        auditService.record(user.getUserId(), patientId, AuditAction.LOGIN, "user", user.getUserId(), null);
        return user;
    }

    /**
     * Logs out the current session and records LOGOUT audit entry (FR-1.4, A13).
     */
    public void logout() {
        User current = Session.currentUser();
        if (current != null) {
            auditService.record(current.getUserId(), null, AuditAction.LOGOUT, "user", current.getUserId(), null);
            Session.clear();
        }
    }

    /**
     * Changes the acting user's own password after verifying the current password (FR-1.5, FR-1.6, BR-02).
     */
    public void changePassword(User actingUser, int userId, char[] currentPassword, char[] newPassword) {
        if (actingUser == null || actingUser.getUserId() != userId) {
            throw new AccessDeniedException("You can change only your own password.");
        }
        User user = userDao.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found."));
        if (!PasswordHasher.verify(currentPassword, user.getPasswordHash())) {
            throw new ValidationException("Current password is incorrect.");
        }
        Validator.validatePassword(newPassword);
        String newHash = PasswordHasher.hash(newPassword);
        userDao.updatePassword(userId, newHash, false);
        user.setPasswordHash(newHash);
        user.setMustChangePassword(false);
        auditService.record(userId, null, AuditAction.PASSWORD_CHANGED, "user", userId, null);
    }

    /**
     * Self-registers a new patient account and generates a unique PAT-xxxxxx code
     * (FR-2.4, FR-3.3, BR-01, BR-02, T1).
     */
    public Patient selfRegisterPatient(PatientRegistration reg) {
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

        String hash = PasswordHasher.hash(reg.getPassword());
        Arrays.fill(reg.getPassword(), '\0');

        return txRunner.run(conn -> {
            User user = new User();
            user.setUsername(username);
            user.setPasswordHash(hash);
            user.setRole(Role.PATIENT);
            user.setEmail(email);
            user.setActive(true);
            user.setMustChangePassword(false);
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

            auditService.recordInTx(conn, userId, patientId, AuditAction.PATIENT_REGISTERED,
                    "patient", patientId, "SELF_REGISTER");
            return patient;
        });
    }
}
