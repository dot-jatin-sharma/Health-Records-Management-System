package com.hrms.dao.jdbc;

import com.hrms.dao.ConditionDao;
import com.hrms.exception.AppException;
import com.hrms.model.ChronicCondition;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcConditionDao implements ConditionDao {

    private static final Logger LOG = Logger.getLogger(JdbcConditionDao.class.getName());

    @Override
    public Optional<ChronicCondition> findById(int conditionId) {
        String sql = "SELECT * FROM chronic_conditions WHERE condition_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, conditionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                ChronicCondition c = new ChronicCondition();
                c.setConditionId(rs.getInt("condition_id"));
                c.setPatientId(rs.getInt("patient_id"));
                c.setConditionName(rs.getString("condition_name"));
                c.setDiagnosedDate(JdbcUtil.getLocalDate(rs, "diagnosed_date"));
                c.setActive(rs.getBoolean("is_active"));
                c.setRemarks(rs.getString("remarks"));
                c.setRecordedBy(rs.getInt("recorded_by"));
                return Optional.of(c);
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding chronic condition", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public int insert(Connection conn, ChronicCondition condition) {
        String sql = "INSERT INTO chronic_conditions (patient_id, condition_name, diagnosed_date, "
                + "is_active, remarks, recorded_by) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, condition.getPatientId());
            ps.setString(2, condition.getConditionName());
            JdbcUtil.setNullableDate(ps, 3, condition.getDiagnosedDate());
            ps.setBoolean(4, condition.isActive());
            ps.setString(5, condition.getRemarks());
            ps.setInt(6, condition.getRecordedBy());
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            condition.setConditionId(id);
            return id;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting chronic condition", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void update(Connection conn, ChronicCondition condition) {
        String sql = "UPDATE chronic_conditions SET condition_name = ?, diagnosed_date = ?, "
                + "is_active = ?, remarks = ? WHERE condition_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, condition.getConditionName());
            JdbcUtil.setNullableDate(ps, 2, condition.getDiagnosedDate());
            ps.setBoolean(3, condition.isActive());
            ps.setString(4, condition.getRemarks());
            ps.setInt(5, condition.getConditionId());
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating chronic condition", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }
}
