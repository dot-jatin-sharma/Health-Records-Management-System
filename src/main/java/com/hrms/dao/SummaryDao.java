package com.hrms.dao;

import com.hrms.model.Allergy;
import com.hrms.model.ChronicCondition;
import com.hrms.model.DoctorNote;
import com.hrms.model.DoctorSummary;
import com.hrms.model.HistoryRow;
import com.hrms.model.LabResult;
import com.hrms.model.Page;
import com.hrms.model.Prescription;
import com.hrms.model.RecordType;
import com.hrms.model.Vaccination;
import com.hrms.model.Visit;
import java.time.LocalDate;
import java.util.List;

public interface SummaryDao {
    List<DoctorSummary> findTreatingDoctors(int patientId);
    List<Allergy> findActiveAllergies(int patientId, Integer doctorId);
    List<ChronicCondition> findActiveConditions(int patientId, Integer doctorId);
    List<Prescription> findCurrentMedications(int patientId, Integer doctorId);
    List<Visit> findRecentVisits(int patientId, Integer doctorId, int limit);
    List<LabResult> findRecentLabs(int patientId, Integer doctorId, int limit);
    List<Vaccination> findVaccinations(int patientId, Integer doctorId);
    List<DoctorNote> findSharedNotes(int patientId);
    Page<HistoryRow> findHistory(int patientId, Integer doctorId, RecordType type,
                                 LocalDate from, LocalDate to, int page, int pageSize);
}
