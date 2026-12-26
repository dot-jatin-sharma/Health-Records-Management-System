package com.hrms.dao.jdbc;

import com.hrms.dao.ConsentDao;
import com.hrms.exception.AppException;
import com.hrms.model.AccessGrant;
import com.hrms.model.BloodGroup;
import com.hrms.model.Gender;
import com.hrms.model.GrantType;
import com.hrms.model.Patient;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcConsentDao implements ConsentDao {

    private static final Logger LOG = Logger.getLogger(JdbcConsentDao.class.getName());

    @Override
    public int countActive(int doctorId, int patientId) {
        // Q8: active grant count
        String sql = "SELECT COUNT(*) FROM access_grants "
                + "WHERE doctor_id = ? AND patient_id = ? AND revoked_at IS NULL "
                + "AND (expires_at IS NULL OR expires_at > NOW())";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            ps.setInt(2, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error counting active grants", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public Optional<AccessGrant> findById(int grantId) {
        String sql = "SELECT g.*, d.full_name AS doctor_name, d.specialization "
                + "FROM access_grants g JOIN doctors d ON d.doctor_id = g.doctor_id "
                + "WHERE g.grant_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, grantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapGrant(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding grant", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public int insert(AccessGrant grant) {
        try (Connection conn = Database.getConnection()) {
            return insert(conn, grant);
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting access grant", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public int insert(Connection conn, AccessGrant grant) {
        String sql = "INSERT INTO access_grants (patient_id, doctor_id, grant_type, reason, expires_at) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, grant.getPatientId());
            ps.setInt(2, grant.getDoctorId());
            ps.setString(3, grant.getGrantType().name());
            ps.setString(4, grant.getReason());
            JdbcUtil.setNullableTimestamp(ps, 5, grant.getExpiresAt());
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            grant.setGrantId(id);
            return id;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting access grant", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void revoke(int grantId, LocalDateTime revokedAt) {
        try (Connection conn = Database.getConnection()) {
            revoke(conn, grantId, revokedAt);
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error revoking grant", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void revoke(Connection conn, int grantId, LocalDateTime revokedAt) {
        String sql = "UPDATE access_grants SET revoked_at = ? WHERE grant_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(revokedAt));
            ps.setInt(2, grantId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error revoking grant", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<AccessGrant> findByPatient(int patientId) {
        String sql = "SELECT g.*, d.full_name AS doctor_name, d.specialization "
                + "FROM access_grants g JOIN doctors d ON d.doctor_id = g.doctor_id "
                + "WHERE g.patient_id = ? ORDER BY g.granted_at DESC";
        List<AccessGrant> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapGrant(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error listing patient grants", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<Patient> findActivePatientsForDoctor(int doctorId) {
        // Q9: My Patients
        String sql = "SELECT DISTINCT p.* FROM patients p "
                + "JOIN access_grants g ON g.patient_id = p.patient_id "
                + "WHERE g.doctor_id = ? AND g.revoked_at IS NULL "
                + "AND (g.expires_at IS NULL OR g.expires_at > NOW()) "
                + "ORDER BY p.full_name";
        List<Patient> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Patient p = new Patient();
                    p.setPatientId(rs.getInt("patient_id"));
                    p.setPatientCode(rs.getString("patient_code"));
                    p.setUserId(rs.getInt("user_id"));
                    p.setFullName(rs.getString("full_name"));
                    p.setDateOfBirth(JdbcUtil.getLocalDate(rs, "date_of_birth"));
                    p.setGender(Gender.valueOf(rs.getString("gender")));
                    p.setBloodGroup(BloodGroup.fromCode(rs.getString("blood_group")));
                    p.setPhone(rs.getString("phone"));
                    list.add(p);
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding active patients for doctor", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private AccessGrant mapGrant(ResultSet rs) throws SQLException {
        AccessGrant g = new AccessGrant();
        g.setGrantId(rs.getInt("grant_id"));
        g.setPatientId(rs.getInt("patient_id"));
        g.setDoctorId(rs.getInt("doctor_id"));
        g.setDoctorName(rs.getString("doctor_name"));
        g.setDoctorSpecialization(rs.getString("specialization"));
        g.setGrantType(GrantType.valueOf(rs.getString("grant_type")));
        g.setReason(rs.getString("reason"));
        g.setGrantedAt(JdbcUtil.getLocalDateTime(rs, "granted_at"));
        g.setExpiresAt(JdbcUtil.getLocalDateTime(rs, "expires_at"));
        g.setRevokedAt(JdbcUtil.getLocalDateTime(rs, "revoked_at"));
        return g;
    }
}
