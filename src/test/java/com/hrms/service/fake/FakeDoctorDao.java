package com.hrms.service.fake;

import com.hrms.dao.DoctorDao;
import com.hrms.exception.DuplicateException;
import com.hrms.model.Doctor;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FakeDoctorDao implements DoctorDao {

    private final List<Doctor> doctors = new ArrayList<>();
    private int seq = 1;

    public void add(Doctor d) {
        if (d.getDoctorId() == 0) {
            d.setDoctorId(seq++);
        }
        doctors.add(d);
    }

    @Override
    public Optional<Doctor> findById(int doctorId) {
        return doctors.stream().filter(d -> d.getDoctorId() == doctorId).findFirst();
    }

    @Override
    public Optional<Doctor> findByUserId(int userId) {
        return doctors.stream().filter(d -> d.getUserId() == userId).findFirst();
    }

    @Override
    public boolean existsByLicense(String licenseNumber) {
        return doctors.stream().anyMatch(d -> d.getLicenseNumber().equals(licenseNumber));
    }

    @Override
    public int insert(Connection conn, Doctor doctor) {
        if (existsByLicense(doctor.getLicenseNumber())) {
            throw new DuplicateException(
                    "License number '" + doctor.getLicenseNumber() + "' is already registered.");
        }
        doctor.setDoctorId(seq++);
        doctors.add(doctor);
        return doctor.getDoctorId();
    }

    @Override
    public List<Doctor> searchActive(String text) {
        String q = text == null ? "" : text.trim().toLowerCase();
        return doctors.stream()
                .filter(d -> d.getFullName().toLowerCase().contains(q)
                        || d.getSpecialization().toLowerCase().contains(q))
                .toList();
    }
}
