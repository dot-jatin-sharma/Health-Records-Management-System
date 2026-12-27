package com.hrms.dao.jdbc;

import com.hrms.exception.AppException;
import com.hrms.model.HistoryRow;
import com.hrms.model.Page;
import com.hrms.model.RecordType;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Queries filtered, SQL-paginated clinical history across record types (FR-7.3).
 */
class JdbcHistorySummaryDao {

    private static final Logger LOG = Logger.getLogger(JdbcHistorySummaryDao.class.getName());

    Page<HistoryRow> findHistory(int patientId, Integer doctorId, RecordType type,
                                 LocalDate from, LocalDate to, int page, int pageSize) {
        RecordType filter = type == null ? RecordType.ALL : type;
        List<String> branches = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        if (filter == RecordType.ALL || filter == RecordType.VISIT) {
            appendVisitBranch(branches, params, patientId, doctorId, from, to);
        }
        if (filter == RecordType.ALL || filter == RecordType.DIAGNOSIS) {
            appendDiagnosisBranch(branches, params, patientId, doctorId, from, to);
        }
        if (filter == RecordType.ALL || filter == RecordType.PRESCRIPTION) {
            appendPrescriptionBranch(branches, params, patientId, doctorId, from, to);
        }
        if ((filter == RecordType.ALL || filter == RecordType.ALLERGY) && from == null && to == null) {
            appendAllergyBranch(branches, params, patientId, doctorId);
        }
        if (filter == RecordType.ALL || filter == RecordType.CONDITION) {
            appendConditionBranch(branches, params, patientId, doctorId, from, to);
        }
        if (filter == RecordType.ALL || filter == RecordType.LAB) {
            appendLabBranch(branches, params, patientId, doctorId, from, to);
        }
        if (filter == RecordType.ALL || filter == RecordType.VACCINATION) {
            appendVaccinationBranch(branches, params, patientId, doctorId, from, to);
        }
        if (filter == RecordType.ALL || filter == RecordType.NOTE) {
            appendNoteBranch(branches, params, patientId, doctorId, from, to);
        }

        if (branches.isEmpty()) {
            return new Page<>(List.of(), false);
        }

        String sql = "SELECT * FROM (" + String.join(" UNION ALL ", branches) + ") h "
                + "ORDER BY h.record_date IS NULL, h.record_date DESC, h.entity_id DESC LIMIT ? OFFSET ?";
        params.add(pageSize + 1);
        params.add(Math.max(0, (page - 1) * pageSize));

        List<HistoryRow> rows = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new HistoryRow(
                            RecordType.valueOf(rs.getString("record_type")),
                            rs.getInt("entity_id"),
                            rs.getInt("author_doctor_id"),
                            JdbcUtil.getLocalDate(rs, "record_date"),
                            rs.getString("summary")));
                }
            }
            boolean hasNext = rows.size() > pageSize;
            List<HistoryRow> pageItems = hasNext ? rows.subList(0, pageSize) : rows;
            return new Page<>(pageItems, hasNext);
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error querying clinical history", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private void appendVisitBranch(List<String> branches, List<Object> params,
                                   int patientId, Integer doctorId, LocalDate from, LocalDate to) {
        StringBuilder sb = new StringBuilder(
                "SELECT 'VISIT' AS record_type, v.visit_id AS entity_id, v.doctor_id AS author_doctor_id, "
                + "v.visit_date AS record_date, "
                + "CONCAT(v.chief_complaint, COALESCE(CONCAT(' | Dx: ', "
                + "GROUP_CONCAT(g.description SEPARATOR '; ')), '')) AS summary "
                + "FROM visits v LEFT JOIN diagnoses g ON g.visit_id = v.visit_id WHERE v.patient_id = ? ");
        params.add(patientId);
        appendDoctorAndDate(sb, params, "v.doctor_id", doctorId, "v.visit_date", from, to);
        sb.append("GROUP BY v.visit_id, v.doctor_id, v.visit_date, v.chief_complaint");
        branches.add(sb.toString());
    }

    private void appendDiagnosisBranch(List<String> branches, List<Object> params,
                                       int patientId, Integer doctorId, LocalDate from, LocalDate to) {
        StringBuilder sb = new StringBuilder(
                "SELECT 'DIAGNOSIS' AS record_type, d.diagnosis_id AS entity_id, v.doctor_id AS author_doctor_id, "
                + "v.visit_date AS record_date, CONCAT(d.description, ' [', d.status, ']') AS summary "
                + "FROM diagnoses d JOIN visits v ON v.visit_id = d.visit_id WHERE v.patient_id = ? ");
        params.add(patientId);
        appendDoctorAndDate(sb, params, "v.doctor_id", doctorId, "v.visit_date", from, to);
        branches.add(sb.toString());
    }

    private void appendPrescriptionBranch(List<String> branches, List<Object> params,
                                          int patientId, Integer doctorId, LocalDate from, LocalDate to) {
        StringBuilder sb = new StringBuilder(
                "SELECT 'PRESCRIPTION' AS record_type, p.prescription_id AS entity_id, v.doctor_id AS author_doctor_id, "
                + "p.start_date AS record_date, CONCAT(p.drug_name, ' ', p.dosage, ', ', p.frequency) AS summary "
                + "FROM prescriptions p JOIN visits v ON v.visit_id = p.visit_id WHERE v.patient_id = ? ");
        params.add(patientId);
        appendDoctorAndDate(sb, params, "v.doctor_id", doctorId, "p.start_date", from, to);
        branches.add(sb.toString());
    }

    private void appendAllergyBranch(List<String> branches, List<Object> params,
                                     int patientId, Integer doctorId) {
        StringBuilder sb = new StringBuilder(
                "SELECT 'ALLERGY' AS record_type, a.allergy_id AS entity_id, a.recorded_by AS author_doctor_id, "
                + "CAST(NULL AS DATE) AS record_date, CONCAT(a.substance, ' (', a.severity, ')') AS summary "
                + "FROM allergies a WHERE a.patient_id = ? AND a.is_active = TRUE ");
        params.add(patientId);
        if (doctorId != null) {
            sb.append("AND a.recorded_by = ? ");
            params.add(doctorId);
        }
        branches.add(sb.toString());
    }

    private void appendConditionBranch(List<String> branches, List<Object> params,
                                       int patientId, Integer doctorId, LocalDate from, LocalDate to) {
        StringBuilder sb = new StringBuilder(
                "SELECT 'CONDITION' AS record_type, c.condition_id AS entity_id, c.recorded_by AS author_doctor_id, "
                + "c.diagnosed_date AS record_date, c.condition_name AS summary "
                + "FROM chronic_conditions c WHERE c.patient_id = ? AND c.is_active = TRUE ");
        params.add(patientId);
        appendDoctorAndDate(sb, params, "c.recorded_by", doctorId, "c.diagnosed_date", from, to);
        branches.add(sb.toString());
    }

    private void appendLabBranch(List<String> branches, List<Object> params,
                                 int patientId, Integer doctorId, LocalDate from, LocalDate to) {
        StringBuilder sb = new StringBuilder(
                "SELECT 'LAB' AS record_type, l.lab_id AS entity_id, l.ordered_by AS author_doctor_id, "
                + "l.test_date AS record_date, "
                + "CONCAT(l.test_name, ': ', l.result_value, COALESCE(CONCAT(' ', l.unit), '')) AS summary "
                + "FROM lab_results l WHERE l.patient_id = ? ");
        params.add(patientId);
        appendDoctorAndDate(sb, params, "l.ordered_by", doctorId, "l.test_date", from, to);
        branches.add(sb.toString());
    }

    private void appendVaccinationBranch(List<String> branches, List<Object> params,
                                         int patientId, Integer doctorId, LocalDate from, LocalDate to) {
        StringBuilder sb = new StringBuilder(
                "SELECT 'VACCINATION' AS record_type, v.vaccination_id AS entity_id, "
                + "v.administered_by AS author_doctor_id, v.date_given AS record_date, "
                + "CONCAT(v.vaccine_name, ' (Dose ', v.dose_number, ')') AS summary "
                + "FROM vaccinations v WHERE v.patient_id = ? ");
        params.add(patientId);
        appendDoctorAndDate(sb, params, "v.administered_by", doctorId, "v.date_given", from, to);
        branches.add(sb.toString());
    }

    private void appendNoteBranch(List<String> branches, List<Object> params,
                                  int patientId, Integer doctorId, LocalDate from, LocalDate to) {
        StringBuilder sb = new StringBuilder(
                "SELECT 'NOTE' AS record_type, n.note_id AS entity_id, n.doctor_id AS author_doctor_id, "
                + "DATE(n.created_at) AS record_date, "
                + "CONCAT(n.note_text, IF(n.shared_with_patient, ' [Shared]', ' [Private]')) AS summary "
                + "FROM doctor_notes n WHERE n.patient_id = ? ");
        params.add(patientId);
        if (doctorId != null) {
            sb.append("AND n.doctor_id = ? ");
            params.add(doctorId);
        } else {
            sb.append("AND n.shared_with_patient = TRUE ");
        }
        if (from != null) {
            sb.append("AND n.created_at >= ? ");
            params.add(Timestamp.valueOf(from.atStartOfDay()));
        }
        if (to != null) {
            sb.append("AND n.created_at < ? ");
            params.add(Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
        }
        branches.add(sb.toString());
    }

    private void appendDoctorAndDate(StringBuilder sb, List<Object> params, String doctorCol,
                                     Integer doctorId, String dateCol, LocalDate from, LocalDate to) {
        if (doctorId != null) {
            sb.append("AND ").append(doctorCol).append(" = ? ");
            params.add(doctorId);
        }
        if (from != null) {
            sb.append("AND ").append(dateCol).append(" >= ? ");
            params.add(Date.valueOf(from));
        }
        if (to != null) {
            sb.append("AND ").append(dateCol).append(" <= ? ");
            params.add(Date.valueOf(to));
        }
    }
}
