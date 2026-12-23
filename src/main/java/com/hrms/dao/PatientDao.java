package com.hrms.dao;

import com.hrms.model.Patient;
import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface PatientDao {
    Optional<Patient> findById(int patientId);
    Optional<Patient> findByUserId(int userId);
    Optional<Patient> findByCode(String patientCode);
    int insert(Connection conn, Patient patient);
    void updatePatientCode(Connection conn, int patientId, String patientCode);
    void updateContact(Connection conn, int patientId, String phone, String address,
                       String emergencyContactName, String emergencyContactPhone);
    List<Patient> search(String text);
}
