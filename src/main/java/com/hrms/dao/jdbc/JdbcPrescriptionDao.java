package com.hrms.dao.jdbc;

import com.hrms.dao.PrescriptionDao;
import com.hrms.exception.AppException;
import com.hrms.model.Prescription;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcPrescriptionDao implements PrescriptionDao {

    private static final Logger LOG = Logger.getLogger(JdbcPrescriptionDao.class.getName());

    @Override
    public Optional<Prescription> findById(int prescriptionId) {
        String sql = "SELECT * FROM prescriptions WHERE prescription_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, prescriptionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Prescription p = new Prescription();
                p.setPrescriptionId(rs.getInt("prescription_id"));
                p.setVisitId(rs.getInt("visit_id"));
                p.setDrugName(rs.getString("drug_name"));
                p.setDosage(rs.getString("dosage"));
                p.setFrequency(rs.getString("frequency"));
                p.setStartDate(JdbcUtil.getLocalDate(rs, "start_date"));
                p.setEndDate(JdbcUtil.getLocalDate(rs, "end_date"));
                p.setInstructions(rs.getString("instructions"));
                return Optional.of(p);
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding prescription", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public Optional<Integer> findAuthorDoctorId(int prescriptionId) {
        String sql = "SELECT v.doctor_id FROM prescriptions p JOIN visits v ON v.visit_id = p.visit_id "
                + "WHERE p.prescription_id = ?";
        return queryInt(sql, prescriptionId);
    }

    @Override
    public Optional<Integer> findPatientId(int prescriptionId) {
        String sql = "SELECT v.patient_id FROM prescriptions p JOIN visits v ON v.visit_id = p.visit_id "
                + "WHERE p.prescription_id = ?";
        return queryInt(sql, prescriptionId);
    }

    @Override
    public int insert(Connection conn, Prescription prescription) {
        String sql = "INSERT INTO prescriptions (visit_id, drug_name, dosage, frequency, start_date, end_date, instructions) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, prescription.getVisitId());
            ps.setString(2, prescription.getDrugName());
            ps.setString(3, prescription.getDosage());
            ps.setString(4, prescription.getFrequency());
            ps.setDate(5, Date.valueOf(prescription.getStartDate()));
            JdbcUtil.setNullableDate(ps, 6, prescription.getEndDate());
            ps.setString(7, prescription.getInstructions());
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            prescription.setPrescriptionId(id);
            return id;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting prescription", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void update(Connection conn, int prescriptionId, String dosage, String frequency,
                       LocalDate endDate, String instructions) {
        String sql = "UPDATE prescriptions SET dosage = ?, frequency = ?, end_date = ?, instructions = ? "
                + "WHERE prescription_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dosage);
            ps.setString(2, frequency);
            JdbcUtil.setNullableDate(ps, 3, endDate);
            ps.setString(4, instructions);
            ps.setInt(5, prescriptionId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating prescription", e);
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
            LOG.log(Level.SEVERE, "Error querying prescription relation", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }
}
