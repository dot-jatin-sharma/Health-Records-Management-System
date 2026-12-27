package com.hrms.dao.jdbc;

import com.hrms.exception.AppException;
import com.hrms.model.Allergy;
import com.hrms.model.ChronicCondition;
import com.hrms.model.DoctorNote;
import com.hrms.model.LabResult;
import com.hrms.model.Prescription;
import com.hrms.model.Severity;
import com.hrms.model.Vaccination;
import com.hrms.model.Visit;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Queries current clinical summary sections (Q2-Q7, FR-7.2, BR-11, BR-13).
 */
class JdbcCurrentSummaryDao {

    private static final Logger LOG = Logger.getLogger(JdbcCurrentSummaryDao.class.getName());

    List<Allergy> findActiveAllergies(int patientId, Integer doctorId) {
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

    List<ChronicCondition> findActiveConditions(int patientId, Integer doctorId) {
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

    List<Prescription> findCurrentMedications(int patientId, Integer doctorId) {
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

    List<Visit> findRecentVisits(int patientId, Integer doctorId, int limit) {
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

    List<LabResult> findRecentLabs(int patientId, Integer doctorId, int limit) {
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

    List<Vaccination> findVaccinations(int patientId, Integer doctorId) {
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

    List<DoctorNote> findSharedNotes(int patientId) {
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
}
