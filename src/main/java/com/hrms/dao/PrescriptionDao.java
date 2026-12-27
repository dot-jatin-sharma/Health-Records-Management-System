package com.hrms.dao;

import com.hrms.model.Prescription;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.Optional;

public interface PrescriptionDao {
    Optional<Prescription> findById(int prescriptionId);
    Optional<Integer> findAuthorDoctorId(int prescriptionId);
    Optional<Integer> findPatientId(int prescriptionId);
    int insert(Connection conn, Prescription prescription);
    void update(Connection conn, int prescriptionId, String dosage, String frequency,
                LocalDate endDate, String instructions);
}
