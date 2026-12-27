package com.hrms.dao;

import com.hrms.model.Diagnosis;
import com.hrms.model.DiagnosisStatus;
import java.sql.Connection;
import java.util.Optional;

public interface DiagnosisDao {
    Optional<Diagnosis> findById(int diagnosisId);
    Optional<Integer> findAuthorDoctorId(int diagnosisId);
    Optional<Integer> findPatientId(int diagnosisId);
    int insert(Connection conn, Diagnosis diagnosis);
    void update(Connection conn, int diagnosisId, String description, DiagnosisStatus status);
}
