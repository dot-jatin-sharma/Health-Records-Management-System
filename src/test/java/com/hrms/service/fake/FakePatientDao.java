package com.hrms.service.fake;

import com.hrms.dao.PatientDao;
import com.hrms.model.Patient;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FakePatientDao implements PatientDao {

    private final List<Patient> patients = new ArrayList<>();
    private int seq = 1;

    public void add(Patient p) {
        if (p.getPatientId() == 0) {
            p.setPatientId(seq++);
        }
        patients.add(p);
    }

    @Override
    public Optional<Patient> findById(int patientId) {
        return patients.stream().filter(p -> p.getPatientId() == patientId).findFirst();
    }

    @Override
    public Optional<Patient> findByUserId(int userId) {
        return patients.stream().filter(p -> p.getUserId() == userId).findFirst();
    }

    @Override
    public Optional<Patient> findByCode(String patientCode) {
        return patients.stream().filter(p -> p.getPatientCode().equals(patientCode)).findFirst();
    }

    @Override
    public int insert(Connection conn, Patient patient) {
        patient.setPatientId(seq++);
        patients.add(patient);
        return patient.getPatientId();
    }

    @Override
    public void updatePatientCode(Connection conn, int patientId, String patientCode) {
        findById(patientId).ifPresent(p -> p.setPatientCode(patientCode));
    }

    @Override
    public void updateContact(Connection conn, int patientId, String phone, String address,
                              String emergencyContactName, String emergencyContactPhone) {
        findById(patientId).ifPresent(p -> {
            p.setPhone(phone);
            p.setAddress(address);
            p.setEmergencyContactName(emergencyContactName);
            p.setEmergencyContactPhone(emergencyContactPhone);
        });
    }

    @Override
    public List<Patient> search(String text) {
        String q = text == null ? "" : text.trim().toLowerCase();
        return patients.stream()
                .filter(p -> p.getPatientCode().equalsIgnoreCase(q)
                        || p.getFullName().toLowerCase().contains(q)
                        || p.getPhone().contains(q))
                .toList();
    }
}
