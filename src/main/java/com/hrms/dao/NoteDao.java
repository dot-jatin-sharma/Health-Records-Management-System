package com.hrms.dao;

import com.hrms.model.DoctorNote;
import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface NoteDao {
    Optional<DoctorNote> findById(int noteId);
    int insert(Connection conn, DoctorNote note);
    void update(Connection conn, int noteId, String noteText, boolean sharedWithPatient);
    List<DoctorNote> findByPatientAndDoctor(int patientId, int doctorId);
    List<DoctorNote> findSharedByPatient(int patientId);
}
