package com.hrms.dao.jdbc;

import com.hrms.dao.AuditDao;
import com.hrms.exception.AppException;
import com.hrms.model.AuditCounts;
import com.hrms.model.AuditEntry;
import com.hrms.model.Page;
import com.hrms.model.Role;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcAuditDao implements AuditDao {

    private static final Logger LOG = Logger.getLogger(JdbcAuditDao.class.getName());

    @Override
    public void insert(AuditEntry entry) {
        try (Connection conn = Database.getConnection()) {
            insert(conn, entry);
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error opening connection for audit insert", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void insert(Connection conn, AuditEntry entry) {
        String sql = "INSERT INTO audit_log (user_id, patient_id, action, entity_type, entity_id, details) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            JdbcUtil.setNullableInt(ps, 1, entry.getUserId());
            JdbcUtil.setNullableInt(ps, 2, entry.getPatientId());
            ps.setString(3, entry.getAction());
            ps.setString(4, entry.getEntityType());
            JdbcUtil.setNullableInt(ps, 5, entry.getEntityId());
            ps.setString(6, entry.getDetails());
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting audit log", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public Page<AuditEntry> filter(Integer userId, String action, LocalDate from, LocalDate to,
                                   int page, int pageSize) {
        StringBuilder sql = new StringBuilder(
                "SELECT a.*, u.username AS actor_name FROM audit_log a "
                + "LEFT JOIN users u ON u.user_id = a.user_id WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (userId != null) {
            sql.append("AND a.user_id = ? ");
            params.add(userId);
        }
        if (action != null && !action.isBlank()) {
            sql.append("AND a.action = ? ");
            params.add(action.trim());
        }
        if (from != null) {
            sql.append("AND a.created_at >= ? ");
            params.add(Timestamp.valueOf(from.atStartOfDay()));
        }
        if (to != null) {
            sql.append("AND a.created_at < ? ");
            params.add(Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
        }
        sql.append("ORDER BY a.created_at DESC, a.log_id DESC LIMIT ? OFFSET ?");
        params.add(pageSize + 1);
        params.add(Math.max(0, (page - 1) * pageSize));

        List<AuditEntry> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            boolean hasNext = list.size() > pageSize;
            List<AuditEntry> pageItems = hasNext ? list.subList(0, pageSize) : list;
            return new Page<>(pageItems, hasNext);
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error filtering audit log", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public Page<AuditEntry> accessLogForPatient(int patientId, int page, int pageSize) {
        // Q10: Who Accessed My Records (actions done by doctors on this patient)
        String sql = "SELECT a.*, d.full_name AS actor_name FROM audit_log a "
                + "JOIN doctors d ON d.user_id = a.user_id "
                + "WHERE a.patient_id = ? "
                + "ORDER BY a.created_at DESC, a.log_id DESC LIMIT ? OFFSET ?";
        List<AuditEntry> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            ps.setInt(2, pageSize + 1);
            ps.setInt(3, Math.max(0, (page - 1) * pageSize));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            boolean hasNext = list.size() > pageSize;
            List<AuditEntry> pageItems = hasNext ? list.subList(0, pageSize) : list;
            return new Page<>(pageItems, hasNext);
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error fetching patient access log", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public AuditCounts counts() {
        // Q11: Admin counts
        AuditCounts counts = new AuditCounts();
        String roleSql = "SELECT role, COUNT(*) AS cnt FROM users GROUP BY role";
        String visitsSql = "SELECT COUNT(*) FROM visits WHERE visit_date >= DATE_FORMAT(CURDATE(), '%Y-%m-01')";
        String emergencySql = "SELECT COUNT(*) FROM audit_log WHERE action = 'EMERGENCY_ACCESS' "
                + "AND created_at >= DATE_FORMAT(CURDATE(), '%Y-%m-01')";
        try (Connection conn = Database.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(roleSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    counts.getUsersByRole().put(Role.valueOf(rs.getString("role")), rs.getInt("cnt"));
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(visitsSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    counts.setVisitsThisMonth(rs.getInt(1));
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(emergencySql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    counts.setEmergencyAccessesThisMonth(rs.getInt(1));
                }
            }
            return counts;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error computing audit counts", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private AuditEntry mapRow(ResultSet rs) throws SQLException {
        AuditEntry a = new AuditEntry();
        a.setLogId(rs.getLong("log_id"));
        a.setUserId(JdbcUtil.getNullableInt(rs, "user_id"));
        a.setActorName(rs.getString("actor_name"));
        a.setPatientId(JdbcUtil.getNullableInt(rs, "patient_id"));
        a.setAction(rs.getString("action"));
        a.setEntityType(rs.getString("entity_type"));
        a.setEntityId(JdbcUtil.getNullableInt(rs, "entity_id"));
        a.setDetails(rs.getString("details"));
        a.setCreatedAt(JdbcUtil.getLocalDateTime(rs, "created_at"));
        return a;
    }
}
