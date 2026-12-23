package com.hrms.dao.jdbc;

import com.hrms.dao.AllergyDao;
import com.hrms.exception.AppException;
import com.hrms.model.Allergy;
import com.hrms.model.Severity;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcAllergyDao implements AllergyDao {

    private static final Logger LOG = Logger.getLogger(JdbcAllergyDao.class.getName());

    @Override
    public Optional<Allergy> findById(int allergyId) {
        String sql = "SELECT * FROM allergies WHERE allergy_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, allergyId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Allergy a = new Allergy();
                a.setAllergyId(rs.getInt("allergy_id"));
                a.setPatientId(rs.getInt("patient_id"));
                a.setSubstance(rs.getString("substance"));
                a.setReaction(rs.getString("reaction"));
                a.setSeverity(Severity.valueOf(rs.getString("severity")));
                a.setActive(rs.getBoolean("is_active"));
                a.setRecordedBy(rs.getInt("recorded_by"));
                return Optional.of(a);
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding allergy", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public int insert(Connection conn, Allergy allergy) {
        String sql = "INSERT INTO allergies (patient_id, substance, reaction, severity, is_active, recorded_by) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, allergy.getPatientId());
            ps.setString(2, allergy.getSubstance());
            ps.setString(3, allergy.getReaction());
            ps.setString(4, allergy.getSeverity().name());
            ps.setBoolean(5, allergy.isActive());
            ps.setInt(6, allergy.getRecordedBy());
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            allergy.setAllergyId(id);
            return id;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting allergy", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void update(Connection conn, Allergy allergy) {
        String sql = "UPDATE allergies SET substance = ?, reaction = ?, severity = ?, is_active = ? "
                + "WHERE allergy_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, allergy.getSubstance());
            ps.setString(2, allergy.getReaction());
            ps.setString(3, allergy.getSeverity().name());
            ps.setBoolean(4, allergy.isActive());
            ps.setInt(5, allergy.getAllergyId());
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating allergy", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }
}
