package com.hrms.dao.jdbc;

import com.hrms.dao.DiagnosisDao;
import com.hrms.exception.AppException;
import com.hrms.model.Diagnosis;
import com.hrms.model.DiagnosisStatus;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcDiagnosisDao implements DiagnosisDao {

    private static final Logger LOG = Logger.getLogger(JdbcDiagnosisDao.class.getName());

    @Override
    public Optional<Diagnosis> findById(int diagnosisId) {
        String sql = "SELECT * FROM diagnoses WHERE diagnosis_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, diagnosisId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Diagnosis d = new Diagnosis();
                d.setDiagnosisId(rs.getInt("diagnosis_id"));
                d.setVisitId(rs.getInt("visit_id"));
                d.setDescription(rs.getString("description"));
                d.setIcdCode(rs.getString("icd_code"));
                d.setStatus(DiagnosisStatus.valueOf(rs.getString("status")));
                return Optional.of(d);
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding diagnosis", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public Optional<Integer> findAuthorDoctorId(int diagnosisId) {
        String sql = "SELECT v.doctor_id FROM diagnoses d JOIN visits v ON v.visit_id = d.visit_id "
                + "WHERE d.diagnosis_id = ?";
        return queryInt(sql, diagnosisId);
    }

    @Override
    public Optional<Integer> findPatientId(int diagnosisId) {
        String sql = "SELECT v.patient_id FROM diagnoses d JOIN visits v ON v.visit_id = d.visit_id "
                + "WHERE d.diagnosis_id = ?";
        return queryInt(sql, diagnosisId);
    }

    @Override
    public int insert(Connection conn, Diagnosis diagnosis) {
        String sql = "INSERT INTO diagnoses (visit_id, description, icd_code, status) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, diagnosis.getVisitId());
            ps.setString(2, diagnosis.getDescription());
            ps.setString(3, diagnosis.getIcdCode());
            ps.setString(4, diagnosis.getStatus().name());
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            diagnosis.setDiagnosisId(id);
            return id;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting diagnosis", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void update(Connection conn, int diagnosisId, String description, DiagnosisStatus status) {
        String sql = "UPDATE diagnoses SET description = ?, status = ? WHERE diagnosis_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, description);
            ps.setString(2, status.name());
            ps.setInt(3, diagnosisId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating diagnosis", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private Optional<Integer> queryInt(String sql, int id) {
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getInt(1)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error querying diagnosis relation", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }
}
