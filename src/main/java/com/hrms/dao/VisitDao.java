package com.hrms.dao;

import com.hrms.model.Visit;
import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface VisitDao {
    Optional<Visit> findById(int visitId);
    int insert(Connection conn, Visit visit);
    void update(Connection conn, int visitId, String chiefComplaint, String observations);
    List<Visit> findByPatientAndDoctor(int patientId, int doctorId);
}
