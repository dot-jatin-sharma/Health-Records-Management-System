package com.hrms.dao;

import com.hrms.model.Doctor;
import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface DoctorDao {
    Optional<Doctor> findById(int doctorId);
    Optional<Doctor> findByUserId(int userId);
    boolean existsByLicense(String licenseNumber);
    int insert(Connection conn, Doctor doctor);
    List<Doctor> searchActive(String text);
}
