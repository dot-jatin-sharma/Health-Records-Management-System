package com.hrms.dao.jdbc;

import com.hrms.exception.AppException;
import com.hrms.model.DoctorSummary;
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
 * Queries the treating doctors who have recorded clinical data for a patient (Q1, FR-7.2).
 */
class JdbcTreatingDoctorSummaryDao {

    private static final Logger LOG = Logger.getLogger(JdbcTreatingDoctorSummaryDao.class.getName());

    List<DoctorSummary> findTreatingDoctors(int patientId) {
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
}
