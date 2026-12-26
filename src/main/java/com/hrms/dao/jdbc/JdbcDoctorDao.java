package com.hrms.dao.jdbc;

import com.hrms.dao.DoctorDao;
import com.hrms.exception.AppException;
import com.hrms.exception.DuplicateException;
import com.hrms.model.Doctor;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcDoctorDao implements DoctorDao {

    private static final Logger LOG = Logger.getLogger(JdbcDoctorDao.class.getName());

    @Override
    public Optional<Doctor> findById(int doctorId) {
        String sql = "SELECT * FROM doctors WHERE doctor_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding doctor by id", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public Optional<Doctor> findByUserId(int userId) {
        String sql = "SELECT * FROM doctors WHERE user_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding doctor by userId", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public boolean existsByLicense(String licenseNumber) {
        String sql = "SELECT 1 FROM doctors WHERE license_number = ? LIMIT 1";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, licenseNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error checking license number", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public int insert(Connection conn, Doctor doctor) {
        String sql = "INSERT INTO doctors (user_id, full_name, specialization, license_number, phone) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, doctor.getUserId());
            ps.setString(2, doctor.getFullName());
            ps.setString(3, doctor.getSpecialization());
            ps.setString(4, doctor.getLicenseNumber());
            ps.setString(5, doctor.getPhone());
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            doctor.setDoctorId(id);
            return id;
        } catch (SQLException e) {
            if (JdbcUtil.isUniqueViolation(e)) {
                throw new DuplicateException(
                        "License number '" + doctor.getLicenseNumber() + "' is already registered.");
            }
            LOG.log(Level.SEVERE, "Error inserting doctor", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<Doctor> searchActive(String text) {
        String like = "%" + (text == null ? "" : text.trim()) + "%";
        String sql = "SELECT d.* FROM doctors d JOIN users u ON u.user_id = d.user_id "
                + "WHERE u.is_active = TRUE AND (d.full_name LIKE ? OR d.specialization LIKE ?) "
                + "ORDER BY d.full_name LIMIT 50";
        List<Doctor> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, like);
            ps.setString(2, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error searching active doctors", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private Doctor mapRow(ResultSet rs) throws SQLException {
        Doctor d = new Doctor();
        d.setDoctorId(rs.getInt("doctor_id"));
        d.setUserId(rs.getInt("user_id"));
        d.setFullName(rs.getString("full_name"));
        d.setSpecialization(rs.getString("specialization"));
        d.setLicenseNumber(rs.getString("license_number"));
        d.setPhone(rs.getString("phone"));
        return d;
    }
}
