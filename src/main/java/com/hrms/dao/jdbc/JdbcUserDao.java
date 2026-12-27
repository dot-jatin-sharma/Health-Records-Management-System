package com.hrms.dao.jdbc;

import com.hrms.dao.UserDao;
import com.hrms.exception.AppException;
import com.hrms.exception.DuplicateException;
import com.hrms.model.Page;
import com.hrms.model.Role;
import com.hrms.model.User;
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
import java.util.Locale;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcUserDao implements UserDao {

    private static final Logger LOG = Logger.getLogger(JdbcUserDao.class.getName());

    @Override
    public Optional<User> findById(int userId) {
        String sql = "SELECT * FROM users WHERE user_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding user by id", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public Optional<User> findByIdForUpdate(Connection conn, int userId) {
        String sql = "SELECT * FROM users WHERE user_id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error locking user by id", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public Optional<User> findByUsername(String username) {
        String sql = "SELECT * FROM users WHERE username = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding user by username", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public boolean existsByUsername(String username) {
        String sql = "SELECT 1 FROM users WHERE username = ? LIMIT 1";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error checking username existence", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public boolean existsByEmail(String email, Integer excludeUserId) {
        String sql = excludeUserId == null
                ? "SELECT 1 FROM users WHERE email = ? LIMIT 1"
                : "SELECT 1 FROM users WHERE email = ? AND user_id <> ? LIMIT 1";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            if (excludeUserId != null) {
                ps.setInt(2, excludeUserId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error checking email existence", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public int insert(Connection conn, User user) {
        String sql = "INSERT INTO users (username, password_hash, role, email, is_active, must_change_password) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getPasswordHash());
            ps.setString(3, user.getRole().name());
            ps.setString(4, user.getEmail());
            ps.setBoolean(5, user.isActive());
            ps.setBoolean(6, user.isMustChangePassword());
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            user.setUserId(id);
            return id;
        } catch (SQLException e) {
            if (JdbcUtil.isUniqueViolation(e)) {
                throw mapDuplicate(e, user.getUsername(), user.getEmail());
            }
            LOG.log(Level.SEVERE, "Error inserting user", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void updateLoginSuccess(int userId, LocalDateTime loginTime) {
        String sql = "UPDATE users SET failed_attempts = 0, locked_until = NULL, last_login = ? WHERE user_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(loginTime));
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating login success", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void updateLoginFailure(int userId, int failedAttempts, LocalDateTime lockedUntil) {
        String sql = "UPDATE users SET failed_attempts = ?, locked_until = ? WHERE user_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, failedAttempts);
            JdbcUtil.setNullableTimestamp(ps, 2, lockedUntil);
            ps.setInt(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating login failure", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void updatePassword(int userId, String passwordHash, boolean mustChangePassword) {
        String sql = "UPDATE users SET password_hash = ?, must_change_password = ? WHERE user_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setBoolean(2, mustChangePassword);
            ps.setInt(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating password", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void updateActive(Connection conn, int userId, boolean active) {
        String sql = "UPDATE users SET is_active = ? WHERE user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, active);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating user active status", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void updateEmail(Connection conn, int userId, String email) {
        String sql = "UPDATE users SET email = ? WHERE user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            if (JdbcUtil.isUniqueViolation(e)) {
                throw new DuplicateException("Email '" + email + "' is already registered.");
            }
            LOG.log(Level.SEVERE, "Error updating email", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public int countActiveAdminsForUpdate(Connection conn) {
        String sql = "SELECT user_id FROM users WHERE role = 'ADMIN' AND is_active = TRUE FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            int count = 0;
            while (rs.next()) {
                count++;
            }
            return count;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error locking and counting active admins", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public Page<User> search(String text, int page, int pageSize) {
        String pattern = "%" + (text == null ? "" : text.trim()) + "%";
        String sql = "SELECT DISTINCT u.* FROM users u "
                + "LEFT JOIN doctors d ON d.user_id = u.user_id "
                + "LEFT JOIN patients p ON p.user_id = u.user_id "
                + "WHERE u.username LIKE ? OR u.role LIKE ? OR d.full_name LIKE ? OR p.full_name LIKE ? "
                + "ORDER BY u.user_id LIMIT ? OFFSET ?";
        List<User> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setString(3, pattern);
            ps.setString(4, pattern);
            ps.setInt(5, pageSize + 1);
            ps.setInt(6, Math.max(0, (page - 1) * pageSize));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            boolean hasNext = list.size() > pageSize;
            List<User> pageItems = hasNext ? list.subList(0, pageSize) : list;
            return new Page<>(pageItems, hasNext);
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error searching users", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private DuplicateException mapDuplicate(SQLException e, String username, String email) {
        String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
        if (msg.contains("email")) {
            return new DuplicateException("Email '" + email + "' is already registered.");
        }
        if (msg.contains("username")) {
            return new DuplicateException("Username '" + username + "' is already taken.");
        }
        return new DuplicateException("Username or email is already registered.");
    }

    private User mapRow(ResultSet rs) throws SQLException {
        User u = new User();
        u.setUserId(rs.getInt("user_id"));
        u.setUsername(rs.getString("username"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRole(Role.valueOf(rs.getString("role")));
        u.setEmail(rs.getString("email"));
        u.setActive(rs.getBoolean("is_active"));
        u.setMustChangePassword(rs.getBoolean("must_change_password"));
        u.setFailedAttempts(rs.getInt("failed_attempts"));
        u.setLockedUntil(JdbcUtil.getLocalDateTime(rs, "locked_until"));
        u.setLastLogin(JdbcUtil.getLocalDateTime(rs, "last_login"));
        u.setCreatedAt(JdbcUtil.getLocalDateTime(rs, "created_at"));
        return u;
    }
}
