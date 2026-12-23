package com.hrms.dao.jdbc;

import com.hrms.dao.SummaryDao;
import com.hrms.exception.AppException;
import com.hrms.model.Allergy;
import com.hrms.model.ChronicCondition;
import com.hrms.model.DoctorNote;
import com.hrms.model.DoctorSummary;
import com.hrms.model.HistoryRow;
import com.hrms.model.LabResult;
import com.hrms.model.Prescription;
import com.hrms.model.RecordType;
import com.hrms.model.Severity;
import com.hrms.model.Vaccination;
import com.hrms.model.Visit;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcSummaryDao implements SummaryDao {

    private static final Logger LOG = Logger.getLogger(JdbcSummaryDao.class.getName());

    @Override
    public List<DoctorSummary> findTreatingDoctors(int patientId) {
        // Q1: treating doctors of a patient
        String sql = "SELECT d.doctor_id, d.full_name, d.specialization, "
                + "COALESCE(v.visit_count, 0) AS visit_count, v.last_visit "
                + "FROM doctors d "
                + "JOIN ( "
                + "  SELECT doctor_id FROM visits WHERE patient_id = ? "
                + "  UNION SELECT ordered_by FROM lab_results WHERE patient_id = ? "
                + "  UNION SELECT administered_by FROM vaccinations WHERE patient_id = ? "
                + "  UNION SELECT recorded_by FROM allergies WHERE patient_id = ? "
                + "  UNION SELECT recorded_by FROM chronic_conditions WHERE patient_id = ? "
                + "  UNION SELECT doctor_id FROM doctor_notes WHERE patient_id = ? "
                + ") x ON x.doctor_id = d.doctor_id "
                + "LEFT JOIN ( "
                + "  SELECT doctor_id, COUNT(*) AS visit_count, MAX(visit_date) AS last_visit "
                + "  FROM visits WHERE patient_id = ? GROUP BY doctor_id "
                + ") v ON v.doctor_id = d.doctor_id "
                + "ORDER BY d.full_name";
        List<DoctorSummary> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 1; i <= 7; i++) {
                ps.setInt(i, patientId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DoctorSummary ds = new DoctorSummary();
                    ds.setDoctorId(rs.getInt("doctor_id"));
                    ds.setFullName(rs.getString("full_name"));
                    ds.setSpecialization(rs.getString("specialization"));
                    ds.setVisitCount(rs.getInt("visit_count"));
                    ds.setLastVisit(JdbcUtil.getLocalDate(rs, "last_visit"));
                    list.add(ds);
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding treating doctors", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<Allergy> findActiveAllergies(int patientId, Integer doctorId) {
        // Q2
        String sql = doctorId != null
                ? "SELECT * FROM allergies WHERE patient_id = ? AND recorded_by = ? AND is_active = TRUE "
                  + "ORDER BY FIELD(severity, 'SEVERE', 'MODERATE', 'MILD')"
                : "SELECT * FROM allergies WHERE patient_id = ? AND is_active = TRUE "
                  + "ORDER BY FIELD(severity, 'SEVERE', 'MODERATE', 'MILD')";
        List<Allergy> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            if (doctorId != null) {
                ps.setInt(2, doctorId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Allergy a = new Allergy();
                    a.setAllergyId(rs.getInt("allergy_id"));
                    a.setPatientId(rs.getInt("patient_id"));
                    a.setSubstance(rs.getString("substance"));
                    a.setReaction(rs.getString("reaction"));
                    a.setSeverity(Severity.valueOf(rs.getString("severity")));
                    a.setActive(rs.getBoolean("is_active"));
                    a.setRecordedBy(rs.getInt("recorded_by"));
                    list.add(a);
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding active allergies", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<ChronicCondition> findActiveConditions(int patientId, Integer doctorId) {
        // Q3
        String sql = doctorId != null
                ? "SELECT * FROM chronic_conditions WHERE patient_id = ? AND recorded_by = ? "
                  + "AND is_active = TRUE ORDER BY diagnosed_date"
                : "SELECT * FROM chronic_conditions WHERE patient_id = ? "
                  + "AND is_active = TRUE ORDER BY diagnosed_date";
        List<ChronicCondition> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            if (doctorId != null) {
                ps.setInt(2, doctorId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ChronicCondition c = new ChronicCondition();
                    c.setConditionId(rs.getInt("condition_id"));
                    c.setPatientId(rs.getInt("patient_id"));
                    c.setConditionName(rs.getString("condition_name"));
                    c.setDiagnosedDate(JdbcUtil.getLocalDate(rs, "diagnosed_date"));
                    c.setActive(rs.getBoolean("is_active"));
                    c.setRemarks(rs.getString("remarks"));
                    c.setRecordedBy(rs.getInt("recorded_by"));
                    list.add(c);
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding active conditions", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<Prescription> findCurrentMedications(int patientId, Integer doctorId) {
        // Q4
        String sql = doctorId != null
                ? "SELECT p.* FROM prescriptions p JOIN visits v ON v.visit_id = p.visit_id "
                  + "WHERE v.patient_id = ? AND v.doctor_id = ? "
                  + "AND p.start_date <= CURDATE() AND (p.end_date IS NULL OR p.end_date >= CURDATE()) "
                  + "ORDER BY p.start_date DESC"
                : "SELECT p.* FROM prescriptions p JOIN visits v ON v.visit_id = p.visit_id "
                  + "WHERE v.patient_id = ? "
                  + "AND p.start_date <= CURDATE() AND (p.end_date IS NULL OR p.end_date >= CURDATE()) "
                  + "ORDER BY p.start_date DESC";
        List<Prescription> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            if (doctorId != null) {
                ps.setInt(2, doctorId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Prescription p = new Prescription();
                    p.setPrescriptionId(rs.getInt("prescription_id"));
                    p.setVisitId(rs.getInt("visit_id"));
                    p.setDrugName(rs.getString("drug_name"));
                    p.setDosage(rs.getString("dosage"));
                    p.setFrequency(rs.getString("frequency"));
                    p.setStartDate(JdbcUtil.getLocalDate(rs, "start_date"));
                    p.setEndDate(JdbcUtil.getLocalDate(rs, "end_date"));
                    p.setInstructions(rs.getString("instructions"));
                    list.add(p);
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding current medications", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<Visit> findRecentVisits(int patientId, Integer doctorId, int limit) {
        // Q5
        String sql = doctorId != null
                ? "SELECT v.visit_id, v.patient_id, v.doctor_id, v.visit_date, v.chief_complaint, "
                  + "GROUP_CONCAT(g.description SEPARATOR '; ') AS diagnoses "
                  + "FROM visits v LEFT JOIN diagnoses g ON g.visit_id = v.visit_id "
                  + "WHERE v.patient_id = ? AND v.doctor_id = ? "
                  + "GROUP BY v.visit_id, v.patient_id, v.doctor_id, v.visit_date, v.chief_complaint "
                  + "ORDER BY v.visit_date DESC, v.visit_id DESC LIMIT ?"
                : "SELECT v.visit_id, v.patient_id, v.doctor_id, v.visit_date, v.chief_complaint, "
                  + "GROUP_CONCAT(g.description SEPARATOR '; ') AS diagnoses "
                  + "FROM visits v LEFT JOIN diagnoses g ON g.visit_id = v.visit_id "
                  + "WHERE v.patient_id = ? "
                  + "GROUP BY v.visit_id, v.patient_id, v.doctor_id, v.visit_date, v.chief_complaint "
                  + "ORDER BY v.visit_date DESC, v.visit_id DESC LIMIT ?";
        List<Visit> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            if (doctorId != null) {
                ps.setInt(2, doctorId);
                ps.setInt(3, limit);
            } else {
                ps.setInt(2, limit);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Visit v = new Visit();
                    v.setVisitId(rs.getInt("visit_id"));
                    v.setPatientId(rs.getInt("patient_id"));
                    v.setDoctorId(rs.getInt("doctor_id"));
                    v.setVisitDate(JdbcUtil.getLocalDate(rs, "visit_date"));
                    v.setChiefComplaint(rs.getString("chief_complaint"));
                    v.setDiagnosesSummary(rs.getString("diagnoses"));
                    list.add(v);
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding recent visits", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<LabResult> findRecentLabs(int patientId, Integer doctorId, int limit) {
        // Q6
        String sql = doctorId != null
                ? "SELECT * FROM lab_results WHERE patient_id = ? AND ordered_by = ? "
                  + "ORDER BY test_date DESC, lab_id DESC LIMIT ?"
                : "SELECT * FROM lab_results WHERE patient_id = ? "
                  + "ORDER BY test_date DESC, lab_id DESC LIMIT ?";
        List<LabResult> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            if (doctorId != null) {
                ps.setInt(2, doctorId);
                ps.setInt(3, limit);
            } else {
                ps.setInt(2, limit);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LabResult l = new LabResult();
                    l.setLabId(rs.getInt("lab_id"));
                    l.setPatientId(rs.getInt("patient_id"));
                    l.setOrderedBy(rs.getInt("ordered_by"));
                    l.setTestName(rs.getString("test_name"));
                    l.setResultValue(rs.getString("result_value"));
                    l.setUnit(rs.getString("unit"));
                    l.setRefLow(rs.getBigDecimal("ref_low"));
                    l.setRefHigh(rs.getBigDecimal("ref_high"));
                    l.setTestDate(JdbcUtil.getLocalDate(rs, "test_date"));
                    list.add(l);
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding recent labs", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<Vaccination> findVaccinations(int patientId, Integer doctorId) {
        // Q7
        String sql = doctorId != null
                ? "SELECT * FROM vaccinations WHERE patient_id = ? AND administered_by = ? "
                  + "ORDER BY date_given DESC, vaccination_id DESC"
                : "SELECT * FROM vaccinations WHERE patient_id = ? "
                  + "ORDER BY date_given DESC, vaccination_id DESC";
        List<Vaccination> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            if (doctorId != null) {
                ps.setInt(2, doctorId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Vaccination v = new Vaccination();
                    v.setVaccinationId(rs.getInt("vaccination_id"));
                    v.setPatientId(rs.getInt("patient_id"));
                    v.setVaccineName(rs.getString("vaccine_name"));
                    v.setDoseNumber(rs.getInt("dose_number"));
                    v.setDateGiven(JdbcUtil.getLocalDate(rs, "date_given"));
                    v.setNextDueDate(JdbcUtil.getLocalDate(rs, "next_due_date"));
                    v.setAdministeredBy(rs.getInt("administered_by"));
                    list.add(v);
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding vaccinations", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<DoctorNote> findSharedNotes(int patientId) {
        String sql = "SELECT * FROM doctor_notes WHERE patient_id = ? AND shared_with_patient = TRUE "
                + "ORDER BY created_at DESC";
        List<DoctorNote> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DoctorNote n = new DoctorNote();
                    n.setNoteId(rs.getInt("note_id"));
                    n.setPatientId(rs.getInt("patient_id"));
                    n.setDoctorId(rs.getInt("doctor_id"));
                    n.setVisitId(JdbcUtil.getNullableInt(rs, "visit_id"));
                    n.setNoteText(rs.getString("note_text"));
                    n.setSharedWithPatient(rs.getBoolean("shared_with_patient"));
                    n.setCreatedAt(JdbcUtil.getLocalDateTime(rs, "created_at"));
                    list.add(n);
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding shared notes", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<HistoryRow> findHistory(int patientId, Integer doctorId, RecordType type,
                                        LocalDate from, LocalDate to) {
        List<HistoryRow> rows = new ArrayList<>();
        RecordType filter = type == null ? RecordType.ALL : type;

        if (filter == RecordType.ALL || filter == RecordType.VISIT) {
            for (Visit v : findRecentVisits(patientId, doctorId, 500)) {
                if (inRange(v.getVisitDate(), from, to)) {
                    String dx = v.getDiagnosesSummary() == null ? "" : " | Dx: " + v.getDiagnosesSummary();
                    rows.add(new HistoryRow(RecordType.VISIT, v.getVisitId(), v.getDoctorId(),
                            v.getVisitDate(), v.getChiefComplaint() + dx));
                }
            }
        }
        if (filter == RecordType.ALL || filter == RecordType.DIAGNOSIS) {
            addDiagnosisHistory(rows, patientId, doctorId, from, to);
        }
        if (filter == RecordType.ALL || filter == RecordType.PRESCRIPTION) {
            addPrescriptionHistory(rows, patientId, doctorId, from, to);
        }
        if (filter == RecordType.ALL || filter == RecordType.ALLERGY) {
            for (Allergy a : findActiveAllergies(patientId, doctorId)) {
                rows.add(new HistoryRow(RecordType.ALLERGY, a.getAllergyId(), a.getRecordedBy(),
                        null, a.getSubstance() + " (" + a.getSeverity() + ")"));
            }
        }
        if (filter == RecordType.ALL || filter == RecordType.CONDITION) {
            for (ChronicCondition c : findActiveConditions(patientId, doctorId)) {
                if (inRange(c.getDiagnosedDate(), from, to)) {
                    rows.add(new HistoryRow(RecordType.CONDITION, c.getConditionId(), c.getRecordedBy(),
                            c.getDiagnosedDate(), c.getConditionName()));
                }
            }
        }
        if (filter == RecordType.ALL || filter == RecordType.LAB) {
            for (LabResult l : findRecentLabs(patientId, doctorId, 500)) {
                if (inRange(l.getTestDate(), from, to)) {
                    String unit = l.getUnit() == null ? "" : " " + l.getUnit();
                    rows.add(new HistoryRow(RecordType.LAB, l.getLabId(), l.getOrderedBy(),
                            l.getTestDate(), l.getTestName() + ": " + l.getResultValue() + unit));
                }
            }
        }
        if (filter == RecordType.ALL || filter == RecordType.VACCINATION) {
            for (Vaccination v : findVaccinations(patientId, doctorId)) {
                if (inRange(v.getDateGiven(), from, to)) {
                    rows.add(new HistoryRow(RecordType.VACCINATION, v.getVaccinationId(), v.getAdministeredBy(),
                            v.getDateGiven(), v.getVaccineName() + " (Dose " + v.getDoseNumber() + ")"));
                }
            }
        }
        if (filter == RecordType.ALL || filter == RecordType.NOTE) {
            addNoteHistory(rows, patientId, doctorId, from, to);
        }

        rows.sort(Comparator.comparing(HistoryRow::getRecordDate,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return rows;
    }

    private void addDiagnosisHistory(List<HistoryRow> rows, int patientId, Integer doctorId,
                                     LocalDate from, LocalDate to) {
        String sql = doctorId != null
                ? "SELECT d.diagnosis_id, d.description, d.status, v.doctor_id, v.visit_date "
                  + "FROM diagnoses d JOIN visits v ON v.visit_id = d.visit_id "
                  + "WHERE v.patient_id = ? AND v.doctor_id = ?"
                : "SELECT d.diagnosis_id, d.description, d.status, v.doctor_id, v.visit_date "
                  + "FROM diagnoses d JOIN visits v ON v.visit_id = d.visit_id "
                  + "WHERE v.patient_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            if (doctorId != null) {
                ps.setInt(2, doctorId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate date = JdbcUtil.getLocalDate(rs, "visit_date");
                    if (inRange(date, from, to)) {
                        rows.add(new HistoryRow(RecordType.DIAGNOSIS, rs.getInt("diagnosis_id"),
                                rs.getInt("doctor_id"), date,
                                rs.getString("description") + " [" + rs.getString("status") + "]"));
                    }
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error loading diagnosis history", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private void addPrescriptionHistory(List<HistoryRow> rows, int patientId, Integer doctorId,
                                        LocalDate from, LocalDate to) {
        String sql = doctorId != null
                ? "SELECT p.prescription_id, p.drug_name, p.dosage, p.frequency, p.start_date, v.doctor_id "
                  + "FROM prescriptions p JOIN visits v ON v.visit_id = p.visit_id "
                  + "WHERE v.patient_id = ? AND v.doctor_id = ?"
                : "SELECT p.prescription_id, p.drug_name, p.dosage, p.frequency, p.start_date, v.doctor_id "
                  + "FROM prescriptions p JOIN visits v ON v.visit_id = p.visit_id "
                  + "WHERE v.patient_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            if (doctorId != null) {
                ps.setInt(2, doctorId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate date = JdbcUtil.getLocalDate(rs, "start_date");
                    if (inRange(date, from, to)) {
                        rows.add(new HistoryRow(RecordType.PRESCRIPTION, rs.getInt("prescription_id"),
                                rs.getInt("doctor_id"), date,
                                rs.getString("drug_name") + " " + rs.getString("dosage")
                                        + ", " + rs.getString("frequency")));
                    }
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error loading prescription history", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private void addNoteHistory(List<HistoryRow> rows, int patientId, Integer doctorId,
                                LocalDate from, LocalDate to) {
        String sql = doctorId != null
                ? "SELECT note_id, doctor_id, note_text, shared_with_patient, DATE(created_at) AS d "
                  + "FROM doctor_notes WHERE patient_id = ? AND doctor_id = ?"
                : "SELECT note_id, doctor_id, note_text, shared_with_patient, DATE(created_at) AS d "
                  + "FROM doctor_notes WHERE patient_id = ? AND shared_with_patient = TRUE";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            if (doctorId != null) {
                ps.setInt(2, doctorId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate date = JdbcUtil.getLocalDate(rs, "d");
                    if (inRange(date, from, to)) {
                        String shared = rs.getBoolean("shared_with_patient") ? " [Shared]" : " [Private]";
                        rows.add(new HistoryRow(RecordType.NOTE, rs.getInt("note_id"),
                                rs.getInt("doctor_id"), date,
                                rs.getString("note_text") + shared));
                    }
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error loading note history", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private boolean inRange(LocalDate date, LocalDate from, LocalDate to) {
        if (date == null) {
            return from == null && to == null;
        }
        if (from != null && date.isBefore(from)) {
            return false;
        }
        if (to != null && date.isAfter(to)) {
            return false;
        }
        return true;
    }
}
