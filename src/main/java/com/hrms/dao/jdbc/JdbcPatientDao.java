package com.hrms.dao.jdbc;

import com.hrms.dao.PatientDao;
import com.hrms.exception.AppException;
import com.hrms.model.BloodGroup;
import com.hrms.model.Gender;
import com.hrms.model.Patient;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcPatientDao implements PatientDao {

    private static final Logger LOG = Logger.getLogger(JdbcPatientDao.class.getName());

    private static final String BASE_SELECT =
            "SELECT p.*, u.email FROM patients p JOIN users u ON u.user_id = p.user_id ";

    @Override
    public Optional<Patient> findById(int patientId) {
        String sql = BASE_SELECT + "WHERE p.patient_id = ?";
        return findSingle(sql, ps -> ps.setInt(1, patientId));
    }

    @Override
    public Optional<Patient> findByUserId(int userId) {
        String sql = BASE_SELECT + "WHERE p.user_id = ?";
        return findSingle(sql, ps -> ps.setInt(1, userId));
    }

    @Override
    public Optional<Patient> findByCode(String patientCode) {
        String sql = BASE_SELECT + "WHERE p.patient_code = ?";
        return findSingle(sql, ps -> ps.setString(1, patientCode));
    }

    @Override
    public int insert(Connection conn, Patient patient) {
        String sql = "INSERT INTO patients (patient_code, user_id, full_name, date_of_birth, gender, "
                + "blood_group, phone, address, emergency_contact_name, emergency_contact_phone) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, patient.getPatientCode());
            ps.setInt(2, patient.getUserId());
            ps.setString(3, patient.getFullName());
            ps.setDate(4, Date.valueOf(patient.getDateOfBirth()));
            ps.setString(5, patient.getGender().name());
            ps.setString(6, patient.getBloodGroup().getCode());
            ps.setString(7, patient.getPhone());
            ps.setString(8, patient.getAddress());
            ps.setString(9, patient.getEmergencyContactName());
            ps.setString(10, patient.getEmergencyContactPhone());
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            patient.setPatientId(id);
            return id;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting patient", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void updatePatientCode(Connection conn, int patientId, String patientCode) {
        String sql = "UPDATE patients SET patient_code = ? WHERE patient_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, patientCode);
            ps.setInt(2, patientId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating patient code", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void updateContact(Connection conn, int patientId, String phone, String address,
                              String emergencyContactName, String emergencyContactPhone) {
        String sql = "UPDATE patients SET phone = ?, address = ?, emergency_contact_name = ?, "
                + "emergency_contact_phone = ? WHERE patient_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, phone);
            ps.setString(2, address);
            ps.setString(3, emergencyContactName);
            ps.setString(4, emergencyContactPhone);
            ps.setInt(5, patientId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating patient contact", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<Patient> search(String text) {
        String trimmed = text == null ? "" : text.trim();
        String like = "%" + trimmed + "%";
        String sql = BASE_SELECT
                + "WHERE p.patient_code = ? OR p.full_name LIKE ? OR p.phone LIKE ? "
                + "ORDER BY p.full_name LIMIT 50";
        List<Patient> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, trimmed);
            ps.setString(2, like);
            ps.setString(3, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error searching patients", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @FunctionalInterface
    private interface ParamBinder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    private Optional<Patient> findSingle(String sql, ParamBinder binder) {
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            binder.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error querying patient", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private Patient mapRow(ResultSet rs) throws SQLException {
        Patient p = new Patient();
        p.setPatientId(rs.getInt("patient_id"));
        p.setPatientCode(rs.getString("patient_code"));
        p.setUserId(rs.getInt("user_id"));
        p.setFullName(rs.getString("full_name"));
        p.setDateOfBirth(JdbcUtil.getLocalDate(rs, "date_of_birth"));
        p.setGender(Gender.valueOf(rs.getString("gender")));
        p.setBloodGroup(BloodGroup.fromCode(rs.getString("blood_group")));
        p.setPhone(rs.getString("phone"));
        p.setAddress(rs.getString("address"));
        p.setEmergencyContactName(rs.getString("emergency_contact_name"));
        p.setEmergencyContactPhone(rs.getString("emergency_contact_phone"));
        p.setEmail(rs.getString("email"));
        return p;
    }
}
