package com.hrms.dao;

import com.hrms.model.AccessGrant;
import com.hrms.model.Patient;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ConsentDao {
    int countActive(int doctorId, int patientId);
    Optional<AccessGrant> findById(int grantId);
    int insert(AccessGrant grant);
    void revoke(int grantId, LocalDateTime revokedAt);
    List<AccessGrant> findByPatient(int patientId);
    List<Patient> findActivePatientsForDoctor(int doctorId);
}
